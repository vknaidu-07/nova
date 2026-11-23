using Microsoft.Data.Sqlite;
using Nova.Core;

namespace Nova.Storage;

public sealed class ProfileStore : IDisposable
{
    private readonly SqliteConnection db;
    public ProfileStore(string? path = null)
    {
        path ??= Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "NOVA", "profiles.db");
        Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(path))!);
        db = new SqliteConnection(new SqliteConnectionStringBuilder { DataSource = path }.ToString()); db.Open();
        using var version = db.CreateCommand(); version.CommandText = "PRAGMA user_version";
        var current = Convert.ToInt32(version.ExecuteScalar());
        if (current > 1) throw new InvalidOperationException("This database needs a newer NOVA version. Data was preserved.");
        if (current == 0)
        {
            using var transaction = db.BeginTransaction(); using var create = db.CreateCommand(); create.Transaction = transaction;
            create.CommandText = "CREATE TABLE IF NOT EXISTS profiles (id TEXT PRIMARY KEY, json TEXT NOT NULL); PRAGMA user_version=1;"; create.ExecuteNonQuery(); transaction.Commit();
        }
    }
    public List<Profile> List()
    {
        using var command = db.CreateCommand(); command.CommandText = "SELECT json FROM profiles ORDER BY id"; using var reader = command.ExecuteReader();
        List<Profile> profiles = []; while (reader.Read()) profiles.Add(ProfileJson.Decode(reader.GetString(0))); return profiles;
    }
    public void Save(Profile profile)
    {
        using var command = db.CreateCommand(); command.CommandText = "INSERT INTO profiles(id,json) VALUES($id,$json) ON CONFLICT(id) DO UPDATE SET json=excluded.json";
        command.Parameters.AddWithValue("$id", profile.Id); command.Parameters.AddWithValue("$json", ProfileJson.Encode(profile)); command.ExecuteNonQuery();
    }
    public void Delete(string id)
    {
        using var command = db.CreateCommand(); command.CommandText = "DELETE FROM profiles WHERE id=$id"; command.Parameters.AddWithValue("$id", id); command.ExecuteNonQuery();
    }
    public void Dispose() => db.Dispose();
}
