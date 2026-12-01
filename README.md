<div align="center">

# Hai, Kelompok Lima 👋

**Siswa XI PPLG 5 • Web, Desktop & Mobile Developer**

Kami suka membangun aplikasi yang rapi, fungsional, dan bisa dipakai beneran.  
Fokus saat ini: project **SmartShuttle** dan pengembangan aplikasi web, desktop, dan mobile.

[![GitHub](https://img.shields.io/badge/GitHub-XycawkELL-181717?style=for-the-badge&logo=github)](https://github.com/XycawkELL)
[![Email](https://img.shields.io/badge/Email-Contact-EA4335?style=for-the-badge&logo=gmail&logoColor=white)](mailto:fakselll11@gmail.com)

</div>

---

## Tentang Kami

- 🔭 Lagi ngerjain: **SmartShuttle** — sistem transportasi bus dalam bentuk CLI, Web Backoffice, dan Android.
- 🌱 Lagi belajar: **Laravel, Android Development, dan Backend API**.
- 🛠️ Tech yang sering dipakai: PHP, C#, Kotlin, JavaScript, MySQL, SQLite.
- 🎯 Target: bikin project yang clean, terdokumentasi, dan mudah dipakai.

## Tech Stack

<div align="center">

![C#](https://img.shields.io/badge/C%23-512BD4?style=for-the-badge&logo=csharp&logoColor=white)
![.NET](https://img.shields.io/badge/.NET-512BD4?style=for-the-badge&logo=dotnet&logoColor=white)
![PHP](https://img.shields.io/badge/PHP-777BB4?style=for-the-badge&logo=php&logoColor=white)
![Laravel](https://img.shields.io/badge/Laravel-FF2D20?style=for-the-badge&logo=laravel&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![JavaScript](https://img.shields.io/badge/JavaScript-F7DF1E?style=for-the-badge&logo=javascript&logoColor=black)
![HTML5](https://img.shields.io/badge/HTML5-E34F26?style=for-the-badge&logo=html5&logoColor=white)
![CSS3](https://img.shields.io/badge/CSS3-1572B6?style=for-the-badge&logo=css3&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-003B57?style=for-the-badge&logo=sqlite&logoColor=white)
![Android Studio](https://img.shields.io/badge/Android_Studio-3DDC84?style=for-the-badge&logo=androidstudio&logoColor=white)
![Git](https://img.shields.io/badge/Git-F05032?style=for-the-badge&logo=git&logoColor=white)

</div>

## Featured Projects

| Project | Deskripsi | Tech |
|---|---|---|
| [**backoffice-smartshuttle**](https://github.com/XycawkELL/backoffice-smartshuttle) | Monorepo gabungan SmartShuttle: CLI admin/pemesanan, web backoffice, dan aplikasi Android. | C#, .NET, PHP Native, MySQL, Kotlin, JS |
| [**psas-pbtgm-kel5-smartshuttle**](https://github.com/XycawkELL/psas-pbtgm-kel5-smartshuttle) | Aplikasi CLI Smart Transportation dengan SQLite dan cetak tiket PDF. | C#, SQLite, QuestPDF |
| [**Laravel_XI-PPLG-5_06**](https://github.com/XycawkELL/Laravel_XI-PPLG-5_06) | Project pembelajaran Laravel kelas XI PPLG 5. | Laravel, Blade, PHP |

## GitHub Stats

<div align="center">

<img height="170" src="https://github-readme-stats.vercel.app/api?username=XycawkELL&show_icons=true&theme=tokyonight&hide_border=true&rank_icon=github" />
<img height="170" src="https://github-readme-stats.vercel.app/api/top-langs/?username=XycawkELL&layout=compact&theme=tokyonight&hide_border=true" />

</div>

---

## Penjelasan README Lama (backoffice-smartshuttle)

<details>
<summary><b>Klik untuk lihat isi penjelasan README lama</b></summary>

<br>

# backoffice-SmartShuttle

Repository gabungan **PSAS SmartShuttle** untuk tiga mata Pelajaran: **MK2**, **MK3**, dan **MK4**.

- **Tema kelas:** Smart Transportation
- **Kelas:** XI PPLG 5
- **Kelompok:** 5
- **Tautan repository GitHub:** https://github.com/XycawkELL/backoffice-smartshuttle.git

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

### Dokumen modul

README asli tiap modul tetap disimpan sebagai referensi jobsheet masing-masing:

- `MK-2\README.md` — use case, arsitektur OOP, dan struktur database SQLite.
- `MK-3\README.md` — identitas anggota, fitur, dan instalasi XAMPP.
- `MK-3\PANDUAN-XAMPP.md` — panduan lengkap database, admin, Midtrans, dan SMTP.

Tautan repo lama yang masih tertulis di dokumen tersebut adalah sumber asal tiap modul. **Tautan repository gabungan yang berlaku adalah** https://github.com/XycawkELL/backoffice-smartshuttle.git.

</details>

---

<div align="center">

*“Build. Learn. Improve.”*

</div>
