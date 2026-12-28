# Estte Browser

Browser Android umum yang sederhana dan aman — untuk pencarian apa saja,
dengan pintasan umum Google, YouTube, Wikipedia, dan Berita.
Nama paket: `id.bagas.browser`, versi **2.4** (versionCode 15),
Android 9.0 (API 28) ke atas.

## Rincian update v2.4 — audit crash, pencatat crash & mode aman

Pengguna masih melaporkan force close setelah v2.3. Audit ulang jalur
crash menemukan dan memperbaiki:

- **Suffix direktori data WebView dipasang ulang**: proses profil
  tetap hidup setelah pindah profil, dan activity dibuat ulang saat
  recreate tema. `WebView.setDataDirectorySuffix` hanya boleh
  dipanggil sekali per proses; panggilan kedua melempar
  `IllegalStateException` — force close saat kembali ke profil
  2-10/samaran atau mengganti tema di profil itu. Kini dijaga
  penanda per proses + try/catch.
- **Renderer WebView mati berulang**: kini ada pemutus loop (3 kali
  dalam semenit tab dibekukan, tidak dimuat ulang terus), tidak
  membuat WebView baru setelah activity selesai, dan kejadiannya
  dicatat untuk diagnosis.
- **WebView gagal dibuat** (penyedia WebView bermasalah) tidak lagi
  force close; tab tetap ada dengan URL tersimpan.
- **Pindah profil/samaran** hanya menutup profil lama bila profil
  tujuan berhasil dibuka; callback biometrik dijaga dari activity
  yang sudah selesai; dialog holder null-safe; seluruh akses
  `tab.webView` dijaga null (menu, tombol kembali, gestur, cari di
  halaman, mode baca, setelan situs, bookmark, hapus jejak).
- **Bitmap background/logo tidak lagi di-recycle manual** (frame GPU
  terakhir bisa masih memakainya) dan alokasi background punya pagar
  OutOfMemoryError (latar polos, bukan crash).
- File chooser selalu menyelesaikan callback-nya; nama berkas
  unduhan disanitasi; navigasi tab latar memakai tab pemiliknya.
- **Pencatat crash lokal**: laporan ringkas (waktu, versi, profil,
  thread, model perangkat, stack trace terbatas) disimpan di
  penyimpanan internal, maksimal 5 laporan, tanpa URL/token/data
  pribadi. Lihat/bagikan/hapus lewat **Pengaturan -> Laporan crash
  terakhir**; kirim isinya ke chat untuk diagnosis bila masih
  force close.
- **Mode aman pemulihan**: dua crash dalam 10 menit membuat
  pembukaan berikutnya mematikan animasi/background, tab tersimpan
  tidak dimuat otomatis (tetap tersimpan, muat manual lewat Muat
  ulang), dan hanya tab aktif yang hidup, dengan pemberitahuan dan
  jalan pintas Cek update/Lihat laporan.
- Fitur, tampilan v2.3, keamanan, dan izin tidak berubah.

## Rincian update v2.3 — hemat daya agresif & saran aman

Dari tangkapan layar pengguna: panel saran riwayat langsung menutupi
separuh layar begitu bilah alamat diketuk (termasuk URL berparameter
sensitif yang terlihat penuh) dan HP terasa tambah panas.

- **Tab latar dibekukan**: maksimal 2 WebView hidup bersamaan (tab
  aktif + satu terakhir dipakai); tab lain dihancurkan WebView-nya dan
  hanya menyimpan URL/judul, dibuat ulang saat dibuka. Tab pulihan
  tidak lagi semuanya dibuatkan WebView saat aplikasi dibuka.
- **Timer hanya tab aktif**: `onResume` dulu menghidupkan timer JS
  SEMUA tab; kini hanya tab aktif. Saat aplikasi ke latar, tab
  non-aktif dibekukan dan tab aktif dijeda total.
- **Profil lama ditutup saat pindah profil**: proses/WebView profil
  sebelumnya tidak lagi hidup di latar; tabnya tersimpan dan pulih
  saat profil itu dibuka lagi.
- **Mode hemat daya bawaan**: saat penghemat baterai sistem aktif
  atau baterai ≤20%, animasi loading/splash/snackbar mati (statis)
  dan hanya tab aktif yang hidup.
- **Panel saran diperbaiki**: hanya tampil setelah mengetik minimal
  2 karakter (tidak lagi saat bilah alamat baru fokus), maksimal
  4 baris, berupa overlay yang tidak mendorong halaman awal
  (tidak ada relayout/render ulang background tiap ketikan), dan
  hasil parse riwayat/bookmark di-cache.
- **URL sensitif disembunyikan**: saran, riwayat, daftar bacaan,
  unduhan, kartu tab, dan bilah alamat hanya menampilkan domain +
  jalur pendek tanpa query string. URL berparameter token/kode/
  password tidak dicatat ke riwayat, tidak disarankan, dan riwayat
  lama seperti itu dibersihkan otomatis.
- Media halaman tidak lagi autoplay tanpa ketukan pengguna;
  cache background diperkecil (maks 1080px, 3 ukuran); animasi
  loading dibatasi ~25fps.
