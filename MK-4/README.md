# SmartShuttle Bus (MK-4)

Modul aplikasi Android **SmartShuttle Bus** dalam repo gabungan `backoffice-SmartShuttle`.

- IDE: **Android Studio**
- Bahasa: **Kotlin**
- Sistem build: **Gradle** (`gradlew` sudah disertakan)
- `applicationId`: `com.smartshuttle.bus`
- `rootProject.name`: `SmartShuttleBus`
- Nama aplikasi: `SmartShuttle Bus`

## Menjalankan

1. Buka **Android Studio**.
2. Pilih **File → Open...**, lalu arahkan ke folder `MK-4` ini (bukan folder induknya).
3. Tunggu **Gradle Sync** selesai. Android Studio akan membuat `local.properties` otomatis.
4. Pilih perangkat/emulator, lalu klik **Run** (atau tekan `Shift + F10`).

Lewat command line:

```powershell
cd MK-4
.\gradlew assembleDebug
```

APK debug akan dibuat di `app\build\outputs\apk\debug\`. Folder `build/` dan file `local.properties` sengaja **tidak di-commit**.

## Catatan

`local.properties` berisi path Android SDK per komputer, jadi setiap anggota cukup membiarkan Android Studio membuatnya sendiri.
