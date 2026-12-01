using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Nova.Core;

public sealed record PresetEntry(string Id,string Title,string Description,Uri Url,string Sha256,int Bytes,int MinAppCode)
{
    public PresetEntry Validate()
    {
        if(!Regex.IsMatch(Id,"^[a-z0-9-]{1,64}$")||string.IsNullOrWhiteSpace(Title)||Title.Length>80||Title.Any(char.IsControl)||Description.Length>600||Description.Any(c=>char.IsControl(c)&&c!='\n')||!Regex.IsMatch(Sha256,"^[0-9a-f]{64}$")||Bytes is <1 or >262144||MinAppCode<1)throw new FormatException("Invalid preset metadata");
        if(!Url.IsAbsoluteUri||Url.Scheme!="https"||Url.Host!=PresetCatalogClient.Source.Host||Url.Port!=443||Url.UserInfo.Length>0||Url.Query.Length>0||Url.Fragment.Length>0||!Regex.IsMatch(Url.AbsolutePath,"^/downloads/presets/[a-z0-9-]+-[0-9a-f]{64}\\.nova\\.json$")||!Url.AbsolutePath.EndsWith("-"+Sha256+".nova.json",StringComparison.Ordinal))throw new FormatException("Untrusted preset URL");
        return this;
    }
}
public sealed class PresetCatalogClient : IDisposable
{
    public static readonly Uri Source=new("https://nova-vknaidu-07s-projects.vercel.app/downloads/presets/catalog.json");
    private readonly HttpClient http;
    private readonly string? cache;
    public PresetCatalogClient(string? cacheDirectory=null,HttpMessageHandler? handler=null)
    {
        cache=cacheDirectory;http=new(handler ?? new HttpClientHandler{AllowAutoRedirect=false}){Timeout=TimeSpan.FromSeconds(15)};
    }
    public static IReadOnlyList<PresetEntry> Parse(byte[] bytes)
    {
        if(bytes.Length>32768)throw new FormatException("Preset catalog too large");
        try
        {
            using var doc=JsonDocument.Parse(bytes,new JsonDocumentOptions{MaxDepth=8});var root=doc.RootElement;
            if(root.GetProperty("schemaVersion").GetInt32()!=1)throw new FormatException("Unsupported preset catalog");
            var items=root.GetProperty("presets");if(items.GetArrayLength()>64)throw new FormatException("Too many presets");
            List<PresetEntry> entries=[];
            foreach(var p in items.EnumerateArray())
            {
                if(p.GetProperty("output").GetString()!="keyboardMouse")throw new FormatException("Unsupported preset input mode");
                entries.Add(new PresetEntry(p.GetProperty("id").GetString()!,p.GetProperty("title").GetString()!,p.GetProperty("description").GetString()!,new Uri(p.GetProperty("url").GetString()!,UriKind.Absolute),p.GetProperty("sha256").GetString()!,p.GetProperty("bytes").GetInt32(),p.GetProperty("minAppCode").GetInt32()).Validate());
            }
            if(entries.Select(e=>e.Id).Distinct().Count()!=entries.Count)throw new FormatException("Duplicate preset IDs");
            return entries;
        }
        catch(Exception e)when(e is JsonException or InvalidOperationException or KeyNotFoundException or OverflowException or ArgumentException){throw new FormatException("Invalid preset catalog",e);}
    }
    public static Profile Verify(PresetEntry entry,byte[] bytes)
    {
        entry.Validate();if(bytes.Length!=entry.Bytes||!CryptographicOperations.FixedTimeEquals(SHA256.HashData(bytes),Convert.FromHexString(entry.Sha256)))throw new FormatException("Preset verification failed");
        return ProfileJson.Decode(System.Text.Encoding.UTF8.GetString(bytes));
    }
    public async Task<IReadOnlyList<PresetEntry>> CatalogAsync(CancellationToken cancellation=default)
    {
        var bytes=await Fetch(Source,32768,cancellation);var entries=Parse(bytes);await Cache("catalog.json",bytes,cancellation);return entries;
    }
    public IReadOnlyList<PresetEntry>? CachedCatalog()
    {
        try{var path=cache==null?null:Path.Combine(cache,"catalog.json");return path!=null&&File.Exists(path)&&new FileInfo(path).Length<=32768?Parse(File.ReadAllBytes(path)):null;}catch(Exception e)when(e is IOException or FormatException or UnauthorizedAccessException){return null;}
    }
    public async Task<Profile> ProfileAsync(PresetEntry entry,CancellationToken cancellation=default)
    {
        entry.Validate();var name=entry.Sha256+".json";var path=cache==null?null:Path.Combine(cache,name);
        if(path!=null&&File.Exists(path)&&new FileInfo(path).Length==entry.Bytes)
            try{return Verify(entry,await File.ReadAllBytesAsync(path,cancellation));}catch(Exception e)when(e is IOException or FormatException or UnauthorizedAccessException){}
        var bytes=await Fetch(entry.Url,262144,cancellation);var profile=Verify(entry,bytes);await Cache(name,bytes,cancellation);return profile;
    }
    private async Task<byte[]> Fetch(Uri url,int limit,CancellationToken cancellation)
    {
        using var deadline=CancellationTokenSource.CreateLinkedTokenSource(cancellation);deadline.CancelAfter(TimeSpan.FromSeconds(15));
        var token=deadline.Token;
        using var request=new HttpRequestMessage(HttpMethod.Get,url);request.Headers.CacheControl=new(){NoCache=true};
        using var response=await http.SendAsync(request,HttpCompletionOption.ResponseHeadersRead,token);
        if(response.StatusCode!=System.Net.HttpStatusCode.OK)throw new HttpRequestException("Preset service unavailable");
        if(response.Content.Headers.ContentLength>limit)throw new FormatException("Preset download too large");
        await using var input=await response.Content.ReadAsStreamAsync(token);using var output=new MemoryStream();var buffer=new byte[4096];
        while(true){var count=await input.ReadAsync(buffer,token);if(count==0)break;if(output.Length+count>limit)throw new FormatException("Preset download too large");output.Write(buffer,0,count);}
        return output.ToArray();
    }
    private async Task Cache(string name,byte[] bytes,CancellationToken cancellation)
    {
        if(cache==null)return;
        try{Directory.CreateDirectory(cache);var path=Path.Combine(cache,name);await File.WriteAllBytesAsync(path+".tmp",bytes,cancellation);File.Move(path+".tmp",path,true);}catch(Exception e)when(e is IOException or UnauthorizedAccessException){}
    }
    public void Dispose()=>http.Dispose();
}
