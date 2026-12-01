using Microsoft.Data.Sqlite;
using SmartShuttle.Models;

namespace SmartShuttle.Repositories;

/// <summary>
/// Repository CRUD untuk tabel Tikets memakai SqliteCommand parameterized query.
/// Transaksi dipakai agar tiket dan stok kursi selalu konsisten.
/// </summary>
public class TiketRepository
{
    private readonly DatabaseHelper _db;

    public TiketRepository(DatabaseHelper db) => _db = db;

    private const string SelectJoin = @"
        SELECT t.Id, t.JadwalId, t.KodeTiket, t.NamaPenumpang, t.JumlahKursi, t.TotalBayar, t.TanggalPesan,
               j.Id, j.BusId, j.RuteId, j.JamBerangkat, j.JamTiba, j.HargaTiket, j.KursiTersedia,
               b.NamaBus, b.NoPlat, b.KapasitasKursi,
               r.Asal, r.Tujuan, r.JarakKm, r.TarifDasar
        FROM Tikets t
        LEFT JOIN Jadwals j ON j.Id = t.JadwalId
        LEFT JOIN Buses b ON b.Id = j.BusId
        LEFT JOIN Rutes r ON r.Id = j.RuteId";

    public List<Tiket> GetAllWithDetail()
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = SelectJoin + " ORDER BY t.TanggalPesan, t.Id;";

