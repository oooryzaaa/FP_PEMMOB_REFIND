# Uji Firestore Security Rules (#21)

Rules: [`firebase/firestore.rules`](../firebase/firestore.rules).
Tes otomatis: [`firebase/test/rules.test.mjs`](../firebase/test/rules.test.mjs) (Firestore
Emulator + `@firebase/rules-unit-testing`).

## 1. Menjalankan tes otomatis

Butuh Node 18+ dan Java 21+ (`JAVA_HOME`; JBR bawaan Android Studio juga bisa).

```bash
cd firebase/test
npm install
npm test        # emulator Firestore di port 8089, project demo-refind (tanpa akses cloud)
```

Aktor: **A** = pemilik barang hilang (pengklaim), **B** = penemu, **C** = user lain.

## 2. Hasil (7 Desember 2026): 36 passing, 0 failing

Tiga kasus baru untuk laporan temuan dari laporan hilang dan klaim pada laporan yang dicabut
ditambahkan setelah hasil tersebut. Belum dapat dijalankan di workspace ini karena Firestore
Emulator memerlukan JDK 21+, sedangkan JDK yang tersedia adalah 17.

### Kasus wajib

| # | aktor | aksi | harapan | hasil |
|---|---|---|---|---|
| 1 | A | buat report dengan `reporterId = A` | ✅ diizinkan | lulus |
| 2 | A | buat report dengan `reporterId = B` | ❌ ditolak | lulus |
| 3 | B | ubah `itemName` report milik A | ❌ | lulus |
| 4 | B | ubah `status` report A ke `CLAIMED` saja | ✅ | lulus |
| 5 | B | baca `reports/{A}/private/verification` (juga A/C baca private milik B) | ❌ | lulus |
| 6 | B | buat report dengan `verificationAnswer` terisi | ❌ | lulus |
| 7 | A | klaim report temuan B, jawaban benar | ✅ | lulus |
| 8 | A | klaim dengan jawaban salah | ❌ | lulus |
| 9 | A | buat klaim langsung `APPROVED` | ❌ | lulus |
| 10 | A | set klaim `COMPLETED` | ❌ | lulus |
| 11 | B | set klaim `APPROVED` → `COMPLETED` | ✅ | lulus |
| 12 | C | baca claim / match antara A dan B | ❌ | lulus |
| 13 | B | baca notifikasi milik A | ❌ | lulus |
| 14 | B | ubah `nfcTagId` item milik A | ❌ | lulus |
| 15 | B | query `items` `nfcTagId == tag` (lookup NFC) | ✅ | lulus |
| 16 | A | query `claims` hanya `reportId` | ❌ | lulus; query baru di kode (`reportId AND (ownerId OR finderId == uid)` dan `reportId AND finderId == uid`) ✅ |

### Regresi alur aplikasi

| alur | hasil |
|---|---|
| Penemu membuat report FOUND + `private/verification` dalam satu batch | ✅ lulus |
| User lain menulis jawaban private report orang lain | ❌ ditolak, lulus |
| Pelapor membaca jawaban private miliknya | ✅ lulus |
| Matching: pelapor membuat match + menandai report sendiri `MATCHED` | ✅ lulus |
| Matching: C membuat match antara A dan B | ❌ ditolak, lulus |
| Dashboard: `matches.ownerId == uid` | ✅ lulus |
| Detail: query best-match yang di-scope (owner, finder, user lain = hasil kosong) | ✅; query lama tanpa uid ❌, lulus |
| "Bukan milikku": owner `REJECTED` ✅, C ❌ | lulus |
| Approve klaim (batch: claim `APPROVED` + report penemu `CLAIMED`) oleh pengklaim | ✅ lulus |
| Serah terima (batch: claim `COMPLETED` + report `RETURNED` + match `ACCEPTED`) oleh penemu | ✅ lulus |
| Penemu / user lain approve klaim `PENDING` | ❌ ditolak, lulus |
| Klaim ke report sendiri / `finderId` palsu | ❌ ditolak, lulus |
| Notifikasi: list + mark all read oleh penerima ✅; user lain baca/ubah ❌ | lulus |
| Notifikasi: user mana pun bisa membuat notifikasi ke user lain | ✅ (keterbatasan, sengaja diuji) |
| Items: pemilik update ✅; B membuat item atas nama A ❌ | lulus |
| Users: tulis profil sendiri saja | lulus |
| Data lama: report yang masih menyimpan `verificationAnswer` plaintext tidak bisa di-update status oleh pihak lain | ❌ ditolak, lulus (**hapus data lama sebelum publish**) |

**Kontrol:** tes yang sama dijalankan ke rules lama (`main`): 19 kasus gagal, jadi tesnya
memang membedakan rules lama dan baru.

### Penyesuaian dari draft rules

Draft awal memakai `uid() in [resource.data.ownerId, resource.data.finderId]` untuk
`matches` dan `claims`. Di emulator, bentuk ini **menolak query yang hanya memfilter salah satu
field**, termasuk query Dashboard `matches.ownerId == uid` (error `Property finderId is undefined
on object`). Diganti dengan `isParticipant(data)` = `data.ownerId == uid() || data.finderId ==
uid()`, yang short-circuit sehingga query satu field maupun query `OR` bisa dibuktikan. Aturan
lain sama persis dengan draft.

## 3. Uji manual 2 akun di HP

Siapkan dua HP (atau HP + emulator) dengan APK branch ini, akun **A** (pemilik) dan **B**
(penemu). Buka Firebase console → Firestore untuk mengecek data.

