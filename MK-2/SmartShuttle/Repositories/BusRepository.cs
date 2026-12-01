using Microsoft.Data.Sqlite;
using SmartShuttle.Models;

namespace SmartShuttle.Repositories;

/// <summary>
/// Repository CRUD untuk tabel Buses memakai SqliteCommand parameterized query.
/// </summary>
public class BusRepository
{
    private readonly DatabaseHelper _db;

    public BusRepository(DatabaseHelper db) => _db = db;

    public List<Bus> GetAll()
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT Id, NamaBus, NoPlat, KapasitasKursi FROM Buses ORDER BY Id;";

        var list = new List<Bus>();
        using var reader = cmd.ExecuteReader();
        while (reader.Read())
        {
            list.Add(new Bus
            {
                Id = reader.GetInt32(0),
                NamaBus = reader.GetString(1),
                NoPlat = reader.GetString(2),
                KapasitasKursi = reader.GetInt32(3)
            });
        }
        return list;
    }

    public Bus? GetById(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT Id, NamaBus, NoPlat, KapasitasKursi FROM Buses WHERE Id = @id;";
        cmd.Parameters.AddWithValue("@id", id);

        using var reader = cmd.ExecuteReader();
        if (!reader.Read()) return null;

        return new Bus
        {
            Id = reader.GetInt32(0),
            NamaBus = reader.GetString(1),
            NoPlat = reader.GetString(2),
            KapasitasKursi = reader.GetInt32(3)
        };
    }

    public int Add(Bus bus)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = @"INSERT INTO Buses (NamaBus, NoPlat, KapasitasKursi)
                            VALUES (@nama, @plat, @kursi);";
        cmd.Parameters.AddWithValue("@nama", bus.NamaBus);
        cmd.Parameters.AddWithValue("@plat", bus.NoPlat);
        cmd.Parameters.AddWithValue("@kursi", bus.KapasitasKursi);
        cmd.ExecuteNonQuery();
        return Convert.ToInt32(DatabaseHelper.LastInsertRowId(connection));
    }

    public void Update(Bus bus)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection,
            @"UPDATE Buses
              SET NamaBus = @nama, NoPlat = @plat, KapasitasKursi = @kursi
              WHERE Id = @id;",
            ("@nama", bus.NamaBus), ("@plat", bus.NoPlat), ("@kursi", bus.KapasitasKursi), ("@id", bus.Id));
    }

    public void Delete(int id)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection, "DELETE FROM Buses WHERE Id = @id;", ("@id", id));
    }

    public bool IsUsedByJadwal(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT COUNT(*) FROM Jadwals WHERE BusId = @id;";
        cmd.Parameters.AddWithValue("@id", id);
        return Convert.ToInt32(cmd.ExecuteScalar()) > 0;
    }
}
