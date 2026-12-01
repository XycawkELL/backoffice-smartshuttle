# Dokumen Use Case — SmartShuttle

| Item | Keterangan |
|---|---|
| Judul aplikasi | **SmartShuttle** |
| Tema kelas | **Smart Transportation** (XI PPLG 5) |
| Kelompok | 5 |
| Bentuk aplikasi | Command Line Interface (CLI), C# .NET 8 |
| Database | SQLite — `database/smarttransport.db` |
| Diagram gambar | [`assets/use_case.png`](../assets/use_case.png) |

---

## 1. Daftar Aktor

| Aktor | Deskripsi |
|---|---|
| **Admin / Operator** | Mengelola data master armada (bus, rute, halte, jadwal) dan melihat rekap omzet penjualan tiket. |
| **Penumpang** | Melihat dan mencari jadwal, memesan, mengubah, membatalkan tiket, serta melihat riwayat pemesanan. |
| **Sistem** | Aktor internal yang menjalankan `<<include>>` pengecekan kursi dan pencetakan tiket PDF. |

> Aktor **Driver** tidak disertakan sesuai kesepakatan tema kelas.

---

## 2. Daftar Use Case

| Kode | Nama Use Case | Aktor | Kategori |
|---|---|---|---|
| UC-01 | Kelola Bus / Armada | Admin | CRUD |
| UC-02 | Kelola Rute | Admin | CRUD |
| UC-03 | Kelola Halte | Admin | CRUD |
| UC-04 | Kelola Jadwal | Admin | CRUD |
| UC-05 | Lihat Rekap Omzet | Admin | Read |
| UC-06 | Lihat Rute & Jadwal | Penumpang | Read |
| UC-07 | Cari Jadwal | Penumpang | Read |
| UC-08 | Pesan Tiket | Penumpang | Create |
| UC-09 | Lihat Riwayat Tiket | Penumpang | Read |
| UC-10 | Ubah Tiket | Penumpang | Update |
| UC-11 | Batalkan Tiket | Penumpang | Delete |
| UC-12 | Cek Kursi Tersedia | Sistem | `<<include>>` UC-08, UC-10 |
| UC-13 | Cetak Tiket PDF | Sistem | `<<include>>` UC-08 |

---

## 3. Use Case Diagram (Mermaid)

```mermaid
usecaseDiagram
    actor Admin
    actor Penumpang

    rectangle "SmartShuttle" {
        usecase UC1 "UC-01 Kelola Bus (CRUD)"
        usecase UC2 "UC-02 Kelola Rute (CRUD)"
        usecase UC3 "UC-03 Kelola Halte (CRUD)"
        usecase UC4 "UC-04 Kelola Jadwal (CRUD)"
        usecase UC5 "UC-05 Lihat Rekap Omzet"
        usecase UC6 "UC-06 Lihat Rute & Jadwal"
        usecase UC7 "UC-07 Cari Jadwal"
        usecase UC8 "UC-08 Pesan Tiket"
        usecase UC9 "UC-09 Lihat Riwayat Tiket"
        usecase UC10 "UC-10 Ubah Tiket"
        usecase UC11 "UC-11 Batalkan Tiket"
        usecase UC12 "UC-12 Cek Kursi Tersedia"
        usecase UC13 "UC-13 Cetak Tiket PDF"
    }

    Admin --> UC1
    Admin --> UC2
    Admin --> UC3
    Admin --> UC4
    Admin --> UC5

    Penumpang --> UC6
    Penumpang --> UC7
    Penumpang --> UC8
    Penumpang --> UC9
    Penumpang --> UC10
    Penumpang --> UC11

    UC8 ..> UC12 : <<include>>
    UC10 ..> UC12 : <<include>>
    UC8 ..> UC13 : <<include>>
    UC11 ..> UC9 : <<extend>>
```

Versi gambar (PNG) ada di [`assets/use_case.png`](../assets/use_case.png).

---