1. **A lapor hilang**: Beranda → *Lapor hilang* → isi "Dompet hitam", kategori Dompet, lokasi
   → Kirim. Cek `reports/{idA}`: `type=LOST`, `status=ACTIVE`, **tidak ada** field
   `verificationAnswer`.
2. **B lapor temuan**: *Lapor temuan* → "Dompet hitam" di lokasi dekat, pertanyaan "Ada stiker
   apa di dalam?", jawaban "Stiker Kucing" → Kirim.
   - `reports/{idB}` **tidak** punya `verificationAnswer`.
   - `reports/{idB}/private/verification` berisi `answer: "stiker kucing"`.
   - Muncul `matches/{id}` (`ownerId=A`, `finderId=B`, `status=NEW`); A dan B dapat notifikasi
     "Kandidat match".
3. **A klaim dengan jawaban salah**: A buka notifikasi → detail kandidat → *Ini barangku* →
   jawab "anjing" → Verifikasi. Harapan: snackbar "Jawaban salah. Sisa percobaan: 2",
   teks percobaan jadi 1, **tidak ada** dokumen baru di `claims`.
4. (Opsional) Ulangi salah dua kali lagi → tombol mati, "Klaim ditolak setelah 3 percobaan".
   Untuk lanjut, keluar lalu buka lagi layar klaim (lihat keterbatasan #1).
5. **A klaim benar**: jawab " Stiker kucing " (spasi/kapital bebas). Harapan: dokumen
   `claims/{id}` muncul dengan `status=PENDING`, `matchId` **terisi**, `answer="stiker kucing"`,
   lalu prompt fingerprint.
6. **Fingerprint A**: verifikasi → `claims.status=APPROVED`, `ownerFingerprintVerified=true`,
   `reports/{idB}.status=CLAIMED`; B dapat notifikasi "Klaim disetujui".
7. **Fingerprint B**: B buka laporan temuannya → tombol *Serah terima* → fingerprint.
   Harapan: `claims.status=COMPLETED`, `finderFingerprintVerified=true`,
   `reports/{idB}.status=RETURNED`, `matches/{id}.status=ACCEPTED`; A dapat notifikasi
   "Serah terima selesai".
8. **Cek akses silang**: login akun ketiga **C** → buka laporan temuan B → tidak ada kartu
   kandidat; tab Notifikasi C kosong (tidak melihat milik A/B).

Kalau langkah mana pun gagal dengan "PERMISSION_DENIED" di Logcat (tag `Firestore`), catat
langkah dan pesannya.

## 4. Langkah deploy (urut)

1. Build & install APK dari branch ini di **semua** HP tim (APK lama masih menulis
   `verificationAnswer` ke report dan akan ditolak rules baru).
2. Hapus data tes lama di Firestore console: koleksi `reports`, `matches`, `claims`,
   `notifications` (report lama masih berisi `verificationAnswer` plaintext, dan rules baru
   memblokir update statusnya). `users` dan `items` boleh dipertahankan.
3. Publish rules: Firebase console → Firestore → Rules → tempel isi
   `firebase/firestore.rules` → *Publish* (atau `firebase deploy --only firestore:rules`).
4. Jalankan uji manual 2 akun (bagian 3).

## 5. Keterbatasan (Spark plan, tanpa Cloud Functions)

| # | keterbatasan | dampak | mitigasi bila pakai Blaze / Cloud Functions |
|---|---|---|---|
| 1 | Batas 3 percobaan klaim hanya di klien (`ClaimViewModel`) | Pengklaim bisa menebak tanpa batas dengan membuka ulang layar klaim / memanggil API langsung; jawaban yang lemah (warna, angka pendek) bisa ditebak | Callable function `submitClaim` yang membandingkan jawaban di server dan menyimpan counter `claimAttempts/{reportId}_{uid}` yang tidak bisa ditulis klien; tolak setelah 3 kali |
| 2 | Notifikasi bisa dibuat siapa saja ke siapa saja | Spam / notifikasi palsu ("Klaim disetujui") ke user lain | Notifikasi dibuat oleh trigger `onCreate`/`onUpdate` di `matches`/`claims`; rules `notifications.create: if false` |
| 3 | Pihak lain bisa mengubah status report ke `MATCHED`/`CLAIMED`/`RETURNED` tanpa bukti | Laporan orang lain bisa "disembunyikan" dari feed (feed hanya menampilkan `ACTIVE`) | Status report hanya diubah oleh trigger saat match dibuat / claim `APPROVED` / `COMPLETED`; rules pihak lain `if false`. Tanpa Functions, rules bisa memakai `existsAfter()` ke claim terkait sebagai bukti (belum dikerjakan) |
| 4 | Email user terbaca semua user login (`users/{uid}.email`) | Kebocoran data pribadi (email bisa dipanen) | Pisahkan `users/{uid}` (publik: nama, foto) dan `users/{uid}/private/profile` (email) yang hanya pemilik bisa baca |
| 5 | Dokumen claim menyimpan `answer` yang benar | Terbaca oleh pengklaim & penemu saja (keduanya sudah tahu jawabannya) | Callable function memverifikasi tanpa menyimpan jawaban |
| 6 | Match bisa dibuat salah satu pihak dengan skor apa pun | User bisa membuat "kandidat" palsu ke laporan orang lain | Matching dipindah ke trigger `onCreate` report |
