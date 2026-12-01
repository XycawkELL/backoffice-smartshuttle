using Microsoft.Data.Sqlite;
using SmartShuttle.Models;

namespace SmartShuttle.Repositories;

/// <summary>
/// Repository CRUD untuk tabel Jadwals memakai SqliteCommand parameterized query.
/// </summary>
public class JadwalRepository
{
    private readonly DatabaseHelper _db;

    public JadwalRepository(DatabaseHelper db) => _db = db;

    private const string SelectJoin = @"
        SELECT j.Id, j.BusId, j.RuteId, j.JamBerangkat, j.JamTiba, j.HargaTiket, j.KursiTersedia,
               b.NamaBus, b.NoPlat, b.KapasitasKursi,
               r.Asal, r.Tujuan, r.JarakKm, r.TarifDasar
        FROM Jadwals j
        LEFT JOIN Buses b ON b.Id = j.BusId
        LEFT JOIN Rutes r ON r.Id = j.RuteId";

    public List<Jadwal> GetAll()
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = SelectJoin + " ORDER BY j.Id;";

        var list = new List<Jadwal>();
        using var reader = cmd.ExecuteReader();
        while (reader.Read()) list.Add(Map(reader));
        return list;
    }

    public Jadwal? GetById(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = SelectJoin + " WHERE j.Id = @id;";
        cmd.Parameters.AddWithValue("@id", id);

        using var reader = cmd.ExecuteReader();
        return reader.Read() ? Map(reader) : null;
    }

    private static Jadwal Map(SqliteDataReader reader)
    {
        var busId = reader.GetInt32(1);
        var ruteId = reader.GetInt32(2);

        var bus = reader.GetValue(7) != DBNull.Value
            ? new Bus
            {
                Id = busId,
                NamaBus = reader.GetString(7),
                NoPlat = reader.GetString(8),
                KapasitasKursi = reader.GetInt32(9)
            }
            : null;

        var rute = reader.GetValue(10) != DBNull.Value
            ? new Rute
            {
                Id = ruteId,
                Asal = reader.GetString(10),
                Tujuan = reader.GetString(11),
                JarakKm = reader.GetInt32(12),
                TarifDasar = SqliteValues.Decimal(reader.GetValue(13))
            }
            : null;

        return new Jadwal
        {
            Id = reader.GetInt32(0),
            BusId = busId,
            RuteId = ruteId,
            JamBerangkat = reader.GetString(3),
            JamTiba = reader.GetString(4),
            HargaTiket = SqliteValues.Decimal(reader.GetValue(5)),
            KursiTersedia = reader.GetInt32(6),
            Bus = bus,
            Rute = rute
        };
    }

    public int Add(Jadwal jadwal)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = @"
            INSERT INTO Jadwals (BusId, RuteId, JamBerangkat, JamTiba, HargaTiket, KursiTersedia)
            VALUES (@bus, @rute, @berangkat, @tiba, @harga, @kursi);";
        cmd.Parameters.AddWithValue("@bus", jadwal.BusId);
        cmd.Parameters.AddWithValue("@rute", jadwal.RuteId);
        cmd.Parameters.AddWithValue("@berangkat", jadwal.JamBerangkat);
        cmd.Parameters.AddWithValue("@tiba", jadwal.JamTiba);
        cmd.Parameters.AddWithValue("@harga", SqliteValues.DecimalText(jadwal.HargaTiket));
        cmd.Parameters.AddWithValue("@kursi", jadwal.KursiTersedia);
        cmd.ExecuteNonQuery();
        return Convert.ToInt32(DatabaseHelper.LastInsertRowId(connection));
    }

    public void Update(Jadwal jadwal)
    {
        using var connection = _db.GetConnection();
        Update(connection, jadwal);
    }

    public static void Update(SqliteConnection connection, Jadwal jadwal) =>
        DatabaseHelper.Execute(connection,
            @"UPDATE Jadwals
              SET BusId = @bus, RuteId = @rute, JamBerangkat = @berangkat,
                  JamTiba = @tiba, HargaTiket = @harga, KursiTersedia = @kursi
              WHERE Id = @id;",
            ("@bus", jadwal.BusId), ("@rute", jadwal.RuteId),
            ("@berangkat", jadwal.JamBerangkat), ("@tiba", jadwal.JamTiba),
            ("@harga", SqliteValues.DecimalText(jadwal.HargaTiket)),
            ("@kursi", jadwal.KursiTersedia), ("@id", jadwal.Id));

    public static void UpdateSeats(SqliteConnection connection, int id, int kursiTersedia) =>
        DatabaseHelper.Execute(connection,
            "UPDATE Jadwals SET KursiTersedia = @kursi WHERE Id = @id;",
            ("@kursi", kursiTersedia), ("@id", id));

    public static void UpdateSeats(SqliteConnection connection, SqliteTransaction transaction,
        int id, int kursiTersedia) =>
        DatabaseHelper.Execute(connection, transaction,
            "UPDATE Jadwals SET KursiTersedia = @kursi WHERE Id = @id;",
            ("@kursi", kursiTersedia), ("@id", id));

    public void Delete(int id)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection, "DELETE FROM Jadwals WHERE Id = @id;", ("@id", id));
    }

    public bool IsUsedByTiket(int id) => CountBy("Tikets", "JadwalId", id) > 0;

    public bool IsUsedByBus(int id) => CountBy("Jadwals", "BusId", id) > 0;

    public bool IsUsedByRute(int id) => CountBy("Jadwals", "RuteId", id) > 0;

    private int CountBy(string table, string column, int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = $"SELECT COUNT(*) FROM {table} WHERE {column} = @id;";
        cmd.Parameters.AddWithValue("@id", id);
        return Convert.ToInt32(cmd.ExecuteScalar());
    }
}
