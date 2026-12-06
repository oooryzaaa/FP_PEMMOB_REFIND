# AGENTS.md - FP PEMMOB (ReFind)

## Ringkasan proyek

- Nama: **ReFind - AI-Powered Lost & Found**.
- Mata kuliah: FP PEMMOB, aplikasi Android native **Java**.
- Fitur: Lost/Found Reporting, AI matching, GPS + OpenStreetMap, NFC, smart notification,
  claim + fingerprint.
- Sensor yang dipakai: **GPS, kamera, NFC, fingerprint**.
- Repo: https://github.com/oooryzaaa/FP_PEMMOB_REFIND
- Mockup live: https://refind-pemmob.surge.sh
- Branch utama: `main`; semua perubahan lewat branch + Pull Request (lihat `CONTRIBUTING.md`).

## Peran pemilik repo

- Mengambil **bagian 2 step 1**: flow aplikasi, struktur database & arsitektur, rancangan UI/UX.
- Rancangan bagian 2 sudah selesai di `docs/`; sisa pekerjaan adalah implementasi/deploy/QA yang
  dilacak sebagai GitHub Issues.
- Sebagai owner repo: assign PIC, review PR, jaga `main`, dan pastikan dokumen arsitektur tetap
  sinkron dengan kode.

## Stack dan versi

- Java, Gradle 9.6.0, AGP 9.4.1, compileSdk 37, minSdk 24, Java 11.
- Firebase Auth, Firestore, Storage (Firebase BOM 33.7.0).
- ML Kit Image Labeling + heuristik warna/teks/lokasi.
- osmdroid 6.1.20 (OpenStreetMap, tanpa API key) + play-services-location.
- NFC (Ndef/NdefFormatable) + BiometricPrompt.
- ViewBinding, Material 3, Glide, RecyclerView.

## Status terakhir (6 Desember 2026)

- PR #27 (`feat/ui-figma-gsm`) sudah di-merge ke `main`: seluruh layar di-restyle ke design
  system Dark Magenta + Nunito (`DESIGN.md`), tambah `PhotoPicker` (kamera + galeri + EXIF +
  fallback upload non-fatal), perbaikan Dashboard (5 laporan aktif terbaru + grid seragam), dan
  pencarian laporan + `ReportSearchFilterTest`.
- `gradlew.bat :app:assembleDebug` dan `gradlew.bat :app:testDebugUnitTest` sukses.
- Kode fitur inti sudah ada: auth, form Lost/Found + kamera, AI matching, NFC, claim/fingerprint,
  feed/search/detail/peta, notifikasi in-app + unread dot, items, profile.
- Firebase asli belum dikonfigurasi: `app/google-services.json` belum ada; Splash menampilkan
  dialog konfigurasi.
- `local.properties`, `google-services.json`, `.commandcode/`, dan build output tidak di-commit.
- Mockup sudah live di Surge; deploy ulang: `mockups/deploy-surge.ps1` (login Surge manual).

## Dokumen dan artefak

- `README.md` - halaman utama repositori (format lengkap + galeri desain Figma + tim).
- `DESIGN.md` & `docs/figma/` - source of truth UI Dark Magenta + logo SVG & referensi PNG.
- `CLAUDE.md` - entry point konteks proyek untuk coding agent.
- `docs/01-flow-aplikasi.md` - 8 flow + sitemap + status.
- `docs/02-database-arsitektur.md` - Firestore, ERD, arsitektur MVVM, status implementasi + issue.
- `docs/03-uiux-design.md` - prinsip desain, rujukan `DESIGN.md`, wireframe, pemetaan XML.
- `exports/ReFind-Rancangan-FP-PEMMOB.docx` dan `.pdf` - gabungan 3 dokumen + lampiran diagram
  (PDF 69 halaman).
- `mockups/refind-mockup.html` - mockup interaktif.
- `firebase/firestore.rules`, `firebase/storage.rules`.

## Manajemen tugas (GitHub)

- Issues: Figma #1-#13 (#1, #4, #13 selesai), aplikasi #15-#26, tracking #14.
- Label: `figma`, `aplikasi`, `prototype`, `documentation`, `qa`, `setup`,
  `prioritas-1/2/3`, `status-belum-mulai/dikerjakan/perlu-revisi/selesai`.
- Milestone: `FP PEMMOB`, deadline 8 Desember 2026.
- Alur: assign issue -> branch `feat/<no-issue>-<slug>` -> PR ke `main` dengan `Closes #n` ->
  review -> merge.
- Branch protection belum diaktifkan.
- Detail: `CONTRIBUTING.md`, issue tracking #14.

## Sisa pekerjaan utama

1. #15 Setup Firebase: buat project, taruh `google-services.json`, aktifkan Auth/Firestore/Storage,
   deploy rules.
2. Uji #16 auth dan #17 form di device.
3. #19 NFC dan #20 fingerprint di HP fisik (mode simulasi tersedia untuk emulator).
4. #18 tampilan skor/alasan di detail kandidat, #22/#23 jarak & reverse geocode `address`.
5. #21 keamanan: deploy rules, batasi update, sembunyikan `verificationAnswer`.
6. #25 QA/demo: data demo, uji end-to-end, video, APK final.
7. #26 laporan akhir & regenerate ekspor dokumen bila diperlukan.
- Sisa Figma P1: #2-#3, #5-#7, #12 masih belum mulai.

## Keputusan teknis dan batasan

- Matching di klien (tanpa Cloud Functions), ambang skor 0.55, maksimal 20 kandidat terbaru.
- `verificationAnswer` masih dapat dibaca klien lain; batasan demo.
- Notifikasi in-app realtime; FCM push belum diimplementasikan.
- Peta osmdroid butuh internet untuk tile; atribusi OSM via `CopyrightOverlay`.
- Chat koordinasi dan expiry laporan belum diimplementasikan (opsional).
- Rules Firestore demo-grade; belum untuk produksi.

## Perintah penting

- Build: `gradlew.bat :app:assembleDebug`
- Stop daemon: `gradlew.bat --stop`
- Deploy mockup:
  `powershell -ExecutionPolicy Bypass -File "mockups\deploy-surge.ps1" refind-pemmob.surge.sh`
- Sumber dokumen: `docs/*.md`; hasil ekspor ada di `exports/`.

## Aturan untuk agent berikutnya

- Jangan commit `app/google-services.json`, `local.properties`, `.commandcode/`, atau build output.
- Jangan push langsung ke `main`; pakai branch + PR.
- Jika koleksi/field Firestore berubah, perbarui `docs/02-database-arsitektur.md`.
- Jika fitur selesai, update label issue dan checklist tracking #14.
- Komunikasi dengan user memakai bahasa Indonesia casual; kode/komentar/commit message dalam
  bahasa Inggris.
