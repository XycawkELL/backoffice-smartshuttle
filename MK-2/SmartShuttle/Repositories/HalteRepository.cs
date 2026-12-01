using Microsoft.Data.Sqlite;
using SmartShuttle.Models;

namespace SmartShuttle.Repositories;

/// <summary>
/// Repository CRUD untuk tabel Haltes memakai SqliteCommand parameterized query.
/// </summary>
public class HalteRepository
{
    private readonly DatabaseHelper _db;

    public HalteRepository(DatabaseHelper db) => _db = db;

    public List<Halte> GetAll()
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = @"
            SELECT h.Id, h.NamaHalte, h.Lokasi, h.RuteId, r.Asal, r.Tujuan, r.JarakKm, r.TarifDasar
            FROM Haltes h LEFT JOIN Rutes r ON r.Id = h.RuteId
            ORDER BY h.Id;";

        var list = new List<Halte>();
        using var reader = cmd.ExecuteReader();
        while (reader.Read())
        {
            list.Add(Map(reader));
        }
        return list;
    }

    public Halte? GetById(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = @"
            SELECT h.Id, h.NamaHalte, h.Lokasi, h.RuteId, r.Asal, r.Tujuan, r.JarakKm, r.TarifDasar
            FROM Haltes h LEFT JOIN Rutes r ON r.Id = h.RuteId
            WHERE h.Id = @id;";
        cmd.Parameters.AddWithValue("@id", id);

        using var reader = cmd.ExecuteReader();
        return reader.Read() ? Map(reader) : null;
    }

    private static Halte Map(SqliteDataReader reader)
    {
        var ruteId = reader.GetInt32(3);
        Rute? rute = null;
        if (reader.GetValue(4) != DBNull.Value)
        {
            rute = new Rute
            {
                Id = ruteId,
                Asal = reader.GetString(4),
                Tujuan = reader.GetString(5),
                JarakKm = reader.GetInt32(6),
                TarifDasar = SqliteValues.Decimal(reader.GetValue(7))
            };
        }

        return new Halte
        {
            Id = reader.GetInt32(0),
            NamaHalte = reader.GetString(1),
            Lokasi = reader.GetString(2),
            RuteId = ruteId,
            Rute = rute
        };
    }

    public int Add(Halte halte)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = @"INSERT INTO Haltes (NamaHalte, Lokasi, RuteId)
                            VALUES (@nama, @lokasi, @rute);";
        cmd.Parameters.AddWithValue("@nama", halte.NamaHalte);
        cmd.Parameters.AddWithValue("@lokasi", halte.Lokasi);
        cmd.Parameters.AddWithValue("@rute", halte.RuteId);
        cmd.ExecuteNonQuery();
        return Convert.ToInt32(DatabaseHelper.LastInsertRowId(connection));
    }

    public void Update(Halte halte)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection,
            @"UPDATE Haltes
              SET NamaHalte = @nama, Lokasi = @lokasi, RuteId = @rute
              WHERE Id = @id;",
            ("@nama", halte.NamaHalte), ("@lokasi", halte.Lokasi), ("@rute", halte.RuteId), ("@id", halte.Id));
    }

    public void Delete(int id)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection, "DELETE FROM Haltes WHERE Id = @id;", ("@id", id));
    }

    public bool IsUsedByRute(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT COUNT(*) FROM Haltes WHERE RuteId = @id;";
        cmd.Parameters.AddWithValue("@id", id);
        return Convert.ToInt32(cmd.ExecuteScalar()) > 0;
    }
}
