using SmartShuttle.Models;
using SmartShuttle.Repositories;

namespace SmartShuttle.Menus;

public class AdminMenu : MenuBase
{
    public AdminMenu(AppRepositories repo) : base(repo) { }

    public override string Nama => "Admin";

    public override void Menu()
    {
        bool kembali = false;
        while (!kembali)
        {
            Konsol.Bersihkan();
            TampilkanHeader();
            Console.WriteLine("--- MODE ADMIN ---");
            Console.WriteLine("1. Kelola Bus / Armada");
            Console.WriteLine("2. Kelola Rute");
            Console.WriteLine("3. Kelola Halte");
            Console.WriteLine("4. Kelola Jadwal");
            Console.WriteLine("5. Lihat Rekap Omzet");
            Console.WriteLine("6. Kembali ke Menu Utama");
            string p = Konsol.Baca("Pilih [1-6]: ");

            switch (p)
            {
                case "1": KelolaBus(); break;
                case "2": KelolaRute(); break;
                case "3": KelolaHalte(); break;
                case "4": KelolaJadwal(); break;
                case "5": LihatOmzet(); break;
                case "6": kembali = true; break;
                default:
                    Console.WriteLine("\nPilihan tidak valid!");
                    Konsol.Jeda();
                    break;
            }
        }
    }

