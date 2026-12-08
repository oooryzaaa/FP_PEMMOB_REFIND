# ReFind — Kumpulan Aset Demo Final (PPT & Video Demo)

Paket lengkap aset visual **ReFind** versi final (`main` @ `6546f54`, mencakup PR #41, PR #42, dan PR #43 NFC) yang direkam langsung di **Samsung Galaxy S24 (`SM-S921B`, Android 16 / SDK 36)** dan diekspor dari **Figma** pada 8 Desember 2026. Tinggal pilih dan langsung tempel ke **PowerPoint / Canva / editor video**.

Laporan pengujian lengkap: [`docs/qa-report.md`](../docs/qa-report.md).

---

## 1. Slide Perbandingan 16:9 — Figma vs Android Asli (`comparisons/`)

Siap langsung tempel sebagai satu slide penuh (`1920×1080` PNG, tema Dark Magenta):

| Beranda & Kartu Ada Kandidat AI | Kandidat Cocok AI · Bandingkan Barang |
|---|---|
| ![Compare Beranda](comparisons/compare_01_beranda.png) | ![Compare Kandidat Cocok](comparisons/compare_05_kandidat_cocok.png) |
| [`compare_01_beranda.png`](comparisons/compare_01_beranda.png) | [`compare_05_kandidat_cocok.png`](comparisons/compare_05_kandidat_cocok.png) |

| Klaim Barang · Verifikasi Rahasia | Form Lapor Temuan · NFC & ML Kit |
|---|---|
| ![Compare Klaim](comparisons/compare_06_klaim_verifikasi.png) | ![Compare Form Temuan](comparisons/compare_02_form_temuan.png) |
| [`compare_06_klaim_verifikasi.png`](comparisons/compare_06_klaim_verifikasi.png) | [`compare_02_form_temuan.png`](comparisons/compare_02_form_temuan.png) |

| Pilih Lokasi · GPS & OpenStreetMap | Scan NFC · Hardware Aktif |
|---|---|
| ![Compare Pilih Lokasi](comparisons/compare_03_pilih_lokasi.png) | ![Compare Scan NFC](comparisons/compare_04_scan_nfc.png) |
| [`compare_03_pilih_lokasi.png`](comparisons/compare_03_pilih_lokasi.png) | [`compare_04_scan_nfc.png`](comparisons/compare_04_scan_nfc.png) |

---

## 2. Video Cuplikan Demo (`videos/`)

Format: `1080×2340`, 8 Mbps, durasi ~18 detik per klip (klik file → klik **Download raw** di GitHub).

| File | Ukuran | Isi Cuplikan | Rekomendasi Slide / Segmen |
|---|---|---|---|
| [`clip_04_kandidat_ai_peta_klaim.mp4`](videos/clip_04_kandidat_ai_peta_klaim.mp4) | 9,58 MB | **Highlight Final:** Beranda (*Ada kandidat · 2 kandidat cocok*) → *Kandidat cocok* (bandingkan barang + peta 2 pin) → *Klaim verifikasi* → *Peta temuan* baru (pin warna + *Posisimu*) → *Notifikasi* match | **Highlight utama AI Matching, Klaim & Peta** |
| [`clip_01_beranda_laporan_peta.mp4`](videos/clip_01_beranda_laporan_peta.mp4) | 7,87 MB | Beranda → Daftar Laporan (filter *Hilang / Semua*) → Detail Laporan (*Camera sony* + peta ITS + banner privasi) → Peta Temuan OSM | Opening demo & segmen pelaporan |
| [`clip_02_form_nfc_profil.mp4`](videos/clip_02_form_nfc_profil.mp4) | 8,27 MB | Beranda → Form Lapor Temuan (scroll NFC, ML Kit, GPS, pertanyaan verifikasi) → Barang Saya NFC → Scan NFC → Profil | Segmen fitur form, sensor NFC & profil |
| [`clip_03_pencarian_lokasi_nfc.mp4`](videos/clip_03_pencarian_lokasi_nfc.mp4) | 8,07 MB | Beranda → Pencarian real-time `"sony"` → Lapor Hilang → Pilih Lokasi di Peta (geser peta ITS) → Scan NFC aktif | Segmen pencarian live, GPS interaktif & NFC |

---

## 3. Logo & Aset Utama Figma (`figma/`)

| File | Resolusi / Format | Kegunaan di PPT & Video |
|---|---|---|
| [`refind-logo-transparent.png`](figma/refind-logo-transparent.png) | `1024×1024` PNG transparan | Logo ReFind bebas latar — cocok ditempel di slide PPT, Canva, atau watermark video |
| [`refind-logo-icon.png`](figma/refind-logo-icon.png) | `1024×1024` PNG rounded icon | Ikon aplikasi ReFind latar Dark Magenta — cocok untuk cover PPT & thumbnail video |
| [`refind-logo.svg`](figma/refind-logo.svg) | Vektor SVG | Versi vektor asli untuk skala bebas |
| [`gsm-design-system.png`](figma/gsm-design-system.png) | `1600×2240` PNG | Slide **Design System (GSM)** — palet Dark Magenta, tipografi Nunito, komponen tombol/chip/input |
| [`user-flow.png`](figma/user-flow.png) | Full board PNG | Slide **Arsitektur & User Flow End-to-End** |

*(Seluruh 20 layar desain Figma satuan lainnya juga tersedia di [`docs/figma/`](../docs/figma/).)*

---

## 4. Galeri 26 Screenshot HD Aplikasi Asli (`screenshots/`)

Resolusi asli `1080×2340` PNG dari Samsung Galaxy S24 tanpa watermark:

### Highlight Fitur Final (AI Matching, Klaim, Peta Baru & Notifikasi)

| Beranda (*Ada kandidat*) | Detail AI Match (`86%`, 5 chip) | Kandidat Cocok (Bandingkan) |
|---|---|---|
| ![Beranda Kandidat](screenshots/20_beranda_ada_kandidat.png) | ![AI Match 86%](screenshots/19_detail_kandidat_ai_86.png) | ![Kandidat Cocok](screenshots/21_kandidat_cocok_match.png) |
| `20_beranda_ada_kandidat.png` | `19_detail_kandidat_ai_86.png` | `21_kandidat_cocok_match.png` |

| Kandidat Cocok (Peta 2 Pin) | Klaim Verifikasi Rahasia | Peta Temuan (Legenda & *Posisimu*) |
|---|---|---|
| ![Kandidat Peta](screenshots/22_kandidat_cocok_peta_aksi.png) | ![Klaim Verifikasi](screenshots/26_klaim_verifikasi.png) | ![Peta Baru](screenshots/23_peta_temuan_baru.png) |
| `22_kandidat_cocok_peta_aksi.png` | `26_klaim_verifikasi.png` | `23_peta_temuan_baru.png` |

| Notifikasi Match Live | Laporan Saya (`MyReportsActivity`) | |
|---|---|---|
| ![Notifikasi Match](screenshots/24_notifikasi_match.png) | ![Laporan Saya](screenshots/25_laporan_saya.png) | |
| `24_notifikasi_match.png` | `25_laporan_saya.png` | |

### Alur Pelaporan, Pencarian, GPS, NFC & Profil

| Beranda | Daftar Laporan | Pencarian Live (`"sony"`) |
|---|---|---|
| ![Beranda](screenshots/01_beranda.png) | ![Daftar Laporan](screenshots/02_daftar_laporan.png) | ![Pencarian](screenshots/13_pencarian_laporan.png) |
| `01_beranda.png` | `02_daftar_laporan.png` | `13_pencarian_laporan.png` |

| Detail Laporan (Foto Supabase + Peta) | Detail Laporan (Privasi) | Peta Temuan (Overview) |
|---|---|---|
| ![Detail Laporan](screenshots/03_detail_laporan.png) | ![Detail Privasi](screenshots/04_detail_laporan_peta.png) | ![Peta Temuan](screenshots/05_peta_temuan.png) |
| `03_detail_laporan.png` | `04_detail_laporan_peta.png` | `05_peta_temuan.png` |

| Form Lapor Hilang | PhotoPicker (Kamera & Galeri) | Pilih Lokasi di Peta (ITS) |
|---|---|---|
| ![Form Hilang](screenshots/06_form_lapor_hilang.png) | ![PhotoPicker](screenshots/14_photo_picker_sheet.png) | ![Pilih Lokasi](screenshots/15_pilih_lokasi_peta.png) |
| `06_form_lapor_hilang.png` | `14_photo_picker_sheet.png` | `15_pilih_lokasi_peta.png` |

| Form Lapor Temuan (NFC & Chip) | Form Temuan (GPS & Verifikasi) | Barang Saya (NFC) |
|---|---|---|
| ![Form Temuan](screenshots/07_form_lapor_temuan.png) | ![Form Verifikasi](screenshots/08_form_lapor_temuan_verifikasi.png) | ![Barang Saya](screenshots/09_barang_saya_nfc.png) |
| `07_form_lapor_temuan.png` | `08_form_lapor_temuan_verifikasi.png` | `09_barang_saya_nfc.png` |

| Form Daftarkan Barang (NFC) | Scan NFC — Hardware Mati | Scan NFC — Hardware Aktif |
|---|---|---|
| ![Form Barang](screenshots/16_form_barang_nfc.png) | ![NFC Mati](screenshots/10_scan_nfc.png) | ![NFC Aktif](screenshots/17_scan_nfc_aktif.png) |
| `16_form_barang_nfc.png` | `10_scan_nfc.png` | `17_scan_nfc_aktif.png` |

| Scan NFC — Dialog Simulasi | Notifikasi (Kosong) | Profil |
|---|---|---|
| ![NFC Simulasi](screenshots/18_scan_nfc_simulasi.png) | ![Notifikasi](screenshots/11_notifikasi.png) | ![Profil](screenshots/12_profil.png) |
| `18_scan_nfc_simulasi.png` | `11_notifikasi.png` | `12_profil.png` |