## 4. Spesifikasi Lengkap Use Case

### UC-01 — Kelola Bus / Armada

| Field | Isi |
|---|---|
| **Kode** | UC-01 |
| **Nama** | Kelola Bus / Armada |
| **Aktor** | Admin |
| **Precondition** | Admin sudah berada di menu **Mode Admin** dan memilih **1. Kelola Bus / Armada**. |
| **Flow utama** | 1. Admin memilih **1. Lihat Daftar Bus** → sistem menampilkan seluruh baris tabel `Buses`. 2. Admin memilih **2. Tambah Bus**, mengisi nama, nomor plat, kapasitas kursi → sistem menjalankan `INSERT` parameterized ke `Buses`. 3. Admin memilih **3. Ubah Bus**, memasukkan ID dan field baru → sistem menjalankan `UPDATE` ke `Buses`. 4. Admin memilih **4. Hapus Bus**, memasukkan ID → sistem menjalankan `DELETE` dari `Buses`. |
| **Flow alternatif** | A1. ID tidak ditemukan → sistem menampilkan "Bus tidak ditemukan". A2. Bus masih dipakai `Jadwals` → penghapusan ditolak. A3. Input kapasitas bukan angka → `Konsol.BacaInt()` meminta input ulang. |
| **Postcondition** | Data bus tersimpan/terubah/terhapus di tabel `Buses`; perubahan langsung terbaca pada menu Jadwal. |

### UC-02 — Kelola Rute

| Field | Isi |
|---|---|
| **Kode** | UC-02 |
| **Nama** | Kelola Rute |
| **Aktor** | Admin |
| **Precondition** | Admin berada di **Mode Admin** → memilih **2. Kelola Rute**. |
| **Flow utama** | 1. Lihat daftar `Rutes`. 2. Tambah Rute: isi asal, tujuan, jarak (km), tarif dasar → `INSERT`. 3. Ubah Rute: pilih ID, isi field baru → `UPDATE`. 4. Hapus Rute: pilih ID → `DELETE`. |
| **Flow alternatif** | A1. Rute tidak ditemukan → pesan error. A2. Rute masih dipakai `Haltes` atau `Jadwals` → hapus ditolak. A3. Tarif diisi dengan koma (`50000,5`) → dinormalisasi ke titik sebelum disimpan sebagai TEXT invariant. |
| **Postcondition** | Tabel `Rutes` mencerminkan operasi CRUD Admin; tarif tersimpan konsisten dalam format desimal invariant. |

### UC-03 — Kelola Halte

| Field | Isi |
|---|---|
| **Kode** | UC-03 |
| **Nama** | Kelola Halte |
| **Aktor** | Admin |
| **Precondition** | Admin berada di **Mode Admin** → memilih **3. Kelola Halte**; minimal ada satu rute. |
| **Flow utama** | 1. Lihat daftar `Haltes` beserta nama rute (JOIN). 2. Tambah Halte: pilih ID rute yang valid, isi nama dan lokasi → `INSERT`. 3. Ubah Halte: pilih ID, ubah nama/lokasi/ID rute → `UPDATE`. 4. Hapus Halte: pilih ID → `DELETE`. |
| **Flow alternatif** | A1. ID rute tidak valid → sistem menolak penambahan/perubahan rute. A2. Halte tidak ditemukan → pesan error. |
| **Postcondition** | Tabel `Haltes` berisi data halte dengan FK `RuteId` yang valid. |

### UC-04 — Kelola Jadwal

