# Optimust — Android RAM & System Optimization Center

**Versi:** 1.0.0 (otomatis bertambah menjadi `1.0.1`, `1.0.2`, dst. setiap revisi di GitHub Actions)  
**Developer:** `harissabtulibur`  
**Target Perangkat Utama:** Samsung Galaxy Tab A9 (RAM 4 GB, Android 9+ / API 28+, Tanpa Root)  
**Output APK:** `optimust.apk`

---

## Deskripsi Aplikasi

Optimust adalah pusat pemantauan dan pengelolaan perangkat Android yang membantu pengguna memahami penggunaan RAM, aplikasi, sistem, dan media penyimpanan melalui alat diagnostik yang ringan, transparan, dan aman.

Optimust dirancang khusus agar tetap responsif pada perangkat dengan **RAM 4 GB**, berjalan **100% offline** (tanpa izin `INTERNET`), tidak membuat angka simulasi palsu, dan tidak pernah menghapus data atau menghentikan aplikasi secara otomatis tanpa persetujuan eksplisit pengguna.

---

## Fitur Utama

1. **Dashboard & Mode Optimasi**: Ringkasan RAM, CPU (jika tersedia), GPU, penyimpanan internal/SD/USB/SSD, baterai, suhu, versi Android, aplikasi aktif, status Shizuku, grafik ringan, serta mode `Balanced`, `Performance`, dan `Memory Saver`. Pemantauan hanya berjalan saat dashboard dibuka.
2. **RAM Monitor & Memory Map**: Detail `ActivityManager`, `/proc/meminfo` (jika terbaca), `zRAM`/`Swap`, tekanan memori, riwayat di Room Database, dan peta memori yang membedakan data OS dan estimasi secara jujur.
3. **App Analyzer & Active App Limit**: Pencarian, filter, pengurutan, status foreground/background via `UsageStatsManager`, dan batas aplikasi aktif (`2`, `3`, `4`, `Unlimited`) berbasis peringatan tanpa auto-kill.
4. **Force Close Manager & Smart Protection**: Penghentian manual melalui Shizuku dengan konfirmasi wajib serta perlindungan otomatis untuk Launcher, System UI, Keyboard, Accessibility Services, Foreground, dan daftar manual pengguna.
5. **Google Chrome Manager**: Pemantauan memori Chrome (saat tersedia), ambang batas peringatan, buka info aplikasi, dan force-stop manual tanpa menyentuh cache, cookies, riwayat, sandi, atau data situs.
6. **System Information Center**: Informasi perangkat, CPU, GPU (OpenGL ES & Vulkan), RAM, Android/One UI, baterai & thermal, layar, serta ekspor laporan **TXT** dan **PDF**.
7. **Storage Center & Diagnostics**: Pemantauan Internal Storage, SD Card, USB Drive, External SSD, serta deteksi volume penuh, read-only, terputus, atau kapasitas tidak konsisten.
8. **SD Card Checker (Dua Opsi Terpisah)**:
   - **Opsi A — Quick Metadata Check**: Baca-saja tanpa menulis atau menghapus data, dengan disclaimer bahwa metadata dapat dipalsukan (mis. kartu 128 GB palsu).
   - **Opsi B — Real Capacity Read-Write Test**: Uji tulis-baca blok pseudorandom SHA-256 via SAF di folder khusus `Optimust_Capacity_Test` dengan pop-up peringatan wajib, checkbox persetujuan, Pause/Cancel, dan pembersihan file tes milik Optimust atas persetujuan pengguna.
9. **Storage Benchmark & Storage Cleaner**: Benchmark kecepatan transfer (terpisah dari SD Checker) dan pembersih aman berbasis pilihan pengguna.
10. **History, Notification Center, Settings & About**: Tersimpan lokal di Room Database dengan pengaturan retensi data otomatis.

---

## Cara Build Lokal

1. Pastikan JDK 17 dan Android SDK (API 35) terpasang.
2. Buka folder proyek di Android Studio atau jalankan melalui terminal:
   ```bash
   gradle testReleaseUnitTest
   gradle assembleRelease
   ```
3. Hasil APK otomatis bernama **`app/build/outputs/apk/release/optimust.apk`**.

---

## Cara Build Otomatis di GitHub & Update APK Tanpa Uninstall