        var list = new List<Tiket>();
        using var reader = cmd.ExecuteReader();
        while (reader.Read()) list.Add(Map(reader));
        return list;
    }

    public Tiket? GetByIdWithDetail(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = SelectJoin + " WHERE t.Id = @id;";
        cmd.Parameters.AddWithValue("@id", id);

        using var reader = cmd.ExecuteReader();
        return reader.Read() ? Map(reader) : null;
    }

    private static Tiket Map(SqliteDataReader reader)
    {
        var jadwalId = reader.GetInt32(1);

        var jadwal = new Jadwal
        {
            Id = jadwalId,
            BusId = reader.GetInt32(8),
            RuteId = reader.GetInt32(9),
            JamBerangkat = reader.GetString(10),
            JamTiba = reader.GetString(11),
            HargaTiket = SqliteValues.Decimal(reader.GetValue(12)),
            KursiTersedia = reader.GetInt32(13),
            Bus = reader.GetValue(14) != DBNull.Value
                ? new Bus
                {
                    Id = reader.GetInt32(8),
                    NamaBus = reader.GetString(14),
                    NoPlat = reader.GetString(15),
                    KapasitasKursi = reader.GetInt32(16)
                }
                : null,
            Rute = reader.GetValue(17) != DBNull.Value
                ? new Rute
                {
                    Id = reader.GetInt32(9),
                    Asal = reader.GetString(17),
                    Tujuan = reader.GetString(18),
                    JarakKm = reader.GetInt32(19),
                    TarifDasar = SqliteValues.Decimal(reader.GetValue(20))
                }
                : null
        };

        return new Tiket
        {
            Id = reader.GetInt32(0),
            JadwalId = jadwalId,
            KodeTiket = reader.GetString(2),
            NamaPenumpang = reader.GetString(3),
            JumlahKursi = reader.GetInt32(4),
            TotalBayar = SqliteValues.Decimal(reader.GetValue(5)),
            TanggalPesan = SqliteValues.DateTime(reader.GetValue(6)),
            Jadwal = jadwal
        };
    }

    /// <summary>
    /// Create tiket sekaligus mengurangi kursi jadwal dalam satu transaksi.
    /// </summary>
    public int CreateBooking(Tiket tiket, int kursiTersediaSebelum)
    {
        using var connection = _db.GetConnection();
        using var transaction = connection.BeginTransaction();
        try
        {
            int id = Insert(connection, transaction, tiket);
            JadwalRepository.UpdateSeats(connection, transaction, tiket.JadwalId,
                kursiTersediaSebelum - tiket.JumlahKursi);
            transaction.Commit();
            return id;
        }
        catch
        {
            transaction.Rollback();
            throw;
        }
    }

    private static int Insert(SqliteConnection connection, SqliteTransaction transaction, Tiket tiket)
    {
        using var cmd = connection.CreateCommand();
        cmd.Transaction = transaction;
        cmd.CommandText = @"
            INSERT INTO Tikets (JadwalId, KodeTiket, NamaPenumpang, JumlahKursi, TotalBayar, TanggalPesan)
            VALUES (@jadwal, @kode, @nama, @kursi, @total, @tanggal);";
        cmd.Parameters.AddWithValue("@jadwal", tiket.JadwalId);
        cmd.Parameters.AddWithValue("@kode", tiket.KodeTiket);
        cmd.Parameters.AddWithValue("@nama", tiket.NamaPenumpang);
        cmd.Parameters.AddWithValue("@kursi", tiket.JumlahKursi);
        cmd.Parameters.AddWithValue("@total", SqliteValues.DecimalText(tiket.TotalBayar));
        cmd.Parameters.AddWithValue("@tanggal", SqliteValues.DateTimeText(tiket.TanggalPesan));
        cmd.ExecuteNonQuery();
        return Convert.ToInt32(DatabaseHelper.LastInsertRowId(connection, transaction));
    }

    public void Update(Tiket tiket)
    {
        using var connection = _db.GetConnection();
        DatabaseHelper.Execute(connection,
            @"UPDATE Tikets
              SET JadwalId = @jadwal, KodeTiket = @kode, NamaPenumpang = @nama,
                  JumlahKursi = @kursi, TotalBayar = @total, TanggalPesan = @tanggal
              WHERE Id = @id;",
            ("@jadwal", tiket.JadwalId), ("@kode", tiket.KodeTiket), ("@nama", tiket.NamaPenumpang),
            ("@kursi", tiket.JumlahKursi), ("@total", SqliteValues.DecimalText(tiket.TotalBayar)),
            ("@tanggal", SqliteValues.DateTimeText(tiket.TanggalPesan)), ("@id", tiket.Id));
    }

    /// <summary>
    /// Update tiket + sesuaikan stok kursi. delta = jumlahKursiBaru - jumlahKursiLama.
    /// </summary>
    public void UpdateWithSeatDelta(Tiket tiket, int delta, int kursiTersediaSekarang)
    {
        using var connection = _db.GetConnection();
        using var transaction = connection.BeginTransaction();
        try
        {
            using (var cmd = connection.CreateCommand())
            {
                cmd.Transaction = transaction;
                cmd.CommandText = @"
                    UPDATE Tikets
                    SET NamaPenumpang = @nama, JumlahKursi = @kursi, TotalBayar = @total
                    WHERE Id = @id;";
                cmd.Parameters.AddWithValue("@nama", tiket.NamaPenumpang);
                cmd.Parameters.AddWithValue("@kursi", tiket.JumlahKursi);
                cmd.Parameters.AddWithValue("@total", SqliteValues.DecimalText(tiket.TotalBayar));
                cmd.Parameters.AddWithValue("@id", tiket.Id);
                cmd.ExecuteNonQuery();
            }

            JadwalRepository.UpdateSeats(connection, transaction, tiket.JadwalId,
                kursiTersediaSekarang - delta);
            transaction.Commit();
        }
        catch
        {
            transaction.Rollback();
            throw;
        }
    }

    /// <summary>
    /// Hapus tiket dan kembalikan kursi ke jadwal dalam satu transaksi.
    /// </summary>
    public void DeleteWithSeatReturn(int id, int jadwalId, int jumlahKursi, int kursiTersediaSekarang)
    {
        using var connection = _db.GetConnection();
        using var transaction = connection.BeginTransaction();
        try
        {
            DatabaseHelper.Execute(connection, transaction,
                "DELETE FROM Tikets WHERE Id = @id;", ("@id", id));
            JadwalRepository.UpdateSeats(connection, transaction, jadwalId,
                kursiTersediaSekarang + jumlahKursi);
            transaction.Commit();
        }
        catch
        {
            transaction.Rollback();
            throw;
        }
    }

    public bool IsUsedByJadwal(int id)
    {
        using var connection = _db.GetConnection();
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT COUNT(*) FROM Tikets WHERE JadwalId = @id;";
        cmd.Parameters.AddWithValue("@id", id);
        return Convert.ToInt32(cmd.ExecuteScalar()) > 0;
    }
}
