using QuestPDF.Fluent;
using QuestPDF.Helpers;
using QuestPDF.Infrastructure;
using SmartShuttle.Models;
using SmartShuttle.Repositories;

namespace SmartShuttle.Menus;

public class PenumpangMenu : MenuBase
{
    public PenumpangMenu(AppRepositories repo) : base(repo) { }

    public override string Nama => "Penumpang";

    public override void Menu()
    {
        bool kembali = false;
        while (!kembali)
        {
            Konsol.Bersihkan();
            TampilkanHeader();
            Console.WriteLine("--- MODE PENUMPANG ---");
            Console.WriteLine("1. Lihat Rute & Jadwal");
            Console.WriteLine("2. Cari Jadwal");
            Console.WriteLine("3. Pesan Tiket");
            Console.WriteLine("4. Lihat Riwayat Tiket");
            Console.WriteLine("5. Ubah Tiket");
            Console.WriteLine("6. Batalkan Tiket");
            Console.WriteLine("7. Kembali ke Menu Utama");
            string p = Konsol.Baca("Pilih [1-7]: ");

            switch (p)
            {
                case "1": LihatRuteJadwal(); break;
                case "2": CariJadwal(); break;
                case "3": PesanTiket(); break;
                case "4": LihatRiwayat(); break;
                case "5": UbahTiket(); break;
                case "6": BatalkanTiket(); break;
                case "7": kembali = true; break;
                default:
                    Console.WriteLine("\nPilihan tidak valid!");
                    Konsol.Jeda();
                    break;
            }
        }
    }

    private void LihatRuteJadwal()
    {
        Konsol.Bersihkan();
        Console.WriteLine("=== RUTE & JADWAL TERSEDIA ===");
        TampilkanJadwal(Repo.Jadwals.GetAll());
        Konsol.Jeda();
    }

    private void CariJadwal()
    {
        Konsol.Bersihkan();
        Console.WriteLine("=== CARI JADWAL ===");
        string keyword = Konsol.Baca("Kata kunci asal/tujuan: ").Trim().ToLower();

        var hasil = Repo.Jadwals.GetAll()
            .Where(j => (j.Rute != null && j.Rute.Asal.ToLower().Contains(keyword)) ||
                        (j.Rute != null && j.Rute.Tujuan.ToLower().Contains(keyword)))
            .OrderBy(j => j.Id)
            .ToList();

        Console.WriteLine();
        if (hasil.Count == 0)
            Console.WriteLine("Jadwal tidak ditemukan.");
        else
            TampilkanJadwal(hasil);

        Konsol.Jeda();
    }

    private void PesanTiket()
    {
        Konsol.Bersihkan();
        Console.WriteLine("=== PESAN TIKET ===");
        TampilkanJadwal(Repo.Jadwals.GetAll());

        int id = Konsol.BacaInt("\nID Jadwal yang dipesan: ");
        var jadwal = Repo.Jadwals.GetById(id);

        if (jadwal == null)
        {
            Console.WriteLine("\nJadwal tidak ditemukan.");
            Konsol.Jeda();
            return;
        }

        int qty = Konsol.BacaInt($"Jumlah kursi (tersedia {jadwal.KursiTersedia}): ");
        if (qty <= 0 || qty > jadwal.KursiTersedia)
        {
            Console.WriteLine("\nJumlah kursi tidak valid atau stok tidak mencukupi.");
            Konsol.Jeda();
            return;
        }

        string nama = Konsol.Baca("Nama Penumpang: ");
        if (string.IsNullOrWhiteSpace(nama)) nama = "Umum";

        decimal total = jadwal.HargaTiket * qty;
        Console.WriteLine($"\nTotal bayar: Rp {total:N0}");
        decimal bayar = Konsol.BacaDecimal("Uang bayar (Rp): ");
        if (bayar < total)
        {
            Console.WriteLine("\nUang bayar kurang. Pemesanan dibatalkan.");
            Konsol.Jeda();
            return;
        }

        decimal kembalian = bayar - total;
        string kode = $"TKT-{DateTime.Now:yyyyMMddHHmmss}-{Guid.NewGuid().ToString("N")[..6].ToUpper()}";

        var tiket = new Tiket
        {
            JadwalId = jadwal.Id,
            KodeTiket = kode,
            NamaPenumpang = nama,
            JumlahKursi = qty,
            TotalBayar = total,
            TanggalPesan = DateTime.Now
        };

        // Create + update stok kursi dijalankan dalam satu transaksi SQLite.
        Repo.Tikets.CreateBooking(tiket, jadwal.KursiTersedia);
        int sisaKursi = jadwal.KursiTersedia - qty;

        Console.WriteLine($"\nPemesanan berhasil! Kode tiket: {kode}");
        Console.WriteLine($"Kembalian: Rp {kembalian:N0}");
        Console.WriteLine($"Sisa kursi: {sisaKursi}");

        try
        {
            CetakTiketPdf(tiket, jadwal, bayar, kembalian);
            Console.WriteLine("Tiket PDF berhasil dicetak.");
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Tiket tersimpan, tetapi gagal mencetak PDF: {ex.Message}");
        }

        Konsol.Jeda();
    }

