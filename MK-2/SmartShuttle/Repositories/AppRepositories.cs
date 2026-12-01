namespace SmartShuttle.Repositories;

/// <summary>
/// Kumpulan repository yang dipakai menu CLI.
/// </summary>
public class AppRepositories
{
    public BusRepository Buses { get; }
    public RuteRepository Rutes { get; }
    public HalteRepository Haltes { get; }
    public JadwalRepository Jadwals { get; }
    public TiketRepository Tikets { get; }

    public AppRepositories(DatabaseHelper db)
    {
        Buses = new BusRepository(db);
        Rutes = new RuteRepository(db);
        Haltes = new HalteRepository(db);
        Jadwals = new JadwalRepository(db);
        Tikets = new TiketRepository(db);
    }
}
