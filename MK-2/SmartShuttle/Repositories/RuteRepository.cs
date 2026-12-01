using Microsoft.Data.Sqlite;
using SmartShuttle.Models;

namespace SmartShuttle.Repositories;

/// <summary>
/// Repository CRUD untuk tabel Rutes memakai SqliteCommand parameterized query.
/// </summary>
public class RuteRepository
{
    private readonly DatabaseHelper _db;

    public RuteRepository(DatabaseHelper db) => _db = db;

    public List<Rute> GetAll()
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT Id, Asal, Tujuan, JarakKm, TarifDasar FROM Rutes ORDER BY Id;";

        var list = new List<Rute>();
        using var reader = cmd.ExecuteReader();
        while (reader.Read())
        {
            list.Add(new Rute
            {
                Id = reader.GetInt32(0),
                Asal = reader.GetString(1),
                Tujuan = reader.GetString(2),
                JarakKm = reader.GetInt32(3),
                TarifDasar = SqliteValues.Decimal(reader.GetValue(4))
            });
        }
        return list;
    }

    public Rute? GetById(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT Id, Asal, Tujuan, JarakKm, TarifDasar FROM Rutes WHERE Id = @id;";
        cmd.Parameters.AddWithValue("@id", id);

        using var reader = cmd.ExecuteReader();
        if (!reader.Read()) return null;

        return new Rute
        {
            Id = reader.GetInt32(0),
            Asal = reader.GetString(1),
            Tujuan = reader.GetString(2),
            JarakKm = reader.GetInt32(3),
            TarifDasar = SqliteValues.Decimal(reader.GetValue(4))
        };
    }

    public int Add(Rute rute)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = @"INSERT INTO Rutes (Asal, Tujuan, JarakKm, TarifDasar)
                            VALUES (@asal, @tujuan, @jarak, @tarif);";
        cmd.Parameters.AddWithValue("@asal", rute.Asal);
        cmd.Parameters.AddWithValue("@tujuan", rute.Tujuan);
        cmd.Parameters.AddWithValue("@jarak", rute.JarakKm);
        cmd.Parameters.AddWithValue("@tarif", SqliteValues.DecimalText(rute.TarifDasar));
        cmd.ExecuteNonQuery();
        return Convert.ToInt32(DatabaseHelper.LastInsertRowId(connection));
    }

    public void Update(Rute rute)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection,
            @"UPDATE Rutes
              SET Asal = @asal, Tujuan = @tujuan, JarakKm = @jarak, TarifDasar = @tarif
              WHERE Id = @id;",
            ("@asal", rute.Asal), ("@tujuan", rute.Tujuan), ("@jarak", rute.JarakKm),
            ("@tarif", SqliteValues.DecimalText(rute.TarifDasar)), ("@id", rute.Id));
    }

    public void Delete(int id)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection, "DELETE FROM Rutes WHERE Id = @id;", ("@id", id));
    }

    public bool IsUsed(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = @"SELECT (SELECT COUNT(*) FROM Haltes WHERE RuteId = @id)
                          + (SELECT COUNT(*) FROM Jadwals WHERE RuteId = @id);";
        cmd.Parameters.AddWithValue("@id", id);
        return Convert.ToInt32(cmd.ExecuteScalar()) > 0;
    }
}