    private void LihatRiwayat()
    {
        Konsol.Bersihkan();
        Console.WriteLine("=== RIWAYAT TIKET ===");
        string nama = Konsol.Baca("Nama penumpang (kosongkan untuk semua): ").Trim();

        var semua = Repo.Tikets.GetAllWithDetail();
        var list = string.IsNullOrWhiteSpace(nama)
            ? semua
            : semua.Where(t => t.NamaPenumpang.ToLower().Contains(nama.ToLower())).ToList();

        if (list.Count == 0)
        {
            Console.WriteLine("\nBelum ada tiket.");
        }
        else
        {
            Console.WriteLine("------------------------------------------------------------------------------------------");
            foreach (var t in list)
            {
                var j = t.Jadwal;
                Console.WriteLine($"[{t.Id}] [{t.TanggalPesan:dd/MM/yyyy HH:mm}] {t.KodeTiket} | {t.NamaPenumpang} | " +
                                  $"{j?.Rute?.Asal}->{j?.Rute?.Tujuan} | {j?.Bus?.NamaBus} | " +
                                  $"{t.JumlahKursi} kursi | Rp {t.TotalBayar:N0}");
            }
            Console.WriteLine("------------------------------------------------------------------------------------------");
            Console.WriteLine($"TOTAL : Rp {list.Sum(t => t.TotalBayar):N0}");
        }

        Konsol.Jeda();
    }

    private void UbahTiket()
    {
        Konsol.Bersihkan();
        Console.WriteLine("=== UBAH TIKET ===");

        int id = Konsol.BacaInt("ID Tiket yang diubah: ");
        var tiket = Repo.Tikets.GetByIdWithDetail(id);

        if (tiket == null)
        {
            Console.WriteLine("\nTiket tidak ditemukan.");
            Konsol.Jeda();
            return;
        }

        var jadwal = tiket.Jadwal;
        if (jadwal == null)
        {
            Console.WriteLine("\nJadwal tiket tidak ditemukan.");
            Konsol.Jeda();
            return;
        }

        Console.WriteLine($"\nData lama: {tiket.KodeTiket} | {tiket.NamaPenumpang} | " +
                          $"{tiket.JumlahKursi} kursi | Rp {tiket.TotalBayar:N0}");

        string nama = Konsol.Baca($"Nama penumpang [{tiket.NamaPenumpang}]: ");
        string qtyStr = Konsol.Baca($"Jumlah kursi [{tiket.JumlahKursi}]: ");

        int qtyBaru = tiket.JumlahKursi;
        if (!string.IsNullOrWhiteSpace(qtyStr) && int.TryParse(qtyStr, out int q))
            qtyBaru = q;

        if (qtyBaru <= 0)
        {
            Console.WriteLine("\nJumlah kursi harus lebih dari 0.");
            Konsol.Jeda();
            return;
        }

        int selisih = qtyBaru - tiket.JumlahKursi;
        if (selisih > 0 && jadwal.KursiTersedia < selisih)
        {
            Console.WriteLine($"\nKursi tidak mencukupi. Tersedia: {jadwal.KursiTersedia}.");
            Konsol.Jeda();
            return;
        }

        if (!string.IsNullOrWhiteSpace(nama)) tiket.NamaPenumpang = nama;
        tiket.JumlahKursi = qtyBaru;
        tiket.TotalBayar = jadwal.HargaTiket * qtyBaru;

        // Update + sesuaikan stok kursi dalam satu transaksi SQLite.
        Repo.Tikets.UpdateWithSeatDelta(tiket, selisih, jadwal.KursiTersedia);
        int sisaKursi = jadwal.KursiTersedia - selisih;

        Console.WriteLine("\nTiket berhasil diubah.");
        Console.WriteLine($"Nama       : {tiket.NamaPenumpang}");
        Console.WriteLine($"Jumlah kursi : {tiket.JumlahKursi}");
        Console.WriteLine($"Total bayar  : Rp {tiket.TotalBayar:N0}");
        Console.WriteLine($"Sisa kursi   : {sisaKursi}");

        Konsol.Jeda();
    }

