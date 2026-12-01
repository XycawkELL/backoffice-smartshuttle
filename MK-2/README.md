# SmartShuttle

Aplikasi konsol (CLI) untuk PSAS MK2 Pemrograman Berbasis Teks, Grafis dan Multimedia.
Tema kelas: **Smart Transportation** (XI PPLG 5), Kelompok 5.

- Target framework: **.NET 8** (`RollForward=Major`, tetap bisa dijalankan di runtime .NET 9/10)
- Database: **SQLite** — `database/smarttransport.db`
- Cetak tiket: **QuestPDF** (lisensi Community, ukuran A7)
- Repository: https://github.com/XycawkELL/psas-pbtgm-kel5-smartshuttle

> **Catatan keamanan:** repository ini hanya berisi source code, dokumen, dan gambar.
> Tidak ada file `.exe`, `.dll`, `.pdb`, `.bat`, atau `.cmd` yang disimpan/di-commit,
> sehingga antivirus tidak mendeteksi "program tidak dikenal" dari berkas hasil build.
> Executable dibuat sendiri oleh Visual Studio / `dotnet build` dari source ini.

## Fitur

### Admin
- Kelola Bus / Armada (Create, Read, Update, Delete)
- Kelola Rute (CRUD)
- Kelola Halte (CRUD)
- Kelola Jadwal (CRUD)
- Lihat Rekap Omzet

### Penumpang
- Lihat Rute & Jadwal
- Cari Jadwal berdasarkan asal/tujuan
- Pesan tiket (cek kursi, bayar, kurangi kursi, cetak PDF)
- Lihat Riwayat Tiket
- Ubah tiket (nama & jumlah kursi, stok/total otomatis disesuaikan)
- Batalkan tiket (kursi dikembalikan ke jadwal)

CRUD lengkap: **Admin** = Create–Read–Update–Delete pada Bus/Rute/Halte/Jadwal; **Penumpang** = Create (`Pesan`), Read (`Lihat`/`Cari`/`Riwayat`), Update (`Ubah`), Delete (`Batalkan`) pada Tiket.

## Menjalankan di Visual Studio Community 2022

1. Buka file `SmartShuttle.sln` (File → Open → Project/Solution).
2. Tunggu NuGet restore selesai.
3. Tekan **F5** atau klik **Start**.

## Menjalankan lewat Command Prompt

```cmd
cd /d <lokasi folder proyek SmartShuttle>
dotnet restore
dotnet build
dotnet run --project SmartShuttle\SmartShuttle.csproj
```

## Struktur database

Database dibuat otomatis oleh `DatabaseHelper` pada folder `database/` saat aplikasi pertama kali dijalankan. File `database/smarttransport.db` sengaja disimpan di repository agar bisa langsung dibuka dengan **DB Browser for SQLite** saat presentasi.

Tabel: `Buses`, `Rutes`, `Haltes`, `Jadwals`, `Tikets` (relasi PK–FK).
Seluruh operasi CRUD memakai `SqliteCommand` dengan parameterized query melalui class Repository.

File lain yang dibuat saat aplikasi berjalan (di current working directory):

- `Tiket_yyyyMMdd_HHmmss.pdf` — tiket hasil cetak (diabaikan oleh Git)

## Arsitektur OOP

- **Models**: `Bus`, `Rute`, `Halte`, `Jadwal`, `Tiket`
- **Repositories**: `BusRepository`, `RuteRepository`, `HalteRepository`, `JadwalRepository`, `TiketRepository`, `AppRepositories`
- **Menus**: `MenuBase` (abstract) → `AdminMenu`, `PenumpangMenu` (override `Nama`, `Menu`)
- **Utilitas**: `Konsol`, `DatabaseHelper`, `SqliteValues`

## Dokumen PSAS

- [`docs/USE_CASE.md`](docs/USE_CASE.md) — daftar aktor, diagram, dan spesifikasi lengkap UC-01–UC-13
- [`assets/`](assets/) — gambar diagram, screenshot tiap use case, dan bukti data SQLite

> `Laporan.pdf`, `Readme.txt`, dan `Link_GitHub.txt` **tidak di-commit ke GitHub**.
> Ketiga file tersebut dikumpulkan terpisah sesuai lembar pengumpulan jobsheet.