- Fitur, tampilan v2.2, keamanan, dan izin tidak berubah.

## Rincian update v2.2 — perbaikan bilah loading ganda & audit detail

Dari tangkapan layar pengguna: dua bilah SkewLoader raksasa bertumpuk
dengan teks "Loading.." besar dan halaman kosong putih.

- **Satu indikator loading saja**: indikator pull-to-refresh berteks
  besar dihapus; progres halaman, pull-to-refresh, dan unduhan kini
  memakai satu bilah SkewLoader ramping (5dp, lebar penuh, tanpa teks)
  menempel di bawah toolbar. Teks "Loading..." hanya di layar pembuka
  dan dialog unduhan update.
- **Pull-to-refresh lebih ketat**: hanya tarikan sungguhan dari dekat
  atas saat halaman tidak sedang dimuat, tidak lagi terpicu saat
  scroll/mengetik dan menumpuk indikator kedua.
- **Halaman kosong diperbaiki**: tab dari halaman awal sebelumnya
  dimuat dalam keadaan WebView terjeda (onPause) sehingga tampil
  kosong dengan progres macet. Tab aktif kini selalu di-resume
  (resumeTimers + onResume) sebelum memuat, memuat ulang, dan saat
  berpindah tab. Loader hilang saat onPageFinished, progres 100,
  atau error halaman utama, dan tidak terbawa antar-tab.
- **Audit detail seluruh kode**: cache nama/warna profil (tidak lagi
  baca disk tiap panggilan menu/dialog), executor biometrik memakai
  thread utama (tidak ada thread bocor tiap prompt), dialog PIN/
  update/progres aman dari BadToken, daftar riwayat/bookmark dibatasi
  100 baris tampil, daftar bacaan maks 200, nama berkas unduhan
  divalidasi kanonis, manifest update maks 256KB, unduhan update
  maks 64MB dengan progres di-throttle, installer tidak dibuka
  setelah activity selesai, ekspor/impor bookmark aman dari stream
  kosong, cache background elegan menyimpan 4 ukuran (tidak saling
  mengusir), dan alokasi onDraw ikon/background dikurangi.
- Fitur, tampilan v2.1, keamanan, dan izin tidak berubah.

## Rincian update v2.1 — perbaikan panas & force close

Audit performa/stabilitas setelah laporan HP tambah panas dan
aplikasi sering force close:

- **WebView latar dihentikan**: tab non-aktif, tab halaman awal, dan
  seluruh tab saat aplikasi ke latar belakang/profil lain dibuka kini
  di-pause (JS, media, timer) dan dilanjutkan hanya tab aktif saat
  aplikasi kembali ke depan. Sebelumnya semua tab dan proses profil
  terus menjalankan JavaScript di latar.
- **Background elegan di-cache**: gelombang + titik halftone dirender
  sekali ke bitmap per ukuran/tema, tidak lagi digambar ulang penuh
  setiap frame scroll/animasi.
- **Animasi loading dibatasi ~30fps** dan berhenti total saat selesai,
  tersembunyi, atau jendela tidak terlihat; splash tidak lagi
  measure/layout loader setiap frame.
- **Force close renderer dipulihkan**: `onRenderProcessGone` kini
  ditangani — tab yang renderer-nya crash dibuat ulang dan URL-nya
  dimuat lagi, bukan membunuh aplikasi.
- **Dialog aman**: dialog/bottom sheet dilacak dan ditutup saat
  activity hancur; dialog tidak lagi ditampilkan setelah activity
  selesai (penyebab BadTokenException); callback update di latar
  memeriksa keadaan activity dan cek update tidak dobel.
- **Kerja berulang dikurangi**: progres loading di-throttle,
  penyimpanan tab digabung (debounce), riwayat tidak dicatat dobel,
  cookies tidak di-flush setiap halaman selesai, saran pencarian
  di-debounce, dan pemblokir pelacak memakai HashSet + cache
  pengaturan (tidak membaca preferensi untuk setiap request).
- WebView ditutup dengan benar (stopLoading, lepas dari parent,
  lepas client, destroy) dan handler/callback dibersihkan saat
  activity hancur.
- Fitur, tampilan v2.0, keamanan, dan izin tidak berubah.

## Rincian update v2.0 — latar elegan putih bergelombang

- **Background baru mengikuti referensi pengguna**: putih bersih
  dengan gelombang lengkung abu-abu sangat lembut berlapis di sudut
  kiri atas dan kanan bawah, garis lengkung tipis yang bersilangan,
  dan pola titik-titik halftone memudar di sudut kanan atas dan kiri
  bawah. Digambar programatis dengan Canvas (`ElegantBackground`),
  bukan berkas gambar — gambar referensi tidak dibundel.
- Latar baru dipakai di halaman awal/tab baru, layar pembuka,
  pengalih tab, mode baca, dan panel menu bawah; dialog memakai
  gradasi putih-abu muda yang selaras. Motif batik kawung tidak lagi
  menjadi latar utama.
- **Palet diselaraskan**: terang putih/abu netral dengan kartu putih
  dan bayangan lembut, teks tetap kontras; mode gelap varian arang
  dengan gelombang dan titik samar yang sama gayanya. Pilihan tema
  kini Terang / Gelap / Ikuti sistem.