| Field | Isi |
|---|---|
| **Kode** | UC-04 |
| **Nama** | Kelola Jadwal |
| **Aktor** | Admin |
| **Precondition** | Data `Buses` dan `Rutes` tersedia; Admin memilih **4. Kelola Jadwal**. |
| **Flow utama** | 1. Lihat jadwal (JOIN bus + rute). 2. Tambah Jadwal: pilih bus & rute, isi jam berangkat/tiba, harga tiket, kursi tersedia → `INSERT`. 3. Ubah Jadwal: pilih ID, ubah field → `UPDATE`. 4. Hapus Jadwal: pilih ID → `DELETE`. |
| **Flow alternatif** | A1. Bus/rute tidak ditemukan → input ditolak. A2. Jadwal sudah memiliki tiket → hapus ditolak untuk menjaga integritas FK. A3. Kursi kosong → sistem memakai kapasitas bus sebagai default. |
| **Postcondition** | Tabel `Jadwals` konsisten dengan bus dan rute; stok kursi siap dipakai UC-08. |

### UC-05 — Lihat Rekap Omzet

| Field | Isi |
|---|---|
| **Kode** | UC-05 |
| **Nama** | Lihat Rekap Omzet |
| **Aktor** | Admin |
| **Precondition** | Admin memilih **5. Lihat Rekap Omzet**. |
| **Flow utama** | 1. Sistem mengambil seluruh `Tikets` beserta `Jadwals`, `Rutes`, dan `Buses`. 2. Sistem mencetak setiap transaksi (tanggal, kode, rute, penumpang, kursi, total). 3. Sistem menjumlahkan `TotalBayar` dan `JumlahKursi`. |
| **Flow alternatif** | A1. Belum ada tiket → sistem menampilkan "Belum ada tiket terjual." |
| **Postcondition** | Total omzet dan total kursi terjual tampil di layar; tidak ada perubahan data. |

### UC-06 — Lihat Rute & Jadwal

| Field | Isi |
|---|---|
| **Kode** | UC-06 |
| **Nama** | Lihat Rute & Jadwal |
| **Aktor** | Penumpang |
| **Precondition** | Penumpang memilih **2. Mode Penumpang** → **1. Lihat Rute & Jadwal**. |
| **Flow utama** | 1. Sistem membaca seluruh `Jadwals` melalui `JadwalRepository.GetAll()`. 2. Sistem menampilkan tabel: ID, bus, rute, jam berangkat, jam tiba, harga, sisa kursi. |
| **Flow alternatif** | A1. Tidak ada jadwal → tabel tampil kosong. |
| **Postcondition** | Penumpang memperoleh daftar perjalanan yang tersedia; tidak ada perubahan data. |

### UC-07 — Cari Jadwal

| Field | Isi |
|---|---|
| **Kode** | UC-07 |
| **Nama** | Cari Jadwal |
| **Aktor** | Penumpang |
| **Precondition** | Penumpang memilih **2. Cari Jadwal**. |
| **Flow utama** | 1. Penumpang memasukkan kata kunci asal atau tujuan. 2. Sistem mencari kecocokan case-insensitive pada `Rute.Asal` / `Rute.Tujuan`. 3. Sistem menampilkan jadwal yang cocok. |
| **Flow alternatif** | A1. Kata kunci kosong → semua jadwal tampil. A2. Tidak ada hasil → pesan "Jadwal tidak ditemukan." |
| **Postcondition** | Daftar hasil pencarian tampil; tidak ada perubahan data. |

### UC-08 — Pesan Tiket

| Field | Isi |
|---|---|
| **Kode** | UC-08 |
| **Nama** | Pesan Tiket |
| **Aktor** | Penumpang |
| **Precondition** | Terdapat jadwal dengan `KursiTersedia > 0`. |
| **Flow utama** | 1. Sistem menampilkan daftar jadwal. 2. Penumpang memasukkan ID jadwal. 3. Sistem menjalankan **UC-12 Cek Kursi Tersedia**. 4. Penumpang memasukkan jumlah kursi dan nama. 5. Sistem menghitung `TotalBayar = HargaTiket ├ù JumlahKursi`. 6. Penumpang membayar; sistem menghitung kembalian. 7. Sistem menyimpan tiket dan mengurangi kursi dalam **satu transaksi** (`CreateBooking`). 8. Sistem menjalankan **UC-13 Cetak Tiket PDF**. |
| **Flow alternatif** | A1. Jadwal tidak ditemukan → pesan error. A2. Jumlah kursi ≤ 0 atau melebihi stok → pesan error. A3. Uang bayar kurang → pemesanan dibatalkan. A4. Pencetakan PDF gagal → tiket tetap tersimpan, pesan error ditampilkan. |
| **Postcondition** | Baris baru di `Tikets`, `KursiTersedia` berkurang, dan file `Tiket_yyyyMMdd_HHmmss.pdf` dibuat. |

