using QuestPDF.Infrastructure;
using SmartShuttle.Menus;
using SmartShuttle.Repositories;

namespace SmartShuttle;

class Program
{
    static void Main(string[] args)
    {
        QuestPDF.Settings.License = LicenseType.Community;

        var db = new DatabaseHelper();
        db.Initialize();
        var repos = new AppRepositories(db);

        // Polymorphism: kedua menu disimpan sebagai MenuBase, method Menu()
        // dipanggil melalui referensi base class.
        MenuBase adminMenu = new AdminMenu(repos);
        MenuBase penumpangMenu = new PenumpangMenu(repos);

        bool selesai = false;
        while (!selesai)
        {
            Konsol.Bersihkan();
            Console.WriteLine("==========================================");
            Console.WriteLine("      SMARTSHUTTLE - CLI");
            Console.WriteLine("==========================================");
            Console.WriteLine("1. Mode Admin");
            Console.WriteLine("2. Mode Penumpang");
            Console.WriteLine("3. Keluar");
            string pilihan = Konsol.Baca("Pilih [1-3]: ");

            switch (pilihan)
            {
                case "1":
                    adminMenu.Menu();
                    break;
                case "2":
                    penumpangMenu.Menu();
                    break;
                case "3":
                    selesai = true;
                    Console.WriteLine("\nTerima kasih telah menggunakan SmartShuttle.");
                    break;
                default:
                    Console.WriteLine("\nPilihan tidak valid! Tekan Enter...");
                    Console.ReadLine();
                    break;
            }
        }
    }
}