- Identitas Estte tetap: logo, loading SkewLoader di semua
  indikator, update mandiri format b64+sha256, multi-akun, fitur,
  keamanan, dan izin tidak berubah.

## Rincian update v1.9 — update mandiri tanpa unggah manual

- **Aplikasi kini bisa update sendiri sepenuhnya**: pengunduh update
  mendukung `apkUrl` yang menunjuk berkas `.b64` (APK dalam base64)
  di repository GitHub, men-decode-nya di penyimpanan internal
  aplikasi, lalu membuka installer Android seperti sebelumnya.
  Deteksi dari akhiran `.b64` pada URL atau field manifest
  `"encoding": "base64"`. `apkUrl` APK langsung tetap didukung.
- **Manifest format baru**: `update.json` kini membawa `"sha256"`
  (SHA-256 APK hasil decode) dan `"encoding": "base64"`, dengan
  `apkUrl` menunjuk
  `https://raw.githubusercontent.com/jiyora-official/estte-browser/main/EstteBrowser.apk.b64`.
  Aplikasi memverifikasi SHA-256 setelah decode; bila tidak cocok,
  install dibatalkan dan pesan gagal ditampilkan. Progres unduh
  tetap memakai bilah SkewLoader.
- Alur rilis berikutnya: cukup unggah `EstteBrowser.apk.b64` dan
  `update.json` baru ke repository (bisa lewat connector), popup
  update di aplikasi bekerja sendiri — pengguna tidak perlu lagi
  mengunggah APK manual. Android tetap meminta konfirmasi install.
- Fitur, tampilan elegan v1.8, keamanan, dan izin tidak berubah.

## Rincian update v1.8 — desain ulang elegan menyeluruh

- **Menu titik tiga menjadi bottom sheet modern**: sudut atas membulat
  besar, pegangan geser, kepala berisi logo dan label profil, bisa
  digeser ke bawah atau diketuk di luar untuk menutup, daftar digulir,
  item berbahaya (hapus data) berwarna merah lembut.
- **Semua ikon emoji diganti ikon vektor garis** yang digambar
  programatis dengan gaya konsisten (garis setara 2dp, ujung membulat,
  satu warna mengikuti tema, aksen warna profil): menu, toolbar, pil
  alamat (gembok), halaman awal, pengalih tab, saran pencarian, cari
  di halaman, daftar unduhan/bacaan/riwayat/bookmark, dan dialog.
- **Semua dialog diseragamkan**: kartu membulat besar, gradasi batik
  halus, bayangan lembut, tombol pil (utama terisi warna profil),
  daftar lega dengan pemisah tipis dan efek sentuh ripple — termasuk
  konfirmasi, PIN, popup update, peringatan phishing, hapus jejak
  situs, setelan situs, dan pengaturan.
- **Halaman awal disegarkan**: logo dalam kartu membulat bergradasi,
  kotak pencarian pil dengan ikon vektor, pintasan lingkaran gradasi
  lembut (huruf/ikon vektor), tipografi berjenjang dan jarak lega.
- **Layar pembuka lebih elegan**: logo lebih ramping di atas kartu
  lingkaran lembut, nama aplikasi tipografi modern, loading SkewLoader
  tetap sama di semua indikator.
- **Mode baca** memakai kartu membulat dan huruf serif nyaman;
  **keadaan kosong** (unduhan, daftar bacaan, riwayat, bookmark)
  menampilkan ikon vektor besar dengan penjelasan; **toast** diganti
  snackbar pil di dalam aplikasi dengan animasi fade/slide halus yang
  menghormati skala animasi sistem.
- Mode terang dan gelap sama-sama disesuaikan. Fitur, keamanan, dan
  izin tidak berubah; ukuran APK tetap sekitar 214 KB.

## Rincian update v1.7 — update otomatis dari GitHub

- URL manifest update bawaan kini terisi
  `https://raw.githubusercontent.com/jiyora-official/estte-browser/main/update.json`,
  jadi popup update otomatis aktif tanpa perlu mengisi apa pun.
  URL-nya tetap bisa diganti atau dikosongkan (menonaktifkan cek
  otomatis) lewat menu ⋮ → URL manifest update.
- Repository publik: https://github.com/jiyora-official/estte-browser
  — APK rilis tersedia di halaman Releases repository tersebut.

## Rincian update v1.6 — perbaikan bilah alamat + fitur ala Chrome

- **Perbaikan bug bilah alamat atas**: penyebabnya `inputType` bilah
  alamat hanya `TYPE_TEXT_VARIATION_URI` tanpa `TYPE_CLASS_TEXT`,
  sehingga kelas input menjadi `TYPE_NULL` dan kolom tidak bisa
  diketik/difokuskan keyboard. Sekarang ketuk pil alamat (di mana
  saja) langsung fokus, teks terpilih semua, keyboard muncul, ketik
  alamat atau kata kunci, tekan Enter/tombol cari untuk memuat
  (alamat dilengkapi `https://`, kata kunci ke mesin pencari
  terpilih), keyboard tertutup. Tombol kembali saat mengedit
  membatalkan dan mengembalikan alamat saat ini. Kotak pencarian
  besar di halaman awal bekerja dengan cara yang sama.
