# Panduan Menjalankan SmartShuttle di XAMPP

Aplikasi **SmartShuttle** kini sudah siap digunakan secara penuh dengan **Database MySQL di XAMPP** (tanpa mode demo).

---

## 🚀 1. Cara Menjalankan dengan XAMPP (Sangat Mudah)

Project ini sudah terhubung secara langsung (*Directory Junction*) ke folder:  
`D:\XAMPP\htdocs\bus`

### Langkah-langkah:
1. Buka aplikasi **XAMPP Control Panel**.
2. Klik tombol **Start** pada modul **Apache**.
3. Klik tombol **Start** pada modul **MySQL**.
4. Buka browser (Chrome / Edge / Firefox) dan kunjungi:
   👉 **`http://localhost/bus/`**
5. Untuk ke halaman login langsung:
   👉 **`http://localhost/bus/login.html`**
6. Untuk ke halaman pendaftaran:
   👉 **`http://localhost/bus/register.html`**

Jangan membuka halaman HTML langsung dari folder (`file:///...`). Login dan pendaftaran membutuhkan PHP; selalu gunakan URL `http://localhost/bus/...`.

---

## 🗄️ 2. Database MySQL (`smartshuttle_db`)

Database dan tabel `users` serta tabel operasional admin akan **terbuat secara otomatis** saat API pertama kali dipanggil. Kolom status aktif akun juga ditambahkan otomatis tanpa menghapus akun lama.

Namun jika Anda ingin melihat atau mengimpornya secara manual lewat **phpMyAdmin**:
1. Buka browser: **`http://localhost/phpmyadmin/`**
2. Klik menu **Import**.
3. Pilih file **`database.sql`** yang ada di folder project ini.
4. Klik tombol **Import / Kirim**.

### Konfigurasi Default XAMPP:
- **Host**: `127.0.0.1` (atau `localhost`)
- **Port**: `3306`
- **Username**: `root`
- **Password**: *(kosong)*
- **Database**: `smartshuttle_db`
- **Tabel**: `users` (id, name, email, phone, password, role, created_at, last_login)

## 👥 3. Login User dan Admin

Gunakan halaman masuk yang sama (`login.html`). Akun user diarahkan ke aplikasi pemesanan; akun admin diarahkan ke panel admin. Sesi admin yang membuka URL aplikasi user akan langsung diarahkan kembali ke panel admin. Registrasi publik selalu membuat akun dengan role `user`.

Untuk membuat admin pertama:
1. Daftarkan akun melalui `http://localhost/bus/register.html`.
2. Buka phpMyAdmin, pilih database `smartshuttle_db`, lalu tab **SQL**.
3. Jalankan query berikut dengan email akun yang didaftarkan:

   ```sql
   UPDATE users SET role = 'admin' WHERE email = 'email-admin-anda@example.com';
   ```

4. Masuk dengan akun tersebut melalui `http://localhost/bus/login.html`. Panel admin tersedia di `http://localhost/bus/admin.html`.

Panel admin menyediakan ringkasan akun, pencarian dan perubahan role/status akun, pengelolaan status perjalanan, pengaktifan rute, pengubahan harga dan jam jadwal, laporan, ekspor CSV, serta audit perubahan. Gunakan tombol **Tampilan User** di panel untuk membuka aplikasi sebagai admin; tautan **Panel Admin** hanya terlihat setelah sesi admin terverifikasi. Admin dapat bolak-balik tanpa keluar akun. Perubahan data dan akses admin divalidasi kembali oleh PHP di server; akun user biasa akan ditolak oleh panel/API admin. Admin aktif terakhir tidak dapat menurunkan atau menonaktifkan akunnya sendiri.

Role admin tidak dapat dipilih dari formulir pendaftaran. Daftar akun pada panel hanya bisa dimuat oleh sesi admin yang terverifikasi di server.

---

## 👤 4. Akun Pengguna Bawaan (Siap Pakai)

Jika ingin langsung mencoba masuk tanpa daftar baru:
- **Email**: `pengguna@smartshuttle.com`
- **Password**: `SmartShuttle2026`

Atau Anda bisa langsung membuat akun baru di halaman `register.html`.

---

## 🛠️ 5. File Pendukung & Fitur

