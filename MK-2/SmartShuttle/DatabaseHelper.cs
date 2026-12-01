using System.Globalization;
using Microsoft.Data.Sqlite;

namespace SmartShuttle;

/// <summary>
/// Menangani koneksi ke file SQLite dan inisialisasi skema tabel otomatis
/// saat program pertama kali dijalankan.
/// </summary>
public class DatabaseHelper
{
    public const string DatabaseFolder = "database";
    public const string DatabaseFileName = "smarttransport.db";

    public static string DatabasePath => Path.Combine(DatabaseFolder, DatabaseFileName);

    /// <summary>
    /// Membuka koneksi baru. Foreign key diaktifkan agar relasi PK-FK terjaga.
    /// </summary>
    public SqliteConnection GetConnection()
    {
        var connection = new SqliteConnection($"Data Source={DatabasePath}");
        connection.Open();

        using var pragma = connection.CreateCommand();
        pragma.CommandText = "PRAGMA foreign_keys = ON;";
        pragma.ExecuteNonQuery();

        return connection;
    }

    /// <summary>
    /// Membuat folder database, tabel, dan data awal bila belum ada.
    /// </summary>
    public void Initialize()
    {
        Directory.CreateDirectory(DatabaseFolder);

        using var connection = GetConnection();

        Execute(connection, @"
            CREATE TABLE IF NOT EXISTS Buses (
                Id              INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                NamaBus         TEXT    NOT NULL,
                NoPlat          TEXT    NOT NULL,
                KapasitasKursi  INTEGER NOT NULL
            );");

        Execute(connection, @"
            CREATE TABLE IF NOT EXISTS Rutes (
                Id          INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                Asal        TEXT    NOT NULL,
                Tujuan      TEXT    NOT NULL,
                JarakKm     INTEGER NOT NULL,
                TarifDasar  TEXT    NOT NULL
            );");

        Execute(connection, @"
            CREATE TABLE IF NOT EXISTS Haltes (
                Id          INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                NamaHalte   TEXT    NOT NULL,
                Lokasi      TEXT    NOT NULL,
                RuteId      INTEGER NOT NULL,
                FOREIGN KEY (RuteId) REFERENCES Rutes(Id) ON DELETE RESTRICT
            );");

        Execute(connection, @"
            CREATE TABLE IF NOT EXISTS Jadwals (
                Id              INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                BusId           INTEGER NOT NULL,
                RuteId          INTEGER NOT NULL,
                JamBerangkat    TEXT    NOT NULL,
                JamTiba         TEXT    NOT NULL,
                HargaTiket      TEXT    NOT NULL,
                KursiTersedia   INTEGER NOT NULL,
                FOREIGN KEY (BusId)  REFERENCES Buses(Id) ON DELETE RESTRICT,
                FOREIGN KEY (RuteId) REFERENCES Rutes(Id) ON DELETE RESTRICT
            );");

        Execute(connection, @"
            CREATE TABLE IF NOT EXISTS Tikets (
                Id              INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                JadwalId        INTEGER NOT NULL,
                KodeTiket       TEXT    NOT NULL,
                NamaPenumpang   TEXT    NOT NULL,
                JumlahKursi     INTEGER NOT NULL,
                TotalBayar      TEXT    NOT NULL,
                TanggalPesan    TEXT    NOT NULL,
                FOREIGN KEY (JadwalId) REFERENCES Jadwals(Id) ON DELETE RESTRICT
            );");

        Seed(connection);
    }

    private static void Seed(SqliteConnection connection)
    {
        if (Count(connection, "Buses") == 0)
        {
            Execute(connection, "INSERT INTO Buses (Id, NamaBus, NoPlat, KapasitasKursi) VALUES (@id, @nama, @plat, @kursi);",
                ("@id", 1), ("@nama", "Bus A"), ("@plat", "B 1234 ABC"), ("@kursi", 40));
            Execute(connection, "INSERT INTO Buses (Id, NamaBus, NoPlat, KapasitasKursi) VALUES (@id, @nama, @plat, @kursi);",
                ("@id", 2), ("@nama", "Bus B"), ("@plat", "B 5678 DEF"), ("@kursi", 35));
            Execute(connection, "INSERT INTO Buses (Id, NamaBus, NoPlat, KapasitasKursi) VALUES (@id, @nama, @plat, @kursi);",
                ("@id", 3), ("@nama", "Bus C"), ("@plat", "B 9012 GHI"), ("@kursi", 30));
        }

        if (Count(connection, "Rutes") == 0)
        {
            InsertRute(connection, 1, "Jakarta", "Bandung", 150, 50000m);
            InsertRute(connection, 2, "Bandung", "Yogyakarta", 350, 90000m);
            InsertRute(connection, 3, "Jakarta", "Semarang", 420, 110000m);
        }

        if (Count(connection, "Haltes") == 0)
        {
            Execute(connection, "INSERT INTO Haltes (Id, NamaHalte, Lokasi, RuteId) VALUES (@id, @nama, @lokasi, @rute);",
                ("@id", 1), ("@nama", "Terminal Kampung Rambutan"), ("@lokasi", "Jakarta Timur"), ("@rute", 1));
            Execute(connection, "INSERT INTO Haltes (Id, NamaHalte, Lokasi, RuteId) VALUES (@id, @nama, @lokasi, @rute);",
                ("@id", 2), ("@nama", "Terminal Leuwi Panjang"), ("@lokasi", "Bandung"), ("@rute", 1));
            Execute(connection, "INSERT INTO Haltes (Id, NamaHalte, Lokasi, RuteId) VALUES (@id, @nama, @lokasi, @rute);",
                ("@id", 3), ("@nama", "Terminal Giwangan"), ("@lokasi", "Yogyakarta"), ("@rute", 2));
        }

        if (Count(connection, "Jadwals") == 0)
        {
            InsertJadwal(connection, 1, 1, 1, "07:00", "10:30", 55000m, 40);
            InsertJadwal(connection, 2, 2, 2, "08:30", "15:00", 95000m, 35);
            InsertJadwal(connection, 3, 3, 3, "19:00", "03:00", 115000m, 30);
        }
    }

    private static void InsertRute(SqliteConnection c, int id, string asal, string tujuan, int jarak, decimal tarif) =>
        Execute(c, "INSERT INTO Rutes (Id, Asal, Tujuan, JarakKm, TarifDasar) VALUES (@id, @asal, @tujuan, @jarak, @tarif);",
            ("@id", id), ("@asal", asal), ("@tujuan", tujuan), ("@jarak", jarak),
            ("@tarif", tarif.ToString(CultureInfo.InvariantCulture)));

    private static void InsertJadwal(SqliteConnection c, int id, int bus, int rute, string berangkat, string tiba, decimal harga, int kursi) =>
        Execute(c, @"INSERT INTO Jadwals (Id, BusId, RuteId, JamBerangkat, JamTiba, HargaTiket, KursiTersedia)
                     VALUES (@id, @bus, @rute, @berangkat, @tiba, @harga, @kursi);",
            ("@id", id), ("@bus", bus), ("@rute", rute), ("@berangkat", berangkat), ("@tiba", tiba),
            ("@harga", harga.ToString(CultureInfo.InvariantCulture)), ("@kursi", kursi));

    private static int Count(SqliteConnection connection, string table)
    {
        using var cmd = connection.CreateCommand();
        cmd.CommandText = $"SELECT COUNT(*) FROM {table};";
        return Convert.ToInt32(cmd.ExecuteScalar());
    }

    /// <summary>
    /// Menjalankan perintah SQL dengan parameter agar aman dari SQL injection.
    /// </summary>
    public static void Execute(SqliteConnection connection, string sql, params (string Name, object Value)[] parameters)
    {
        using var cmd = connection.CreateCommand();
        cmd.CommandText = sql;
        foreach (var (name, value) in parameters)
            cmd.Parameters.AddWithValue(name, value);
        cmd.ExecuteNonQuery();
    }

    /// <summary>
    /// Mengambil Id auto-increment terakhir dari koneksi yang sedang dipakai.
    /// </summary>
    public static long LastInsertRowId(SqliteConnection connection)
    {
        using var cmd = connection.CreateCommand();
        cmd.CommandText = "SELECT last_insert_rowid();";
        return Convert.ToInt64(cmd.ExecuteScalar());
    }

    /// <summary>
    /// Versi LastInsertRowId yang mengikutsertakan transaksi aktif.
    /// </summary>
    public static long LastInsertRowId(SqliteConnection connection, SqliteTransaction transaction)
    {
        using var cmd = connection.CreateCommand();
        cmd.Transaction = transaction;
        cmd.CommandText = "SELECT last_insert_rowid();";
        return Convert.ToInt64(cmd.ExecuteScalar());
    }

    /// <summary>
    /// Versi Execute yang mengikutsertakan transaksi, dipakai saat beberapa
    /// tabel harus berubah bersamaan (misal tiket + kursi jadwal).
    /// </summary>
    public static void Execute(SqliteConnection connection, SqliteTransaction transaction,
        string sql, params (string Name, object Value)[] parameters)
    {
        using var cmd = connection.CreateCommand();
        cmd.Transaction = transaction;
        cmd.CommandText = sql;
        foreach (var (name, value) in parameters)
            cmd.Parameters.AddWithValue(name, value);
        cmd.ExecuteNonQuery();
    }
}
