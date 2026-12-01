using SmartShuttle.Repositories;

namespace SmartShuttle.Menus;

/// <summary>
/// Base class (abstrak) untuk seluruh menu aktor.
/// Menyediakan perilaku umum dan memaksa turunan mengimplementasikan Menu().
/// </summary>
public abstract class MenuBase
{
    protected AppRepositories Repo { get; }

    protected MenuBase(AppRepositories repo) => Repo = repo;

    /// <summary>Nama peran yang ditampilkan di header (diimplementasikan turunan).</summary>
    public abstract string Nama { get; }

    /// <summary>Alur menu (diimplementasikan turunan → polymorphism).</summary>
    public abstract void Menu();

    /// <summary>Header terminal yang dipakai bersama oleh semua menu.</summary>
    public virtual void TampilkanHeader()
    {
        Console.WriteLine("==========================================");
        Console.WriteLine($"   SMARTSHUTTLE - MODE {Nama.ToUpperInvariant()}");
        Console.WriteLine("==========================================");
    }

    protected static void PilihanTidakValid()
    {
        Console.WriteLine("\nPilihan tidak valid!");
        Konsol.Jeda();
    }
}