Workflow `.github/workflows/build-apk.yml` sudah dikonfigurasi untuk:
1. Menaikkan versi patch otomatis setiap revisi (`1.0.0` → `1.0.1` → `1.0.2`) dan menaikkan `VERSION_CODE` di `version.properties`.
2. Mengompilasi dan menghasilkan APK bernama **`optimust.apk`** di tab **Artifacts** dan **GitHub Releases**.
3. Memungkinkan **update langsung (timpa APK lama tanpa uninstall)** agar riwayat Room Database dan pengaturan pengguna tetap tersimpan.

### Penting: Konfigurasi Keystore Persisten di GitHub Secrets

Agar Android mengizinkan update `optimust.apk` (`1.0.0` → `1.0.1`) **tanpa error signature / tanpa install ulang dari awal**, tanda tangani semua build dengan keystore yang sama:

1. Buat keystore satu kali di komputer Anda:
   ```bash
   keytool -genkeypair -v -keystore optimust-release.jks -alias optimust -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Ubah file keystore menjadi Base64:
   ```bash
   base64 -w 0 optimust-release.jks
   ```
3. Tambahkan 4 **Repository Secrets** di GitHub (`Settings -> Secrets and variables -> Actions`):
   - `OPTIMUST_KEYSTORE_BASE64`: hasil base64 di atas
   - `OPTIMUST_KEYSTORE_PASSWORD`: password keystore Anda
   - `OPTIMUST_KEY_ALIAS`: `optimust`
   - `OPTIMUST_KEY_PASSWORD`: password key Anda

Setelah itu, setiap kali Anda push revisi ke branch `main`, GitHub Actions akan otomatis menghasilkan `optimust.apk` versi terbaru (`1.0.1`, `1.0.2`, ...) yang bisa langsung diinstal menimpa versi sebelumnya!

---

## Cara Instalasi

1. Unduh `optimust.apk` dari halaman **Releases** atau **Actions Artifacts** GitHub Anda.
2. Buka file `optimust.apk` di Samsung Galaxy Tab A9 / ponsel Android (izinkan instalasi dari sumber ini jika diminta).
3. Saat versi baru (`1.0.1`) dirilis, cukup buka `optimust.apk` terbaru dan pilih **Update / Perbarui** tanpa perlu menghapus aplikasi lama.

---

## Cara Aktivasi Shizuku (Tanpa Root)

1. Pasang aplikasi **Shizuku** resmi di perangkat Anda.
2. Buka **Pengaturan -> Tentang Tablet -> Informasi Perangkat Lunak**, ketuk **Nomor Versi** 7 kali untuk mengaktifkan **Opsi Pengembang**.
3. Masuk ke **Opsi Pengembang**, aktifkan **USB Debugging** dan **Wireless Debugging**.
4. Buka Shizuku -> **Start via Wireless Debugging** -> ketuk **Pairing** dan masukkan kode 6 digit yang muncul.
5. Kembali ke Shizuku dan ketuk **Start**.
6. Buka **Optimust** -> setujui permintaan izin Shizuku.

---

## Batasan Android (Android 9–15, Tanpa Root)

- Shizuku bukan root: izin mengikuti level shell (`UID 2000`) dan kebijakan SELinux perangkat.
- Pada beberapa versi Android / One UI, `/proc/stat`, `/proc/meminfo`, atau `zRAM` dapat dibatasi; jika demikian Optimust menampilkan **`Tidak tersedia`** dan tidak pernah memalsukan angka.
- Pengukuran memori proses aplikasi lain (`PSS`) hanya tersedia ketika Shizuku aktif.
- Optimust tidak membaca kesehatan fisik / atribut SMART mentah dari kartu SD.

---

## Cara Menjalankan SD Card Checker & Peringatan Keamanan

1. **Selalu jalankan Opsi A (Quick Metadata Check) terlebih dahulu**: langkah ini 100% baca-saja dan aman, namun **tidak membuktikan keaslian kartu SD** karena controller kartu palsu dapat memalsukan kapasitas yang dilaporkan.
2. **Untuk menguji kapasitas nyata, gunakan Opsi B (Real Capacity Read-Write Test)**:
   - Cadangkan seluruh file penting terlebih dahulu.
   - Berikan izin folder root kartu SD melalui SAF.
   - Baca dan centang pop-up **PERINGATAN: TES BACA-TULIS KARTU SD** sebelum menekan **Saya Mengerti, Lanjutkan**.
   - Jangan mencabut kartu SD atau mematikan tablet selama tes berlangsung.
   - Setelah selesai, file tes yang dibuat di folder `Optimust_Capacity_Test` hanya akan dihapus setelah persetujuan Anda.