- **Saran lokal saat mengetik** dari riwayat dan bookmark profil
  aktif (maksimal 6, ketuk untuk membuka). Ketikan tidak dikirim ke
  server saran mana pun; mode samaran tidak menampilkan saran.
- **Cari di halaman** dengan sorotan hasil, jumlah hasil, dan tombol
  hasil sebelum/berikutnya.
- **Bagikan halaman, salin tautan, Tambahkan ke Layar utama**
  (pintasan situs lewat ShortcutManager; membuka tautan https dari
  aplikasi lain juga kini bisa masuk ke Estte).
- **Halaman Unduhan**: daftar berkas yang diunduh lewat aplikasi per
  profil, ketuk untuk membuka, ✕ menghapus dari daftar (berkasnya
  sendiri tidak dihapus).
- **Buka lagi tab yang baru ditutup** (sampai 10), **grup tab**
  sederhana (tekan lama kartu tab: Kerja/Pribadi/Belanja/Hiburan),
  dan **pencarian di riwayat/bookmark**.
- **Pengaturan ala Chrome**: mesin pencari, tampilan/tema, ukuran
  teks halaman 85–150%, halaman awal tab baru, privasi (hapus data
  penjelajahan dengan rentang 1 jam/24 jam/7 hari/semua waktu;
  semua waktu juga menghapus cookies & cache), pengingat cookies,
  URL manifest update, tentang aplikasi.
- **Setelan situs per domain**: mode desktop, JavaScript per situs,
  cookies per situs (diblokir = cookies domain itu dihapus dan
  dibersihkan tiap halaman selesai dimuat), hapus data situs ini.
- **Daftar bacaan**: simpan halaman untuk dibaca nanti secara lokal
  per profil, tanda sudah dibaca, hapus per item.
- **Pencarian suara** lewat pengenal suara sistem (tanpa izin
  mikrofon untuk Estte) dan **pindai QR** lewat aplikasi pemindai
  yang terpasang (Estte tidak meminta izin kamera; bila tidak ada
  pemindai, tampil penjelasan).
- Batasan jujur: ekstensi Chrome, sinkronisasi akun Google, dan tab
  sinkron antarperangkat tidak tersedia di WebView Android dan tidak
  dipaksakan. Identitas Estte dipertahankan: logo, batik gradasi,
  SkewLoader di semua loading, 10 profil multi-akun, halaman awal
  umum tanpa pintasan pr.social, hapus jejak situs tertentu, dan
  seluruh pengerasan keamanan.

## Rincian update v1.5 — halaman awal seperti browser umum

- **Pintasan pr.social dihapus dari halaman awal/tab baru.** Halaman
  awal kini seperti browser umum saja, dengan pintasan **Google**,
  **YouTube**, **Wikipedia**, dan **Berita** (Kompas) — tetap tanpa
  Instagram.
- Tidak ada lagi penyebutan pr.social sebagai pintasan bawaan di UI,
  termasuk teks petunjuk di halaman awal yang kini berbunyi umum.
  Situs apa pun, termasuk pr.social, tetap bisa dibuka lewat bilah
  alamat dan disimpan sebagai bookmark sendiri; sesi login dan
  bookmark yang sudah ada tidak berubah.
- **Hapus jejak situs tertentu** (menu ⋮): pilih domain dari daftar
  riwayat profil aktif atau ketik manual, lalu centang jejak yang
  dihapus — riwayat kunjungan, tab terbuka/tersimpan, cookies domain
  itu termasuk subdomainnya (dikedaluwarsakan satu per satu), data
  situs/WebStorage origin itu, dan bookmark domain itu (bookmark
  tidak dicentang secara bawaan). Hanya profil aktif yang disentuh;
  profil lain dan situs lain tidak berubah. Setelah selesai tampil
  ringkasan jumlah item yang dihapus, dan tab aktif yang domainnya
  dihapus akan ditutup. Batas jujurnya: berkas yang sudah diunduh,
  tangkapan layar, dan jejak di luar aplikasi (mis. di jaringan atau
  di situsnya sendiri) tidak ikut terhapus; riwayat tombol kembali
  tab dibersihkan sekalian karena Android tidak bisa menghapusnya
  per situs.
- Semua fitur dan keamanan v1.4 dipertahankan, termasuk animasi
  loading SkewLoader di layar pembuka dan semua indikator loading,
  10 profil multi-akun terisolasi, dan tema batik gradasi.

## Rincian update v1.4 — loading SkewLoader di semua tempat