    private void BatalkanTiket()
    {
        Konsol.Bersihkan();
        Console.WriteLine("=== BATALKAN TIKET ===");

        int id = Konsol.BacaInt("ID Tiket yang dibatalkan: ");
        var tiket = Repo.Tikets.GetByIdWithDetail(id);

        if (tiket == null)
        {
            Console.WriteLine("\nTiket tidak ditemukan.");
        }
        else
        {
            Console.WriteLine($"\n{tiket.KodeTiket} | {tiket.NamaPenumpang} | " +
                              $"{tiket.JumlahKursi} kursi | Rp {tiket.TotalBayar:N0}");
            string konfirmasi = Konsol.Baca("Batalkan tiket ini? (y/t): ").Trim().ToLower();

            if (konfirmasi == "y")
            {
                // Delete + kembalikan kursi dalam satu transaksi SQLite.
                Repo.Tikets.DeleteWithSeatReturn(tiket.Id, tiket.JadwalId,
                    tiket.JumlahKursi, tiket.Jadwal?.KursiTersedia ?? 0);
                Console.WriteLine("\nTiket berhasil dibatalkan. Kursi dikembalikan.");
            }
            else
            {
                Console.WriteLine("\nPembatalan dibatalkan.");
            }
        }

        Konsol.Jeda();
    }

    private static void TampilkanJadwal(List<Jadwal> jadwals)
    {
        Console.WriteLine("--------------------------------------------------------------------------------------");
        Console.WriteLine(string.Format("| {0,-3} | {1,-16} | {2,-22} | {3,-9} | {4,-9} | {5,10} | {6,6} |", "ID", "Bus", "Rute", "Berangkat", "Tiba", "Harga", "Kursi"));
        Console.WriteLine("--------------------------------------------------------------------------------------");
        foreach (var j in jadwals)
            Console.WriteLine(string.Format("| {0,-3} | {1,-16} | {2,-22} | {3,-9} | {4,-9} | {5,10} | {6,6} |", j.Id, j.Bus?.NamaBus ?? "-", $"{j.Rute?.Asal}-{j.Rute?.Tujuan}", j.JamBerangkat, j.JamTiba, $"Rp {j.HargaTiket:N0}", j.KursiTersedia));
        Console.WriteLine("--------------------------------------------------------------------------------------");
    }

    private static void CetakTiketPdf(Tiket tiket, Jadwal jadwal, decimal bayar, decimal kembalian)
    {
        string namaFile = $"Tiket_{tiket.TanggalPesan:yyyyMMdd_HHmmss}.pdf";

        Document.Create(container =>
        {
            container.Page(page =>
            {
                page.Size(PageSizes.A7);
                page.Margin(10);
                page.DefaultTextStyle(x => x.FontSize(9));

                page.Header().Text("=== SMARTSHUTTLE ===").AlignCenter().Bold().FontSize(11);

                page.Content().Column(col =>
                {
                    col.Spacing(3);
                    col.Item().Text($"Kode Tiket : {tiket.KodeTiket}").Bold();
                    col.Item().Text($"Penumpang  : {tiket.NamaPenumpang}");
                    col.Item().Text(new string('-', 32));
                    col.Item().Text($"Rute       : {jadwal.Rute?.Asal} -> {jadwal.Rute?.Tujuan}");
                    col.Item().Text($"Bus        : {jadwal.Bus?.NamaBus} ({jadwal.Bus?.NoPlat})");
                    col.Item().Text($"Berangkat  : {jadwal.JamBerangkat} | Tiba: {jadwal.JamTiba}");
                    col.Item().Text($"Kursi      : {tiket.JumlahKursi}");
                    col.Item().Text(new string('-', 32));
                    col.Item().Text($"TOTAL      : Rp {tiket.TotalBayar:N0}").Bold();
                    col.Item().Text($"BAYAR      : Rp {bayar:N0}");
                    col.Item().Text($"KEMBALIAN  : Rp {kembalian:N0}");
                    col.Item().Text(new string('-', 32));
                    col.Item().Text("Terima kasih telah menggunakan SmartShuttle!").AlignCenter().Italic();
                });
            });
        })
        .GeneratePdf(namaFile);
    }
}