### UC-09 — Lihat Riwayat Tiket

| Field | Isi |
|---|---|
| **Kode** | UC-09 |
| **Nama** | Lihat Riwayat Tiket |
| **Aktor** | Penumpang |
| **Precondition** | Penumpang memilih **4. Lihat Riwayat Tiket**. |
| **Flow utama** | 1. Penumpang dapat memasukkan nama (opsional). 2. Sistem mengambil tiket dari `TiketRepository.GetAllWithDetail()` (JOIN jadwal, bus, rute). 3. Sistem menampilkan ID, tanggal, kode tiket, penumpang, rute, bus, kursi, total. |
| **Flow alternatif** | A1. Nama kosong → seluruh tiket tampil. A2. Tidak ada tiket → "Belum ada tiket." |
| **Postcondition** | Riwayat tampil; ID tiket dipakai UC-10 dan UC-11. |

### UC-10 — Ubah Tiket

| Field | Isi |
|---|---|
| **Kode** | UC-10 |
| **Nama** | Ubah Tiket |
| **Aktor** | Penumpang |
| **Precondition** | Tiket dengan ID yang dimasukkan harus ada. |
| **Flow utama** | 1. Penumpang memasukkan ID tiket. 2. Sistem menampilkan data lama. 3. Penumpang mengubah nama dan/atau jumlah kursi. 4. Sistem menjalankan **UC-12 Cek Kursi Tersedia** untuk selisih penambahan. 5. Sistem menghitung ulang `TotalBayar`. 6. Sistem menyimpan tiket dan menyesuaikan stok dalam satu transaksi (`UpdateWithSeatDelta`). |
| **Flow alternatif** | A1. Tiket tidak ditemukan → pesan error. A2. Jumlah kursi ≤ 0 → perubahan ditolak. A3. Penambahan kursi melebihi stok → perubahan ditolak. |
| **Postcondition** | Data tiket terubah, `TotalBayar` diperbarui, dan `KursiTersedia` disesuaikan (bertambah bila kursi dikurangi). |

### UC-11 — Batalkan Tiket

| Field | Isi |
|---|---|
| **Kode** | UC-11 |
| **Nama** | Batalkan Tiket |
| **Aktor** | Penumpang |
| **Precondition** | Tiket dengan ID yang dimasukkan harus ada. |
| **Flow utama** | 1. Penumpang memasukkan ID tiket. 2. Sistem menampilkan detail tiket. 3. Sistem meminta konfirmasi `(y/t)`. 4. Jika `y`, sistem menghapus tiket dan mengembalikan jumlah kursi ke jadwal dalam satu transaksi (`DeleteWithSeatReturn`). |
| **Flow alternatif** | A1. Tiket tidak ditemukan → pesan error. A2. Jawaban bukan `y` → pembatalan dibatalkan, data tidak berubah. |
| **Postcondition** | Baris tiket terhapus dari `Tikets` dan stok `KursiTersedia` kembali seperti semula. |

### UC-12 — Cek Kursi Tersedia (`<<include>>` UC-08, UC-10)

| Field | Isi |
|---|---|
| **Kode** | UC-12 |
| **Nama** | Cek Kursi Tersedia |
| **Aktor** | Sistem |
| **Precondition** | Jadwal tujuan sudah dipilih. |
| **Flow utama** | 1. Sistem membaca `KursiTersedia` dari `Jadwals`. 2. Sistem membandingkan dengan jumlah kursi yang diminta. 3. Jika mencukupi, alur pemesanan/perubahan dilanjutkan. |
| **Flow alternatif** | A1. Kursi tidak mencukupi → sistem menampilkan sisa kursi dan menghentikan UC-08 / UC-10. |
| **Postcondition** | Keputusan kelayakan kursi diperoleh; stok belum berubah pada use case ini. |