    private void KelolaBus()
    {
        bool kembali = false;
        while (!kembali)
        {
            Konsol.Bersihkan();
            Console.WriteLine("=== KELOLA BUS / ARMADA ===");
            Console.WriteLine("1. Lihat Daftar Bus");
            Console.WriteLine("2. Tambah Bus");
            Console.WriteLine("3. Ubah Bus");
            Console.WriteLine("4. Hapus Bus");
            Console.WriteLine("5. Kembali");
            string p = Konsol.Baca("Pilih [1-5]: ");

            if (p == "1")
            {
                Konsol.Bersihkan();
                Console.WriteLine("------------------------------------------------------------------");
                Console.WriteLine(string.Format("| {0,-3} | {1,-18} | {2,-14} | {3,8} |", "ID", "Nama Bus", "No Plat", "Kursi"));
                Console.WriteLine("------------------------------------------------------------------");
                foreach (var b in Repo.Buses.GetAll())
                    Console.WriteLine(string.Format("| {0,-3} | {1,-18} | {2,-14} | {3,8} |", b.Id, b.NamaBus, b.NoPlat, b.KapasitasKursi));
                Console.WriteLine("------------------------------------------------------------------");
                Konsol.Jeda();
            }
            else if (p == "2")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== TAMBAH BUS ===");
                string nama = Konsol.Baca("Nama Bus        : ");
                string plat = Konsol.Baca("No Plat         : ");
                int kursi = Konsol.BacaInt("Kapasitas Kursi : ");
                Repo.Buses.Add(new Bus { NamaBus = nama, NoPlat = plat, KapasitasKursi = kursi });
                Console.WriteLine("\nBus berhasil ditambahkan.");
                Konsol.Jeda();
            }
            else if (p == "3")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== UBAH BUS ===");
                int id = Konsol.BacaInt("ID Bus yang diubah: ");
                var b = Repo.Buses.GetById(id);
                if (b == null)
                {
                    Console.WriteLine("\nBus tidak ditemukan.");
                }
                else
                {
                    string nama = Konsol.Baca($"Nama Bus [{b.NamaBus}]: ");
                    string plat = Konsol.Baca($"No Plat [{b.NoPlat}]: ");
                    string kursi = Konsol.Baca($"Kapasitas Kursi [{b.KapasitasKursi}]: ");

                    if (!string.IsNullOrWhiteSpace(nama)) b.NamaBus = nama;
                    if (!string.IsNullOrWhiteSpace(plat)) b.NoPlat = plat;
                    if (!string.IsNullOrWhiteSpace(kursi) && int.TryParse(kursi, out int k)) b.KapasitasKursi = k;

                    Repo.Buses.Update(b);
                    Console.WriteLine("\nBus berhasil diperbarui.");
                }
                Konsol.Jeda();
            }
            else if (p == "4")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== HAPUS BUS ===");
                int id = Konsol.BacaInt("ID Bus yang dihapus: ");
                var b = Repo.Buses.GetById(id);
                if (b == null)
                {
                    Console.WriteLine("\nBus tidak ditemukan.");
                }
                else if (Repo.Jadwals.IsUsedByBus(id))
                {
                    Console.WriteLine("\nBus tidak bisa dihapus karena masih dipakai oleh jadwal.");
                }
                else
                {
                    Repo.Buses.Delete(id);
                    Console.WriteLine("\nBus berhasil dihapus.");
                }
                Konsol.Jeda();
            }
            else if (p == "5")
            {
                kembali = true;
            }
            else
            {
                Console.WriteLine("\nPilihan tidak valid!");
                Konsol.Jeda();
            }
        }
    }

    private void KelolaRute()
    {
        bool kembali = false;
        while (!kembali)
        {
            Konsol.Bersihkan();
            Console.WriteLine("=== KELOLA RUTE ===");
            Console.WriteLine("1. Lihat Daftar Rute");
            Console.WriteLine("2. Tambah Rute");
            Console.WriteLine("3. Ubah Rute");
            Console.WriteLine("4. Hapus Rute");
            Console.WriteLine("5. Kembali");
            string p = Konsol.Baca("Pilih [1-5]: ");

            if (p == "1")
            {
                Konsol.Bersihkan();
                Console.WriteLine("-----------------------------------------------------------------------");
                Console.WriteLine(string.Format("| {0,-3} | {1,-15} | {2,-15} | {3,8} | {4,12} |", "ID", "Asal", "Tujuan", "JarakKm", "TarifDasar"));
                Console.WriteLine("-----------------------------------------------------------------------");
                foreach (var r in Repo.Rutes.GetAll())
                    Console.WriteLine(string.Format("| {0,-3} | {1,-15} | {2,-15} | {3,8} | {4,12} |", r.Id, r.Asal, r.Tujuan, r.JarakKm, $"Rp {r.TarifDasar:N0}"));
                Console.WriteLine("-----------------------------------------------------------------------");
                Konsol.Jeda();
            }
            else if (p == "2")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== TAMBAH RUTE ===");
                string asal = Konsol.Baca("Asal        : ");
                string tujuan = Konsol.Baca("Tujuan      : ");
                int jarak = Konsol.BacaInt("Jarak (km)  : ");
                decimal tarif = Konsol.BacaDecimal("Tarif dasar : ");
                Repo.Rutes.Add(new Rute { Asal = asal, Tujuan = tujuan, JarakKm = jarak, TarifDasar = tarif });
                Console.WriteLine("\nRute berhasil ditambahkan.");
                Konsol.Jeda();
            }
            else if (p == "3")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== UBAH RUTE ===");
                int id = Konsol.BacaInt("ID Rute yang diubah: ");
                var r = Repo.Rutes.GetById(id);
                if (r == null)
                {
                    Console.WriteLine("\nRute tidak ditemukan.");
                }
                else
                {
                    string asal = Konsol.Baca($"Asal [{r.Asal}]: ");
                    string tujuan = Konsol.Baca($"Tujuan [{r.Tujuan}]: ");
                    string jarak = Konsol.Baca($"Jarak km [{r.JarakKm}]: ");
                    string tarif = Konsol.Baca($"Tarif dasar [{r.TarifDasar}]: ");

                    if (!string.IsNullOrWhiteSpace(asal)) r.Asal = asal;
                    if (!string.IsNullOrWhiteSpace(tujuan)) r.Tujuan = tujuan;
                    if (!string.IsNullOrWhiteSpace(jarak) && int.TryParse(jarak, out int j)) r.JarakKm = j;
                    if (!string.IsNullOrWhiteSpace(tarif) && decimal.TryParse(tarif.Replace(",", "."), out decimal t)) r.TarifDasar = t;

                    Repo.Rutes.Update(r);
                    Console.WriteLine("\nRute berhasil diperbarui.");
                }
                Konsol.Jeda();
            }
            else if (p == "4")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== HAPUS RUTE ===");
                int id = Konsol.BacaInt("ID Rute yang dihapus: ");
                var r = Repo.Rutes.GetById(id);
                if (r == null)
                {
                    Console.WriteLine("\nRute tidak ditemukan.");
                }
                else if (Repo.Rutes.IsUsed(id) || Repo.Jadwals.IsUsedByRute(id))
                {
                    Console.WriteLine("\nRute tidak bisa dihapus karena masih dipakai halte/jadwal.");
                }
                else
                {
                    Repo.Rutes.Delete(id);
                    Console.WriteLine("\nRute berhasil dihapus.");
                }
                Konsol.Jeda();
            }
            else if (p == "5")
            {
                kembali = true;
            }
            else
            {
                Console.WriteLine("\nPilihan tidak valid!");
                Konsol.Jeda();
            }
        }
    }

    private void KelolaHalte()
    {
        bool kembali = false;
        while (!kembali)
        {
            Konsol.Bersihkan();
            Console.WriteLine("=== KELOLA HALTE ===");
            Console.WriteLine("1. Lihat Daftar Halte");
            Console.WriteLine("2. Tambah Halte");
            Console.WriteLine("3. Ubah Halte");
            Console.WriteLine("4. Hapus Halte");
            Console.WriteLine("5. Kembali");
            string p = Konsol.Baca("Pilih [1-5]: ");

            if (p == "1")
            {
                Konsol.Bersihkan();
                Console.WriteLine("------------------------------------------------------------------------------");
                Console.WriteLine(string.Format("| {0,-3} | {1,-32} | {2,-18} | {3,-20} |", "ID", "Nama Halte", "Lokasi", "Rute"));
                Console.WriteLine("------------------------------------------------------------------------------");
                foreach (var h in Repo.Haltes.GetAll())
                    Console.WriteLine(string.Format("| {0,-3} | {1,-32} | {2,-18} | {3,-20} |", h.Id, h.NamaHalte, h.Lokasi, $"{h.Rute?.Asal}-{h.Rute?.Tujuan}"));
                Console.WriteLine("------------------------------------------------------------------------------");
                Konsol.Jeda();
            }
            else if (p == "2")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== TAMBAH HALTE ===");
                Console.WriteLine("Daftar Rute:");
                foreach (var r in Repo.Rutes.GetAll())
                    Console.WriteLine($"  {r.Id}. {r.Asal} - {r.Tujuan}");

                int ruteId = Konsol.BacaInt("ID Rute    : ");
                if (Repo.Rutes.GetById(ruteId) == null)
                {
                    Console.WriteLine("Rute tidak ditemukan.");
                    Konsol.Jeda();
                    continue;
                }

                string nama = Konsol.Baca("Nama Halte : ");
                string lokasi = Konsol.Baca("Lokasi     : ");
                Repo.Haltes.Add(new Halte { NamaHalte = nama, Lokasi = lokasi, RuteId = ruteId });
                Console.WriteLine("\nHalte berhasil ditambahkan.");
                Konsol.Jeda();
            }
            else if (p == "3")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== UBAH HALTE ===");
                int id = Konsol.BacaInt("ID Halte yang diubah: ");
                var h = Repo.Haltes.GetById(id);
                if (h == null)
                {
                    Console.WriteLine("\nHalte tidak ditemukan.");
                }
                else
                {
                    string nama = Konsol.Baca($"Nama Halte [{h.NamaHalte}]: ");
                    string lokasi = Konsol.Baca($"Lokasi [{h.Lokasi}]: ");
                    string rute = Konsol.Baca($"ID Rute [{h.RuteId}]: ");

                    if (!string.IsNullOrWhiteSpace(nama)) h.NamaHalte = nama;
                    if (!string.IsNullOrWhiteSpace(lokasi)) h.Lokasi = lokasi;
                    if (!string.IsNullOrWhiteSpace(rute) && int.TryParse(rute, out int rid))
                    {
                        if (Repo.Rutes.GetById(rid) != null) h.RuteId = rid;
                        else Console.WriteLine("ID Rute tidak ditemukan, perubahan diabaikan.");
                    }

                    Repo.Haltes.Update(h);
                    Console.WriteLine("\nHalte berhasil diperbarui.");
                }
                Konsol.Jeda();
            }
            else if (p == "4")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== HAPUS HALTE ===");
                int id = Konsol.BacaInt("ID Halte yang dihapus: ");
                var h = Repo.Haltes.GetById(id);
                if (h == null)
                {
                    Console.WriteLine("\nHalte tidak ditemukan.");
                }
                else
                {
                    Repo.Haltes.Delete(id);
                    Console.WriteLine("\nHalte berhasil dihapus.");
                }
                Konsol.Jeda();
            }
            else if (p == "5")
            {
                kembali = true;
            }
            else
            {
                Console.WriteLine("\nPilihan tidak valid!");
                Konsol.Jeda();
            }
        }
    }

    private void KelolaJadwal()
    {
        bool kembali = false;
        while (!kembali)
        {
            Konsol.Bersihkan();
            Console.WriteLine("=== KELOLA JADWAL ===");
            Console.WriteLine("1. Lihat Daftar Jadwal");
            Console.WriteLine("2. Tambah Jadwal");
            Console.WriteLine("3. Ubah Jadwal");
            Console.WriteLine("4. Hapus Jadwal");
            Console.WriteLine("5. Kembali");
            string p = Konsol.Baca("Pilih [1-5]: ");

            if (p == "1")
            {
                Konsol.Bersihkan();
                TampilkanJadwal(Repo.Jadwals.GetAll());
                Konsol.Jeda();
            }
            else if (p == "2")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== TAMBAH JADWAL ===");
                Console.WriteLine("Daftar Bus:");
                foreach (var b in Repo.Buses.GetAll())
                    Console.WriteLine($"  {b.Id}. {b.NamaBus} ({b.KapasitasKursi} kursi)");

                int busId = Konsol.BacaInt("ID Bus  : ");
                var bus = Repo.Buses.GetById(busId);
                if (bus == null)
                {
                    Console.WriteLine("Bus tidak ditemukan.");
                    Konsol.Jeda();
                    continue;
                }

                Console.WriteLine("Daftar Rute:");
                foreach (var r in Repo.Rutes.GetAll())
                    Console.WriteLine($"  {r.Id}. {r.Asal} - {r.Tujuan}");

                int ruteId = Konsol.BacaInt("ID Rute : ");
                if (Repo.Rutes.GetById(ruteId) == null)
                {
                    Console.WriteLine("Rute tidak ditemukan.");
                    Konsol.Jeda();
                    continue;
                }

                string berangkat = Konsol.Baca("Jam Berangkat (HH:mm) : ");
                string tiba = Konsol.Baca("Jam Tiba (HH:mm)      : ");
                decimal harga = Konsol.BacaDecimal("Harga Tiket           : ");
                string kursiStr = Konsol.Baca($"Kursi Tersedia [{bus.KapasitasKursi}] : ");
                int kursi = string.IsNullOrWhiteSpace(kursiStr)
                    ? bus.KapasitasKursi
                    : (int.TryParse(kursiStr, out int k) ? k : bus.KapasitasKursi);

                Repo.Jadwals.Add(new Jadwal
                {
                    BusId = busId,
                    RuteId = ruteId,
                    JamBerangkat = berangkat,
                    JamTiba = tiba,
                    HargaTiket = harga,
                    KursiTersedia = kursi
                });
                Console.WriteLine("\nJadwal berhasil ditambahkan.");
                Konsol.Jeda();
            }
            else if (p == "3")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== UBAH JADWAL ===");
                int id = Konsol.BacaInt("ID Jadwal yang diubah: ");
                var j = Repo.Jadwals.GetById(id);
                if (j == null)
                {
                    Console.WriteLine("\nJadwal tidak ditemukan.");
                }
                else
                {
                    string bus = Konsol.Baca($"ID Bus [{j.BusId}]: ");
                    string rute = Konsol.Baca($"ID Rute [{j.RuteId}]: ");
                    string berangkat = Konsol.Baca($"Jam Berangkat [{j.JamBerangkat}]: ");
                    string tiba = Konsol.Baca($"Jam Tiba [{j.JamTiba}]: ");
                    string harga = Konsol.Baca($"Harga Tiket [{j.HargaTiket}]: ");
                    string kursi = Konsol.Baca($"Kursi Tersedia [{j.KursiTersedia}]: ");

                    if (!string.IsNullOrWhiteSpace(bus) && int.TryParse(bus, out int bid) && Repo.Buses.GetById(bid) != null) j.BusId = bid;
                    if (!string.IsNullOrWhiteSpace(rute) && int.TryParse(rute, out int rid) && Repo.Rutes.GetById(rid) != null) j.RuteId = rid;
                    if (!string.IsNullOrWhiteSpace(berangkat)) j.JamBerangkat = berangkat;
                    if (!string.IsNullOrWhiteSpace(tiba)) j.JamTiba = tiba;
                    if (!string.IsNullOrWhiteSpace(harga) && decimal.TryParse(harga.Replace(",", "."), out decimal h)) j.HargaTiket = h;
                    if (!string.IsNullOrWhiteSpace(kursi) && int.TryParse(kursi, out int k)) j.KursiTersedia = k;

                    Repo.Jadwals.Update(j);
                    Console.WriteLine("\nJadwal berhasil diperbarui.");
                }
                Konsol.Jeda();
            }
            else if (p == "4")
            {
                Konsol.Bersihkan();
                Console.WriteLine("=== HAPUS JADWAL ===");
                int id = Konsol.BacaInt("ID Jadwal yang dihapus: ");
                var j = Repo.Jadwals.GetById(id);
                if (j == null)
                {
                    Console.WriteLine("\nJadwal tidak ditemukan.");
                }
                else if (Repo.Tikets.IsUsedByJadwal(id))
                {
                    Console.WriteLine("\nJadwal tidak bisa dihapus karena sudah ada tiket terjual.");
                }
                else
                {
                    Repo.Jadwals.Delete(id);
                    Console.WriteLine("\nJadwal berhasil dihapus.");
                }
                Konsol.Jeda();
            }
            else if (p == "5")
            {
                kembali = true;
            }
            else
            {
                Console.WriteLine("\nPilihan tidak valid!");
                Konsol.Jeda();
            }
        }
    }

    private void LihatOmzet()
    {
        Konsol.Bersihkan();
        Console.WriteLine("=== REKAP OMZET ===");

        var tikets = Repo.Tikets.GetAllWithDetail();

        if (tikets.Count == 0)
        {
            Console.WriteLine("Belum ada tiket terjual.");
        }
        else
        {
            decimal omzet = 0;
            int totalKursi = 0;

            foreach (var t in tikets)
            {
                var j = t.Jadwal;
                Console.WriteLine($"[{t.TanggalPesan:dd/MM/yyyy HH:mm}] {t.KodeTiket} | " +
                                  $"{j?.Rute?.Asal}->{j?.Rute?.Tujuan} | {t.NamaPenumpang} " +
                                  $"({t.JumlahKursi} kursi) | Rp {t.TotalBayar:N0}");
                omzet += t.TotalBayar;
                totalKursi += t.JumlahKursi;
            }

            Console.WriteLine("--------------------------------------------------");
            Console.WriteLine($"TOTAL OMZET : Rp {omzet:N0}");
            Console.WriteLine($"TOTAL KURSI : {totalKursi}");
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
}