- **Layar loading pembuka gaya SkewLoader**: saat aplikasi/profil
  dibuka (cold start) tampil logo Estte berdenyut halus, teks
  "Loading..." gaya tulisan tangan spidol tebal dengan titik berjalan,
  dan bilah miring bergaris hitam berisian pink (#F43F80) yang
  kemiringannya bergoyang halus, di atas background batik kawung
  gradasi krem–cokelat muda–indigo lembut (tema gelap memakai gradasi
  batik gelap dengan teks terang). Nama "Estte Browser" kecil di
  bawah bilah. Digambar native dengan Canvas, bukan berkas video/GIF.
  Tampil sekitar 1,1 detik lalu memudar masuk ke halaman awal/tab yang
  dipulihkan; ketuk layar untuk melewatinya. Tidak tampil berulang
  saat pindah profil dalam sesi yang sama atau kembali dari latar
  belakang sebentar. Bila animasi sistem dimatikan, tampil statis
  singkat lalu lanjut.
- **Semua indikator loading disamakan gaya SkewLoader**:
  - Memuat halaman web: bilah SkewLoader kecil di bawah toolbar,
    isian pink mengikuti progres muat halaman sebenarnya, hilang
    saat halaman selesai dimuat (menggantikan bilah progres tipis
    ala Chrome).
  - Pull-to-refresh memakai bilah SkewLoader kecil yang sama dengan
    teks "Loading...", bukan spinner bawaan.
  - Unduhan update menampilkan dialog dengan bilah SkewLoader yang
    sama mengikuti persen unduhan sebenarnya; unduhan berkas biasa
    menampilkan indikator SkewLoader di dalam aplikasi saat dimulai
    (progres selanjutnya di notifikasi sistem, karena memakai
    DownloadManager Android).
  - Satu komponen View kustom yang dipakai ulang, mode tentu
    (progres nyata) dan tak tentu (animasi loop), warna garis/teks
    mengikuti tema terang/gelap.
- Font teks "Loading...": **Kalam Bold** oleh Indian Type Foundry,
  dibundel di `assets/fonts/` (subset hanya huruf yang dipakai
  agar APK tetap ramping) dengan lisensi **SIL Open Font
  License 1.1** (teks lisensi lengkap di `assets/fonts/OFL.txt`).

## Rincian update v1.3 — UI ala Chrome, kenyamanan, multi-akun matang, keamanan lanjutan

### Perombakan UI/UX ala Chrome dengan aksen batik

- Tampilan diubah menyerupai browser Google Chrome Android, tetap
  dengan identitas Estte (logo E, aksen batik gradasi) dan tanpa
  meniru logo/merek Google.
- **Toolbar atas ramping**: tombol profil berwarna di kiri, bilah
  alamat berbentuk pil membulat dengan ikon gembok di tengah, tombol
  jumlah tab berbentuk kotak membulat dan menu ⋮ di kanan. Bilah
  progres tipis tampil di bawah toolbar saat halaman memuat.
- **Halaman tab baru ala Chrome**: logo Estte di tengah atas, kotak
  pencarian pil besar berbayangan lembut, pintasan lingkaran ikon +
  label (pr.social, Google, YouTube, Wikipedia) di atas background
  batik gradasi lembut.
- **Pengalih tab grid kartu**: kartu tab berisi favicon huruf, judul,
  alamat, tombol tutup ×, kartu aktif ditandai bingkai warna profil,
  dan tombol tab baru.
- **Menu ⋮ ala Chrome**: daftar berikon sederhana di kiri tiap baris
  dengan pemisah antar kelompok (muat ulang, maju, tab baru, tab
  samaran, bookmark, riwayat, mode desktop, terjemahkan, mode baca,
  profil, tema, keamanan, update, tentang).
- Sentuhan material: sudut membulat konsisten, bayangan lembut,
  tipografi bersih. Indikator profil aktif tetap jelas (tombol
  berwarna P1–P10 dan label profil di halaman awal).

### Kenyamanan browser umum

- **Tab pulih otomatis**: tab yang terbuka tersimpan per profil
  (alamat + judul saja, tanpa isi formulir/password) dan pulih
  setelah aplikasi ditutup/dibuka lagi; tab selain yang aktif dimuat
  saat pertama dibuka agar hemat.
- **Mode desktop per situs**: menu ⋮ → Mode desktop mengganti
  User-Agent ke desktop untuk domain saat ini dan tersimpan per
  domain per profil.
- **Mode gelap batik**: menu ⋮ → Tema — Terang, Gelap (batik gelap),
  atau Ikuti sistem. UI aplikasi memakai gradasi batik gelap dengan
  teks tetap terbaca; isi situs digelapkan lewat API darkening
  WebView bila tersedia (hasilnya tergantung situs).
- **Blokir pelacak & iklan dasar**: daftar domain pelacak/iklan umum
  yang dibundel lokal di dalam aplikasi (bukan unduhan), bisa
  dimatikan di menu; jumlah yang diblokir di halaman saat ini tampil
  di baris menu tersebut. Daftarnya kecil dan dasar — bukan pengganti
  pemblokir iklan penuh, dan sebagian situs bisa tampil tidak
  sempurna; matikan bila ada situs yang rusak.
- **Terjemahkan halaman**: menu ⋮ → Terjemahkan halaman membuka
  Google Translate versi web di tab baru. Alamat halaman dikirim ke
  layanan itu hanya saat Anda menekan menu dan menyetujui dialog.
- **Mode baca bersih**: menu ⋮ → Mode baca mengekstrak teks utama
  halaman dan menampilkannya di tampilan baca lokal bertema batik
  terang/gelap. Halaman tanpa artikel (mis. aplikasi web) bisa
  gagal diekstrak.
- **Gestur**: geser dari tepi kiri/kanan untuk kembali/maju, geser
  pada toolbar untuk pindah tab, tarik ke bawah di puncak halaman
  untuk memuat ulang (pull-to-refresh sederhana).

### Multi-akun lebih matang

- **10 profil terisolasi** (naik dari 5), masing-masing proses +
  direktori data WebView sendiri; Profil 1 tetap memakai data lama
  agar login tidak hilang.
- **Warna pembeda tiap profil**: tampil di tombol profil, label
  profil, daftar profil, dan bingkai kartu tab aktif; warna profil
  aktif bisa dipilih dari palet di menu ⋮ → Warna profil ini.
- **Kunci PIN per profil**: menu ⋮ → Kunci PIN profil ini untuk
  memasang PIN 4–6 digit; membuka profil terkunci meminta PIN, atau
  biometrik (sidik jari/wajah) bila perangkat mendukung. Ganti/hapus
  PIN meminta PIN lama. Batasnya: ini **kunci tampilan, bukan
  enkripsi data** — PIN disimpan hanya sebagai hash PBKDF2 + salt,
  tetapi data profil tidak terenkripsi, dan PIN yang lupa tidak bisa
  dipulihkan dari dalam aplikasi. Profil yang sudah terbuka tetap
  terbuka selama prosesnya hidup; kunci berlaku saat profil dibuka
  dari awal.
- **Ekspor/impor bookmark**: menu ⋮ → Ekspor bookmark menyimpan JSON
  bookmark profil aktif lewat pemilih berkas sistem; Impor bookmark
  membaca JSON dan menggabungkannya ke profil aktif. Berkas
  divalidasi dan hanya URL `https://` yang diterima.

### Keamanan lanjutan

- **Peringatan phishing**: di atas Safe Browsing, heuristik lokal
  memeriksa domain mirip merek terkenal dengan ejaan menyimpang
  atau punycode, URL dengan tanda @, IP mentah, subdomain sangat
  banyak, dan kata login/verifikasi pada nama domain. Situs yang
  mencurigakan menampilkan dialog peringatan sebelum dibuka;
  **Tetap lanjut** berlaku untuk kunjungan itu saja (per sesi),
  tidak ada pemblokiran permanen. Heuristik bisa salah positif —
  baca alasannya sebelum memutuskan.
- **Mode samaran**: menu ⋮ → Tab samaran baru membuka sesi samaran
  di proses dan direktori data khusus. Riwayat tidak dicatat,
  bookmark tidak disimpan, tab tidak dipulihkan, dan seluruh data
  sesi (cookies, storage, cache) dihapus saat sesi diakhiri
  (menu ⋮ → Akhiri sesi samaran) atau aplikasi ditutup. Batasnya:
  ini **bukan anonim** — situs dan jaringan tetap melihat alamat IP
  perangkat, dan berkas yang diunduh tetap tersimpan di folder
  unduhan.
- **Pengingat bersihkan cookies**: pengingat dalam aplikasi paling
  sering sebulan sekali (tanpa notifikasi latar) menyarankan
  membersihkan cookies profil yang lama tidak dipakai, dengan
  tombol menuju pilihan profil, tunda sebulan, atau matikan
  pengingat. Bisa dimatikan/dihidupkan di menu.
- Izin baru hanya `USE_BIOMETRIC` (izin normal tanpa dialog izin,
  khusus membuka kunci profil dengan biometrik framework).

## Rincian update v1.2 — multi-akun terpisah per profil

- **5 profil akun** (Profil 1–5): tiap profil bisa diisi akun
  pr.social yang berbeda. Cookies, sesi login, WebStorage, cache,
  riwayat, dan bookmark tiap profil **benar-benar terpisah** — login
  atau logout di satu profil tidak memengaruhi profil lain.
- Tab-tab di dalam satu profil berbagi akun profil itu; antarprofil
  tidak saling terhubung.
- Cara pakai: ketuk tombol **P1 ▾** (nomor profil aktif) di kiri atas
  toolbar, atau label "Profil aktif" di halaman awal, atau menu ⋮ →
  **Ganti profil akun**, lalu pilih profil tujuan. Login akun lain di
  profil tersebut sekali saja; setelah itu tiap profil mengingat
  akunnya sendiri.
- Nama profil bisa diganti (mis. "Akun utama", "Akun 2") lewat menu
  ⋮ → **Ganti nama profil ini**. Indikator profil aktif selalu
  terlihat di toolbar dan halaman awal agar tidak salah akun.
- **Profil 1 memakai data lama** dari v1.0/v1.1, jadi sesi login
  pr.social yang sudah ada tidak hilang saat update ke v1.2.
- Menu **Hapus cookies & cache** dan **Hapus riwayat** hanya
  menghapus profil yang sedang aktif; dialog konfirmasinya menyebut
  nama profil tersebut.
- Mesin pencari dan URL manifest update berlaku global untuk semua
  profil.
- Cara isolasi bekerja: tiap profil 2–5 berjalan di **proses
  Android terpisah** (`:profil2` dst.) dengan direktori data WebView
  sendiri (`WebView.setDataDirectorySuffix`), bukan simpan-pulihkan
  cookies manual. Tidak ada fitur impor/tempel cookies.
- **Syarat Android naik ke 9.0 (API 28)**: `setDataDirectorySuffix`
  baru tersedia di API 28, dan itu satu-satunya cara resmi memisahkan
  data WebView antarprofil. Daripada profil tambahan yang diam-diam
  tidak terpisah di Android lama, minSdk dinaikkan ke 28 agar
  isolasinya selalu sungguhan. HP Android 7–8 tidak bisa memasang
  v1.2 (tetap bisa memakai v1.1 satu akun).

## Rincian update v1.1

- **Browser umum**: halaman awal kini punya kotak pencarian besar
  (ketik kata kunci atau alamat), pintasan pr.social, Google, YouTube,
  dan Wikipedia.
- **Tema batik gradasi**: background UI bermotif batik kawung original
  yang digambar programatis di dalam aplikasi (bukan gambar dari
  internet), dilapisi gradasi krem–cokelat muda–indigo lembut dengan
  motif berkontras rendah. Kartu pintasan dan kotak pencarian memakai
  permukaan putih lembut semi-opak agar teks tetap nyaman dibaca.
  Motif hanya untuk UI aplikasi; isi halaman web tetap bersih.
- **Pilihan mesin pencari**: Google, Bing, atau DuckDuckGo
  (menu ⋮ → Mesin pencari); pilihan tersimpan dan dipakai bilah alamat
  serta kotak pencarian.
- **Bookmark**: menu ⋮ → Bookmark halaman ini; daftar bookmark bisa
  dibuka/dihapus lewat menu ⋮ → Bookmark.
- **Riwayat**: daftar riwayat kunjungan (menu ⋮ → Riwayat), bisa
  dibuka/dihapus per item; menu Hapus riwayat tetap ada.
  Bookmark, riwayat, dan pengaturan hanya tersimpan lokal di HP,
  tanpa analytics/pelacakan.
- **Popup update**: aplikasi dapat memeriksa update dan menampilkan
  popup sederhana berisi versi baru dan rincian update-nya, dengan
  tombol **Update sekarang**, **Nanti**, dan **Lewati versi ini**.
  Lihat bagian "Popup update" di bawah — fitur ini aktif setelah
  manifest update di-hosting.
- Versi aplikasi saat ini ditampilkan di menu ⋮ → Tentang.

## Cara install / update

1. Salin berkas `EstteBrowser.apk` ke HP Android.
2. Ketuk berkasnya untuk install. Jika muncul peringatan, izinkan
   "Install aplikasi tidak dikenal" / "Install from unknown sources"
   untuk aplikasi yang dipakai membuka berkas (mis. File Manager),
   lalu lanjutkan install. Peringatan ini normal karena APK tidak
   berasal dari Play Store.
3. Update dari v1.0/v1.1 bisa langsung ditimpa (tanda tangan sama),
   data dan sesi login tetap tersimpan sebagai Profil 1.
   Syarat: Android 9.0 (API 28) ke atas.
4. Setelah terinstall, buka **Estte Browser** dan mulai dari kotak
   pencarian atau pintasan umum di halaman awal. Situs favorit Anda
   bisa diketik di bilah alamat, login manual sekali di sana, lalu
   disimpan sebagai bookmark sendiri.

## Popup update — cara mengaktifkan

Popup update **belum aktif secara bawaan** karena belum ada server
hosting untuk manifest dan APK update. Cara mengaktifkannya:

1. Hosting dua berkas di URL HTTPS tetap milik Anda sendiri,
   misalnya GitHub Pages/Release:
   - berkas manifest JSON (contoh: `update-manifest.example.json`), dan
   - berkas `EstteBrowser.apk` versi baru.
2. Isi manifest, contoh format:

   ```json
   {
     "versionCode": 4,
     "versionName": "1.3",
     "apkUrl": "https://hosting-anda.example/EstteBrowser.apk",
     "changelog": "- Rincian update baris pertama\n- Baris kedua",
     "mandatory": false
   }
   ```

3. Di aplikasi, buka menu ⋮ → **URL manifest update**, masukkan URL
   HTTPS manifest tersebut sekali, lalu simpan.

Setelah itu:

- Aplikasi memeriksa manifest maksimal **sekali per hari** saat dibuka,
  dan kapan saja lewat menu ⋮ → **Cek update**.
- Bila `versionCode` manifest lebih besar dari versi terpasang, muncul
  popup "Update tersedia: Estte Browser vX.Y" beserta rincian update
  (changelog) apa adanya.
- **Update sekarang** mengunduh APK dari `apkUrl` (hanya HTTPS) dengan
  bilah progres, lalu membuka installer Android.
- **Nanti** menunda popup; **Lewati versi ini** (hanya bila
  `mandatory: false`) membuat versi itu tidak ditawarkan lagi.
- Bila URL manifest kosong atau pengambilan gagal, cek otomatis diam
  saja dan tidak mengganggu; cek manual menampilkan pesan singkat.
- Selama manifest belum di-hosting, update dikirim manual lewat chat
  seperti biasa.

Keamanan update:

- Manifest dan APK hanya diambil lewat HTTPS; URL non-HTTPS ditolak.
- Izin `REQUEST_INSTALL_PACKAGES` ditambahkan khusus agar installer
  Android bisa memasang update yang Anda setujui. Trade-off: aplikasi
  ini jadi mampu meminta pemasangan APK, jadi hanya setujui update
  dari manifest yang Anda hosting/percayai sendiri. Android tetap
  meminta konfirmasi Anda di layar installer, dan **menolak update
  bila tanda tangan APK berbeda** dari versi terpasang — jadi APK
  palsu dari pihak lain tidak bisa menimpa Estte Browser Anda.
- Berkas APK update diunduh ke cache internal aplikasi dan diserahkan
  ke installer lewat penyedia berkas hanya-baca yang tidak diekspor.

## Tentang login & cookies

- Cookies/login di HP **terpisah** dari browser cloud, jadi login
  ke situs mana pun perlu dilakukan sekali secara manual di aplikasi ini.
  Setelah itu sesi tersimpan di HP (cookies persisten) dan tidak perlu
  login berulang, sampai Anda menghapus cookies atau situs
  mengakhiri sesinya sendiri.
- Tidak ada fitur impor/tempel cookies manual — demi keamanan sesi,
  login hanya lewat halaman resmi situs yang Anda buka.
- Cookie pihak ketiga diaktifkan agar proses login tidak rusak
  (beberapa situs membutuhkannya). Trade-off: situs yang dibuka bisa
  menaruh cookie pihak ketiga seperti di browser biasa. Anda bisa
  membersihkannya kapan saja lewat menu **Hapus cookies & cache**
  (semua sesi login akan keluar).

## Fitur

- Multi-akun: 10 profil terpisah berwarna + kunci PIN/biometrik (cookies/login/riwayat/bookmark
  sendiri-sendiri), pindah lewat tombol P1–P10 di toolbar.
- Multi-tab: tombol angka tab untuk daftar/pindah/tutup tab,
  tab baru dari menu atau daftar tab.
- Kotak pencarian besar di halaman awal + bilah alamat: ketik alamat
  tanpa `https://` dilengkapi otomatis; teks yang bukan alamat
  diarahkan ke mesin pencari pilihan (Google/Bing/DuckDuckGo).
- Pintasan halaman awal: Google, YouTube, Wikipedia, Berita.
- Bookmark dan riwayat lokal (tambah, buka, hapus).
- Tombol kembali / maju / muat ulang, bilah progres.
- Upload berkas dari situs (pemilih berkas bawaan Android).
- Unduhan tersimpan di folder unduhan khusus aplikasi
  (`Android/data/id.bagas.browser/files/Download`), minta konfirmasi
  sebelum dimulai.
- Popup update dengan rincian update (setelah manifest di-hosting).

## Keamanan yang diterapkan

- Hanya koneksi HTTPS: `usesCleartextTraffic=false` dan
  network security config melarang cleartext; tautan `http://`
  dinaikkan otomatis ke `https://`.
- Sertifikat SSL bermasalah selalu dibatalkan (tidak pernah
  diteruskan) dan pengguna diberi peringatan.
- Skema berbahaya (`file:`, `javascript:`, `data:`, `blob:`) diblokir;
  skema lain yang membuka aplikasi eksternal (`tel:`, `mailto:`,
  `intent:`, dsb.) minta konfirmasi dulu.
- Unduhan berkas minta konfirmasi sebelum dimulai.
- WebView dikeraskan: akses file/konten dimatikan, mixed content
  dilarang (`MIXED_CONTENT_NEVER_ALLOW`), Safe Browsing aktif,
  geolokasi mati, penyimpanan password & data formulir mati.
- `allowBackup=false`, `debuggable=false`, izin hanya `INTERNET`,
  `ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES` (khusus update
  yang disetujui pengguna, lihat trade-off di atas), dan
  `USE_BIOMETRIC` (izin normal, khusus membuka kunci profil).
  Komponen non-launcher tidak diekspor; penyedia berkas update
  hanya-baca dan hanya menyajikan folder cache update.
- Menu **Hapus cookies & cache** dan **Hapus riwayat** untuk
  membersihkan sesi.
- Tanpa analytics, tanpa pelacakan, tanpa mengirim data ke server
  mana pun selain situs yang Anda buka sendiri dan — bila Anda
  mengaturnya — URL manifest update Anda sendiri.

## Catatan build

APK dibangun manual (javac + d8 + aapt2 + zipalign + apksigner)
dan ditandatangani dengan keystore `estte-release.keystore` yang sama
dengan v1.0 (kata sandinya di `keystore-password.txt` — simpan
baik-baik, dibutuhkan untuk update aplikasi yang sama). Build sudah
diverifikasi dengan `apksigner verify` (skema v3 valid; v2 tidak
perlu lagi karena minSdk 28), tetapi belum diuji di HP fisik.
Yang terutama perlu dicoba langsung di HP pada v1.3: perpindahan
antarprofil dan mode samaran (proses terpisah), kunci PIN/biometrik,
gestur tepi/toolbar dan pull-to-refresh, mode gelap, pemblokiran
pelacak, mode baca, serta ekspor/impor bookmark.