| File | Fungsi |
|---|---|
| `database.sql` | Skrip skema database MySQL lengkap |
| `lihat-users.bat` | Klik 2x untuk melihat semua pengguna di database via terminal |
| `api/register.php` | Endpoint registrasi akun (disimpan ke MySQL) |
| `api/login.php` | Endpoint autentikasi (verifikasi password bcrypt) |
| `api/password-reset.php` | Pengiriman dan verifikasi kode reset kata sandi |
| `api/admin/dashboard.php` | Ringkasan akun, khusus admin |
| `api/admin/manage.php` | Pengelolaan akun, pesanan, jadwal, laporan, ekspor, dan audit; khusus admin |
| `api/bookings.php` | Penyimpanan pesanan terpusat dan pemuatan pesanan milik akun |
| `api/public-data.php` | Jadwal/rute yang telah disesuaikan admin |
| `api/logout.php` | Mengakhiri sesi login server |
| `api/session.php` | Memeriksa sesi akun yang sedang masuk |
| `api/db.php` | Koneksi database MySQL dengan auto-create tabel |
| `api/users.php` | Daftar pengguna yang dilindungi role admin |

---

## 🔒 Keamanan & Data
- Seluruh password pengguna dienkripsi dengan standar industri **bcrypt** (`cost: 12`).
- Validasi input dilakukan di sisi klien (JavaScript) dan sisi server (PHP).
- Sesi login disimpan server-side; cookie sesi menggunakan `HttpOnly` dan `SameSite=Lax`.
- Role admin disimpan di database dan diverifikasi server pada setiap permintaan admin.
- Pesanan baru tersimpan di MySQL agar admin dapat mengelola perjalanan. Pesanan lama pada browser diimpor satu kali ke akun yang sedang login; data lama dari perangkat/browser lain tidak dapat diambil otomatis.
- Status pembayaran dipisahkan dari status perjalanan; perubahan status perjalanan oleh admin tidak mengubah informasi pembayaran.
- Jadwal dan status rute yang diperbarui admin akan digunakan oleh halaman pemesanan setelah dimuat ulang.
- Riwayat audit mencatat perubahan admin tanpa menyimpan password.
- Semua teks dan tampilan demo telah dibersihkan secara menyeluruh.

## 💳 Konfigurasi Midtrans Sandbox

Endpoint pembayaran memerlukan **Server Key Sandbox** dari dashboard Midtrans.

Cara yang disarankan adalah menambahkan variabel lingkungan `MIDTRANS_SERVER_KEY` pada Windows atau konfigurasi Apache, lalu restart Apache. Jika hosting tidak menyediakan pengaturan variabel lingkungan, buat file `api/midtrans-config.local.php` langsung di hosting dengan isi berikut:

```php
<?php
return [
    'server_key' => 'ISI_DENGAN_SERVER_KEY_SANDBOX'
];
```

Ganti teks placeholder dengan Server Key Sandbox dari dashboard Midtrans. Jangan kirim key melalui chat, jangan taruh di JavaScript, dan jangan commit file konfigurasi tersebut. File lokal ini sudah dikecualikan dari Git. Setelah menyimpan, muat ulang halaman dan coba pembayaran lagi. Jika tidak ada key pada konfigurasi server maupun file tersebut, endpoint akan tetap menolak transaksi dengan pesan konfigurasi.

Pembayaran Midtrans lunas tetap dibayar sekaligus. Pada opsi DP, pemesan membayar 50% terlebih dahulu, lalu membayar sisa melalui Midtrans dari menu Pesanan Saya. E-tiket baru diterbitkan setelah server memverifikasi kedua pembayaran. Pembayaran loket tetap lunas di agen.

## ✉️ Reset Kata Sandi lewat Gmail

Fitur **Lupa sandi?** mengirim kode verifikasi ke email yang terdaftar pada akun. Kode berlaku 10 menit, hanya bisa digunakan sekali, dan dibatasi maksimal 5 percobaan.

1. Pasang dependensi dari folder project:

   ```powershell
   composer install
   ```

2. Pada akun Gmail pengirim, aktifkan verifikasi 2 langkah lalu buat **App Password**. Jangan gunakan atau membagikan password Gmail biasa.
3. Tambahkan variabel lingkungan berikut pada Windows atau panel konfigurasi hosting. `SMTP_FROM` harus sama dengan Gmail pengirim:

   ```text
   SMTP_HOST=smtp.gmail.com
   SMTP_PORT=587
   SMTP_USERNAME=akun-pengirim@gmail.com
   SMTP_APP_PASSWORD=app-password-gmail
   SMTP_FROM=akun-pengirim@gmail.com
   SMTP_FROM_NAME=SmartShuttle
   ```

4. Restart Apache agar variabel lingkungan terbaca PHP. Jangan menyimpan App Password di file project atau Git.
5. Buka `http://localhost/bus/login.html`, pilih **Lupa sandi?**, lalu masukkan Gmail yang terdaftar.

Jika email belum diterima, periksa folder spam dan konfigurasi SMTP Apache. Pengiriman email memerlukan akses jaringan dari server ke Gmail SMTP.
