# Panduan Kerja Tim ReFind

Tujuan: `main` selalu stabil, semua perubahan masuk lewat Pull Request, dan setiap tugas
punya jejak yang jelas.

## Ringkasan alur

1. Ambil satu **Issue** dari daftar penugasan, lalu assign ke dirimu.
2. Buat **branch** dari `main` dengan nama yang menyebut nomor issue.
3. Kerjakan tugas, commit dengan pesan yang jelas.
4. Push branch, buka **Pull Request** ke `main`, isi `Closes #<nomor-issue>`.
5. Minta minimal 1 anggota me-review. Setelah disetujui, merge.
6. Issue otomatis tertutup dan checkbox di issue tracking ikut tercentang.

## Daftar tugas

- Semua penugasan: https://github.com/oooryzaaa/FP_PEMMOB_REFIND/issues
- Checklist keseluruhan: issue **#14 [Tracking] Daftar penugasan FP PEMMOB**
- Label yang dipakai:
  - `figma`, `prototype`, `documentation`
  - `prioritas-1`, `prioritas-2`, `prioritas-3`
  - `status-belum-mulai`, `status-dikerjakan`, `status-perlu-revisi`, `status-selesai`

## Aturan branch

Satu issue = satu branch. Jangan commit langsung ke `main`.

| Jenis | Pola nama | Contoh |
|---|---|---|
| Fitur / tugas | `feat/<no-issue>-<slug>` | `feat/12-sambung-prototype` |
| Perbaikan | `fix/<no-issue>-<slug>` | `fix/5-scan-nfc-gagal` |
| Dokumentasi / desain | `docs/<no-issue>-<slug>` | `docs/13-design-md` |

Contoh perintah:

```bash
git checkout main
git pull origin main
git checkout -b feat/12-sambung-prototype
```

## Commit

Format Conventional Commits:

```text
feat: tambah form laporan hilang
fix: perbaiki state error input NFC
docs: susun DESIGN.md dari Figma
```

Satu commit sebaiknya fokus pada satu perubahan kecil.

## Pull Request

1. Push branch:
   ```bash
   git push -u origin feat/12-sambung-prototype
   ```
2. Buka Pull Request ke `main`, isi template yang muncul.
3. Di deskripsi, tulis:
   ```text
   Closes #12
   ```
4. Assign reviewer (minimal 1 anggota lain).
5. Setelah disetujui dan build sukses, klik **Merge pull request**.

## Review

- Cek apakah perubahan sesuai isi issue.
- Cek tidak ada file sensitif: `google-services.json`, `local.properties`, `.commandcode/`.
- Untuk perubahan UI, minta screenshot.
- Kalau ada yang kurang, minta perubahan lewat komentar PR, bukan langsung merge.

## Menjaga `main` tetap stabil

Disarankan mengaktifkan branch protection (gratis untuk repo publik):

1. Buka **Settings** -> **Branches** -> **Add branch protection rule**.
2. Branch name pattern: `main`.
3. Centang **Require a pull request before merging**.
4. Simpan.

Setelah aktif, push langsung ke `main` akan ditolak dan semua perubahan wajib lewat PR.

## Untuk tugas Figma

- Kerjakan sesuai panduan di Google Doc kelompok: satu prompt = satu layar.
- Update label status issue: `status-belum-mulai` -> `status-dikerjakan` -> `status-selesai`
  (atau `status-perlu-revisi`).
- Lampirkan screenshot PNG 2x dan catat prompt di log Figma.
- Tulis nama frame dengan pola `Nama layar - state`, misalnya `Scan NFC - gagal`.