### UC-13 — Cetak Tiket PDF (`<<include>>` UC-08)

| Field | Isi |
|---|---|
| **Kode** | UC-13 |
| **Nama** | Cetak Tiket PDF |
| **Aktor** | Sistem |
| **Precondition** | Tiket berhasil disimpan di `Tikets`. |
| **Flow utama** | 1. QuestPDF membuat dokumen ukuran A7. 2. Sistem menulis kode tiket, nama penumpang, rute, bus, jam, jumlah kursi, total, uang bayar, dan kembalian. 3. Sistem menyimpan file `Tiket_yyyyMMdd_HHmmss.pdf`. |
| **Flow alternatif** | A1. File tidak dapat ditulis → sistem menampilkan pesan error, tetapi tiket tetap tersimpan. |
| **Postcondition** | File tiket PDF valid dibuat di folder kerja aplikasi. |

---

## 5. Pemetaan Use Case ke Menu CLI

| Use Case | Menu Utama | Submenu / Aksi |
|---|---|---|
| UC-01 | `1. Mode Admin` | `1. Kelola Bus / Armada` → Lihat / Tambah / Ubah / Hapus |
| UC-02 | `1. Mode Admin` | `2. Kelola Rute` → Lihat / Tambah / Ubah / Hapus |
| UC-03 | `1. Mode Admin` | `3. Kelola Halte` → Lihat / Tambah / Ubah / Hapus |
| UC-04 | `1. Mode Admin` | `4. Kelola Jadwal` → Lihat / Tambah / Ubah / Hapus |
| UC-05 | `1. Mode Admin` | `5. Lihat Rekap Omzet` |
| UC-06 | `2. Mode Penumpang` | `1. Lihat Rute & Jadwal` |
| UC-07 | `2. Mode Penumpang` | `2. Cari Jadwal` |
| UC-08 | `2. Mode Penumpang` | `3. Pesan Tiket` |
| UC-09 | `2. Mode Penumpang` | `4. Lihat Riwayat Tiket` |
| UC-10 | `2. Mode Penumpang` | `5. Ubah Tiket` |
| UC-11 | `2. Mode Penumpang` | `6. Batalkan Tiket` |
| UC-12 | Otomatis | Dipanggil UC-08 dan UC-10 |
| UC-13 | Otomatis | Dipanggil UC-08 setelah tiket tersimpan |

---

## 6. Pemetaan Use Case ke Tabel SQLite

| Use Case | Tabel yang terlibat |
|---|---|
| UC-01 | `Buses`, `Jadwals` (validasi FK) |
| UC-02 | `Rutes`, `Haltes`, `Jadwals` (validasi FK) |
| UC-03 | `Haltes`, `Rutes` |
| UC-04 | `Jadwals`, `Buses`, `Rutes`, `Tikets` (validasi FK) |
| UC-05 | `Tikets`, `Jadwals`, `Rutes`, `Buses` |
| UC-06 / UC-07 | `Jadwals`, `Buses`, `Rutes` |
| UC-08 | `Jadwals`, `Tikets` |
| UC-09 | `Tikets`, `Jadwals`, `Rutes`, `Buses` |
| UC-10 | `Tikets`, `Jadwals` |
| UC-11 | `Tikets`, `Jadwals` |
| UC-12 | `Jadwals` |
| UC-13 | `Tikets` (dibaca untuk isi PDF) |

Relasi PK–FK: `Haltes.RuteId → Rutes.Id`, `Jadwals.BusId → Buses.Id`, `Jadwals.RuteId → Rutes.Id`, `Tikets.JadwalId → Jadwals.Id`.
