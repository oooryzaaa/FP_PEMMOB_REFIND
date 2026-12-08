# ReFind — Kumpulan Aset Demo (Screenshot HD & Video MP4)

Kumpulan aset nyata aplikasi **ReFind** yang direkam langsung di **Samsung Galaxy S24 (`SM-S921B`, Android 16 / SDK 36)** pada 8 Desember 2026 (`main` @ `32ce5ea`). Siap dipakai untuk **slide PPT**, **Canva**, dan **video demo final**.

Laporan pengujian lengkap: [`docs/qa-report.md`](../docs/qa-report.md).

---

## 1. Video Cuplikan Demo (`videos/`)

Format: `1080×2340`, 8 Mbps, durasi ~18 detik per klip (klik file → klik **Download raw** di GitHub).

| File | Ukuran | Isi Cuplikan | Cocok untuk |
|---|---|---|---|
| [`clip_01_beranda_laporan_peta.mp4`](videos/clip_01_beranda_laporan_peta.mp4) | 7,87 MB | Beranda → Daftar Laporan (filter *Hilang / Semua*) → Detail Laporan (*Camera sony* + peta ITS + banner privasi) → Peta Temuan OSM | Slide *Alur Pelaporan & Peta* / opening video demo |
| [`clip_02_form_nfc_profil.mp4`](videos/clip_02_form_nfc_profil.mp4) | 8,27 MB | Beranda → Form Lapor Temuan (scroll NFC, ML Kit, GPS, pertanyaan verifikasi) → Barang Saya NFC → Scan NFC → Profil | Slide *Sensor & Keamanan* / segmen walkthrough |

---

## 2. Galeri Screenshot HD untuk PPT (`screenshots/`)

Resolusi asli `1080×2340` PNG tanpa watermark:

| Beranda | Daftar Laporan | Detail Laporan (Foto Supabase + Peta) |
|---|---|---|
| ![Beranda](screenshots/01_beranda.png) | ![Daftar Laporan](screenshots/02_daftar_laporan.png) | ![Detail Laporan](screenshots/03_detail_laporan.png) |
| `01_beranda.png` | `02_daftar_laporan.png` | `03_detail_laporan.png` |

| Detail Laporan (Privasi) | Peta Temuan (OpenStreetMap) | Form Lapor Hilang |
|---|---|---|
| ![Detail Privasi](screenshots/04_detail_laporan_peta.png) | ![Peta Temuan](screenshots/05_peta_temuan.png) | ![Form Lapor Hilang](screenshots/06_form_lapor_hilang.png) |
| `04_detail_laporan_peta.png` | `05_peta_temuan.png` | `06_form_lapor_hilang.png` |

| Form Lapor Temuan (NFC & Chip) | Form Lapor Temuan (GPS & Verifikasi) | Barang Saya (NFC) |
|---|---|---|
| ![Form Lapor Temuan](screenshots/07_form_lapor_temuan.png) | ![Form Verifikasi](screenshots/08_form_lapor_temuan_verifikasi.png) | ![Barang Saya](screenshots/09_barang_saya_nfc.png) |
| `07_form_lapor_temuan.png` | `08_form_lapor_temuan_verifikasi.png` | `09_barang_saya_nfc.png` |

| Scan NFC | Notifikasi | Profil |
|---|---|---|
| ![Scan NFC](screenshots/10_scan_nfc.png) | ![Notifikasi](screenshots/11_notifikasi.png) | ![Profil](screenshots/12_profil.png) |
| `10_scan_nfc.png` | `11_notifikasi.png` | `12_profil.png` |

---

## 3. Rekomendasi Pemetaan ke Slide PPT

- **Slide Overview & UI Design System:** `01_beranda.png`, `12_profil.png`
- **Slide Pelaporan & AI (ML Kit + Supabase Storage):** `06_form_lapor_hilang.png`, `07_form_lapor_temuan.png`, `03_detail_laporan.png`
- **Slide Pencarian & Filter:** `02_daftar_laporan.png`
- **Slide Sensor GPS & OpenStreetMap:** `05_peta_temuan.png`, `08_form_lapor_temuan_verifikasi.png`
- **Slide Sensor NFC:** `09_barang_saya_nfc.png`, `10_scan_nfc.png`
- **Slide Keamanan & Privasi Klaim:** `08_form_lapor_temuan_verifikasi.png`, `04_detail_laporan_peta.png`, `11_notifikasi.png`
