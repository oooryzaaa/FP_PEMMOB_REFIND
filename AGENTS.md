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
- Firebase Auth + Firestore (Firebase BOM 33.7.0); Supabase Storage untuk foto (publishable key di `local.properties`).
- ML Kit Image Labeling + heuristik warna/teks/lokasi.
- osmdroid 6.1.20 (OpenStreetMap, tanpa API key) + play-services-location.
- NFC (Ndef/NdefFormatable) + BiometricPrompt.
- ViewBinding, Material 3, Glide, RecyclerView.

## Status terakhir (6 Desember 2026 malam)

- **PR #27** (`feat/ui-figma-gsm`) di-merge: seluruh layar di-restyle ke design system Dark Magenta
  + Nunito (`DESIGN.md`), tambah `PhotoPicker` (kamera + galeri + EXIF + fallback upload non-fatal),
  perbaikan Dashboard (5 laporan aktif terbaru + grid seragam), dan pencarian laporan +
  `ReportSearchFilterTest` (6 unit test).
- **PR #28 & #29** di-merge: `README.md` dirombak ke format portofolio lengkap (logo, badges, galeri
  Figma, arsitektur, rumus AI, tim), `docs/02` & `docs/03` disinkronkan, dan `mockups/refind-mockup.html`
  di-restyle ke Dark Magenta Figma (18 layar interaktif) + sudah live di https://refind-pemmob.surge.sh.
- **PR #30** (`feat/18-match-score-reasons`) di-merge: Detail Kandidat menampilkan skor `%` AI asli,
  chip alasan kecocokan (`MatchAnalysis`), baris laporan kandidat lawan + tombol buka, pin kedua di peta,
  tombol *Bukan milikku* menandai match `REJECTED`, serta `SimilarityScorerTest` (7 unit test baru).
- **PR #31** (`docs/figma-screens-complete`) di-merge: seluruh layar Figma **#1–#11** lengkap di file
  `ReFind - UI Design` (termasuk revisi `Detail kandidat · tanpa foto` ke `72%`), 20 PNG diekspor ke
  `docs/figma/`, dan galeri `README.md` diperbarui.
- `gradlew.bat :app:assembleDebug` dan `gradlew.bat :app:testDebugUnitTest` (**13 unit test**) sukses.
- Firebase lokal (`app/google-services.json`) tidak di-commit; akun Firebase utama dikelola Alfa.
- `local.properties`, `google-services.json`, `.commandcode/`, dan build output tidak di-commit.

## Dokumen dan artefak

- `README.md` - halaman utama repositori (format lengkap + 20 galeri desain Figma + tim).
- `DESIGN.md` & `docs/figma/` - source of truth UI Dark Magenta + logo SVG & 20 referensi PNG.
- `CLAUDE.md` - entry point konteks proyek untuk coding agent.
- `docs/01-flow-aplikasi.md` - 8 flow + sitemap + status.
- `docs/02-database-arsitektur.md` - Firestore, ERD, arsitektur MVVM, status implementasi + issue.
- `docs/03-uiux-design.md` - prinsip desain, rujukan `DESIGN.md`, wireframe, pemetaan XML.
- `exports/ReFind-Rancangan-FP-PEMMOB.docx` dan `.pdf` - gabungan 3 dokumen + lampiran diagram
  (PDF 69 halaman).
- `mockups/refind-mockup.html` - mockup interaktif Dark Magenta (live di Surge).
- `firebase/firestore.rules`, `supabase/storage-setup.sql` (`firebase/storage.rules` is legacy and not used for new photo uploads).

## Manajemen tugas (GitHub)

- Issues: Figma #1–#13 (#1–#11 & #13 selesai; tinggal #12 prototype), aplikasi #15–#26 (#18 selesai),
  tracking #14.
- Label: `figma`, `aplikasi`, `prototype`, `documentation`, `qa`, `setup`,
  `prioritas-1/2/3`, `status-belum-mulai/dikerjakan/perlu-revisi/selesai`.
- Milestone: `FP PEMMOB`, deadline 8 Desember 2026.
- Alur: assign issue -> branch `feat/<no-issue>-<slug>` -> PR ke `main` dengan `Closes #n` ->
  review -> merge.
- Branch protection belum diaktifkan.
- Detail: `CONTRIBUTING.md`, issue tracking #14.

## Sisa pekerjaan utama (H-2 menuju 8 Desember)

1. **Alfa (#15 & #21)**: terapkan bucket/policy Supabase Storage untuk foto + deploy `firestore.rules`
   yang lebih ketat.
2. **Erlinda (#17 & #23)**: kategori chip & pertanyaan NFC di form temuan, isi field `address`,
   avatar header Dashboard, tes manual di HP.
3. **#12 Prototype Figma**: sambungkan interaksi klik antar layar P1 di tab Prototype Figma.
4. **#19 NFC & #20 Fingerprint**: uji langsung di HP fisik (2 akun).
5. **#25 QA/demo & #26 laporan akhir**: uji end-to-end 2 akun, rekam video demo, APK final, dan
   regenerate ekspor DOCX/PDF final.

## Keputusan teknis dan batasan

- Matching di klien (tanpa Cloud Functions), ambang skor 0.55, maksimal 20 kandidat terbaru.
- `verificationAnswer` masih dapat dibaca klien lain; batasan demo.
- Notifikasi in-app realtime; FCM push belum diimplementasikan.
- Peta osmdroid butuh internet untuk tile; atribusi OSM via `CopyrightOverlay`.
- Chat koordinasi dan expiry laporan belum diimplementasikan (opsional).
- Rules Firestore demo-grade; upload anon Supabase Storage juga hanya untuk demo dan belum aman untuk produksi.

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
