# backoffice-SmartShuttle

Repository gabungan **PSAS SmartShuttle** untuk tiga mata kuliah: **MK2**, **MK3**, dan **MK4**.

- **Tema kelas:** Smart Transportation
- **Kelas:** XI PPLG 5
- **Kelompok:** 5
- **Tautan repository GitHub:** https://github.com/XycawkELL/backoffice-smartshuttle.git

> Repository ini adalah satu Git repo yang berisi seluruh source code ketiga modul.
> Folder asli `github gabungan MK\MK-2`, `MK-3`, dan `MK-4` sengaja dibiarkan utuh;
> salinan yang sudah dibersihkan ada di sini.

---

## Identitas Anggota dan Pembagian Peran

| No. | Nama | No. Absen | Peran | Fokus di Repository |
|---|---|---|---|---|
| 1 | Akmal Rizki P.A | 02 | Frontend | MK3 — tampilan web, HTML/CSS/JavaScript, dashboard admin |
| 2 | Ataya Fathan P | 06 | Backend dan Database | MK3 — PHP Native, MySQL, API, autentikasi dan pembayaran |
| 3 | Praditya Artha B | 22 | Pengujian dan Dokumentasi | README gabungan, panduan instalasi, dan pengujian fitur |
| 4 | Raditya Aryayudha P | 26 | UI/UX Design menggunakan Figma | Desain antarmuka web dan aplikasi |

---

## Deskripsi Aplikasi

SmartShuttle adalah sistem operasional transportasi berbasis bus yang dibangun dalam tiga bentuk aplikasi:

| Modul | Aplikasi | IDE | Teknologi | Fungsi Utama |
|---|---|---|---|---|
| **MK-2** | SmartShuttle (CLI) | Visual Studio Community 2022 | C# / .NET 8, SQLite, QuestPDF | Kelola armada, rute, halte, jadwal, pemesanan tiket, dan cetak tiket PDF |
| **MK-3** | Backoffice SmartShuttle (Web) | Visual Studio Code | PHP Native, MySQL, HTML, CSS, JavaScript | Dashboard admin, login/registrasi, kelola akun & jadwal, pemesanan, laporan, pembayaran Midtrans sandbox, reset kata sandi |
| **MK-4** | SmartShuttle Bus (Android) | Android Studio | Kotlin, Android SDK, Gradle | Aplikasi mobile SmartShuttle Bus |

---

## Struktur Repository

```text
backoffice-SmartShuttle/
├─ README.md              ← dokumen ini
├─ .gitignore             ← aturan pengecualian global
├─ MK-2/                  ← project Visual Studio Community (.NET 8)
│  ├─ SmartShuttle.sln
│  ├─ SmartShuttle/
│  ├─ database/
│  ├─ docs/
│  └─ assets/
├─ MK-3/                  ← project Visual Studio Code (PHP)
│  ├─ api/
│  ├─ assets/
│  ├─ css/
│  ├─ js/
│  ├─ index.html
│  ├─ login.html
│  ├─ admin.html
│  └─ register.html
└─ MK-4/                  ← project Android Studio
   ├─ app/
   ├─ gradle/
   ├─ build.gradle
   ├─ settings.gradle
   └─ gradlew
```

---

## Cara Instalasi dan Menjalankan

### 1. Clone repository

```powershell
git clone https://github.com/XycawkELL/backoffice-smartshuttle.git
cd backoffice-smartshuttle
```

### 2. MK-2 — Visual Studio Community

**Persyaratan:** .NET 8 SDK dan Visual Studio Community 2022.

Lewat Visual Studio:

1. Buka `MK-2\SmartShuttle.sln`.
2. Tunggu **NuGet restore** selesai.
3. Tekan **F5** atau klik **Start**.

Lewat command line:

```powershell
cd MK-2
dotnet restore
dotnet build
dotnet run --project SmartShuttle\SmartShuttle.csproj
```

Database SQLite `MK-2\database\smarttransport.db` dibuat otomatis oleh `DatabaseHelper` saat aplikasi pertama dijalankan. Tiket PDF hasil cetak diabaikan oleh Git.

### 3. MK-3 — Visual Studio Code

**Persyaratan:** XAMPP (Apache + MySQL), PHP 8.x, dan Composer.

```powershell
cd MK-3
composer install
```

1. Letakkan folder repository di `C:\XAMPP\htdocs` (atau buat *junction* ke folder tersebut).
2. Jalankan **Apache** dan **MySQL** dari XAMPP Control Panel.
3. Database `smartshuttle_db` dan tabelnya dibuat otomatis oleh `api\db.php` saat API pertama dipanggil. Jika tersedia file `.sql`, import lewat `http://localhost/phpmyadmin`.
4. Buka browser:

```text
http://localhost/backoffice-smartshuttle/MK-3/
http://localhost/backoffice-smartshuttle/MK-3/login.html
http://localhost/backoffice-smartshuttle/MK-3/admin.html
```

> Catatan: panduan lama `MK-3\PANDUAN-XAMPP.md` memakai URL `http://localhost/bus/` karena project dulu di-*junction* ke `htdocs\bus`. Pada repo gabungan, sesuaikan path sesuai nama folder di `htdocs`.

**Konfigurasi sensitif (tidak di-commit):**

- `vendor/` dan `.env` — dikecualikan sesuai ketentuan MK3.
- `api\midtrans-config.local.php` — isi Server Key Sandbox Midtrans.
- `api\smtp-config.local.php` — isi App Password Gmail. Contoh kosong ada di `api\smtp-config.local.example.php`.

Gunakan variabel lingkungan untuk `MIDTRANS_SERVER_KEY`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_APP_PASSWORD`, `SMTP_FROM`, dan `SMTP_FROM_NAME`, lalu restart Apache.

### 4. MK-4 — Android Studio

**Persyaratan:** Android Studio, Android SDK, dan JDK yang disarankan Gradle wrapper.

1. Buka folder `MK-4` di Android Studio (**File → Open**).
2. Tunggu **Gradle Sync**.
3. Pilih emulator/perangkat lalu klik **Run**.

Lewat command line:

```powershell
cd MK-4
.\gradlew assembleDebug
```

Detail lengkap ada di `MK-4\README.md`.

---

## Informasi Tambahan Sesuai Jobsheet

### Aturan repository

- Seluruh **source code** ketiga modul disimpan di sini.
- **Tidak disimpan:** `vendor/`, `node_modules/`, `.env`, file hasil build (`bin/`, `obj/`, `build/`, `.gradle/`), `local.properties`, serta konfigurasi lokal yang berisi kunci/rahasia.
- Setiap commit memakai pesan yang jelas dan deskriptif, misalnya:
  - `chore: init struktur monorepo backoffice-smartshuttle`
  - `feat(mk2): tambah aplikasi konsol SmartShuttle .NET 8`
  - `feat(mk3): tambah backoffice web PHP dan MySQL`
  - `feat(mk4): tambah project Android SmartShuttle Bus`
  - `docs: tambah README identitas anggota dan panduan instalasi`

### Dokumen modul

README asli tiap modul tetap disimpan sebagai referensi jobsheet masing-masing:

- `MK-2\README.md` — use case, arsitektur OOP, dan struktur database SQLite.
- `MK-3\README.md` — identitas anggota, fitur, dan instalasi XAMPP.
- `MK-3\PANDUAN-XAMPP.md` — panduan lengkap database, admin, Midtrans, dan SMTP.

Tautan repo lama yang masih tertulis di dokumen tersebut adalah sumber asal tiap modul. **Tautan repository gabungan yang berlaku adalah** https://github.com/XycawkELL/backoffice-smartshuttle.git.
