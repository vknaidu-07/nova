using System.Net;
using System.Security.Cryptography;
using System.Text.Json;

namespace Nova.Core;

public sealed record DesktopRelease(int ReleaseCode, string VersionName, Uri InstallerUrl, long Bytes, string Sha256, string Notes);

public sealed class DesktopUpdates : IDisposable
{
    public static readonly Uri Feed = new("https://nova-vknaidu-07s-projects.vercel.app/downloads/windows-latest.json");
    private readonly HttpClient http;
    public DesktopUpdates(HttpMessageHandler? handler = null) => http = new(handler ?? new HttpClientHandler { AllowAutoRedirect = false }) { Timeout = TimeSpan.FromMinutes(10) };
    public static DesktopRelease Parse(byte[] bytes)
    {
        if (bytes.Length > 32768) throw new FormatException("Update manifest too large");
        using var doc = JsonDocument.Parse(bytes, new JsonDocumentOptions { MaxDepth = 4 });
        var h = doc.RootElement;
        var names = new HashSet<string>(); foreach (var p in h.EnumerateObject()) if (!names.Add(p.Name)) throw new FormatException("Duplicate update field");
        if (h.GetProperty("schemaVersion").GetInt32() != 1 || h.GetProperty("packageId").GetString() != "io.nova.companion.windows" || h.GetProperty("architecture").GetString() != "x64") throw new FormatException("Unsupported update");
        var code = h.GetProperty("releaseCode").GetInt32(); var version = h.GetProperty("versionName").GetString()!;
        var size = h.GetProperty("bytes").GetInt64(); var hash = h.GetProperty("sha256").GetString()!;
        var notes = h.GetProperty("notes").GetString()!;
        var url = new Uri(h.GetProperty("installerUrl").GetString()!, UriKind.Absolute);
        if (code <= 0 || string.IsNullOrWhiteSpace(version) || version.Length > 80 || version.Any(char.IsControl) || size is < 1024 or > 268435456 || hash.Length != 64 || !hash.All(Uri.IsHexDigit) || notes.Length > 4000) throw new FormatException("Invalid update metadata");
        if (url.Scheme != "https" || url.Host != Feed.Host || url.Port != 443 || url.UserInfo.Length != 0 || url.Query.Length != 0 || url.Fragment.Length != 0 || !url.AbsolutePath.StartsWith("/downloads/NOVA-Windows-", StringComparison.Ordinal) || !url.AbsolutePath.EndsWith("-x64-Setup.exe", StringComparison.Ordinal)) throw new FormatException("Untrusted update address");
        return new(code, version, url, size, hash.ToLowerInvariant(), notes);
    }
    public async Task<DesktopRelease?> CheckAsync(int currentCode, CancellationToken cancellation = default)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancellation); timeout.CancelAfter(TimeSpan.FromSeconds(20));
        using var response = await http.GetAsync(Feed, HttpCompletionOption.ResponseHeadersRead, timeout.Token);
        RequireSuccess(response);
        if (response.Content.Headers.ContentLength > 32768) throw new FormatException("Update manifest too large");
        await using var input = await response.Content.ReadAsStreamAsync(timeout.Token);
        using var output = new MemoryStream(); var buffer = new byte[4096];
        while (true) { var count = await input.ReadAsync(buffer, timeout.Token); if (count == 0) break; if (output.Length + count > 32768) throw new FormatException("Update manifest too large"); output.Write(buffer, 0, count); }
        var release = Parse(output.ToArray()); return release.ReleaseCode > currentCode ? release : null;
    }
    public async Task<string> DownloadAsync(DesktopRelease release, string directory, CancellationToken cancellation = default)
    {
        // Revalidate even when the caller constructed the record directly.
        release = Parse(JsonSerializer.SerializeToUtf8Bytes(new { schemaVersion = 1, packageId = "io.nova.companion.windows", architecture = "x64", releaseCode = release.ReleaseCode, versionName = release.VersionName, installerUrl = release.InstallerUrl, bytes = release.Bytes, sha256 = release.Sha256, notes = release.Notes }));
        Directory.CreateDirectory(directory);
        var path = Path.Combine(directory, "NOVA-update-" + Guid.NewGuid().ToString("N") + ".exe");
        try
        {
            using var response = await http.GetAsync(release.InstallerUrl, HttpCompletionOption.ResponseHeadersRead, cancellation);
            RequireSuccess(response);
            if (response.Content.Headers.ContentLength is long size && size != release.Bytes) throw new FormatException("Update size mismatch");
            await using var input = await response.Content.ReadAsStreamAsync(cancellation);
            await using (var output = new FileStream(path, FileMode.CreateNew, FileAccess.Write, FileShare.None, 65536, true))
            using (var hash = IncrementalHash.CreateHash(HashAlgorithmName.SHA256))
            {
                var buffer = new byte[65536]; long total = 0;
                while (true)
                {
                    var count = await input.ReadAsync(buffer, cancellation); if (count == 0) break;
                    total += count; if (total > release.Bytes) throw new FormatException("Update size mismatch");
                    hash.AppendData(buffer, 0, count); await output.WriteAsync(buffer.AsMemory(0, count), cancellation);
                }
                if (total != release.Bytes || !CryptographicOperations.FixedTimeEquals(hash.GetHashAndReset(), Convert.FromHexString(release.Sha256))) throw new FormatException("Update verification failed");
            }
            return path;
        }
        catch { if (File.Exists(path)) File.Delete(path); throw; }
    }
    private static void RequireSuccess(HttpResponseMessage response) { if (response.StatusCode != HttpStatusCode.OK) throw new HttpRequestException("The NOVA update service is unavailable. Try again later."); }
    public void Dispose() => http.Dispose();
}
