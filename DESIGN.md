# DESIGN.md — ReFind UI (source of truth)

This file is the single source of truth for the ReFind UI. It replaces the teal light design
system that used to live in `docs/03-uiux-design.md` section 2 and `res/values/colors.xml`.
The team approved the Figma design on 3 Dec 2026.

- Figma file: https://www.figma.com/design/Vr8qgNhJWNVxGWTsZJRZhg/ReFind---UI-Design
  (page `GSM` = design system, page `Screens` = screens).
- The Figma file can NOT be read by tools (Figma MCP quota is exhausted). Use the PNG
  references in `docs/figma/` and the values in this file.
- Stack reminder: Java + XML Views + Material 3 (NOT Jetpack Compose).
- Logo: `docs/figma/refind-logo.svg` (owl with magnifying-glass eye).

## 1. Non-negotiable rules

1. **Dark mode only.** No light theme, no DayNight.
2. Use the tokens below. **Never hardcode a new hex color** in a layout.
3. **Glossy is reserved**: only the ONE primary action per screen and the Scan button are
   glossy. Status chips use a *subtle* bubble. Everything else is flat.
4. Font is **Nunito** everywhere. Body text is 16sp minimum; 12sp only for short labels.
5. UI copy is Indonesian, sentence case, no ALL CAPS — except acronyms (NFC, GPS, AI, ID).
6. Layouts must adapt: no fixed widths for text containers, works from 360dp to 412dp wide,
   long item names must wrap (not overflow), empty lists must show an empty state.
7. Every tappable element has default + pressed states and a 48dp minimum touch target.
8. Required fields are unmarked; optional fields end with "(opsional)".
9. Do not change business logic, ViewModels, repositories, or Firestore code when doing UI work.

## 2. Color tokens

| token | hex | use |
|---|---|---|
| `background` | #170E1A | screen background, status bar, nav bar |
| `surface` | #251829 | cards, inputs, bottom nav pill, sheets |
| `border` | #3A2940 | 1dp card/input border, dividers, icon circles |
| `text` | #F7EEF8 | primary text, icons on dark |
| `text_secondary` | #BFAFC4 | secondary text, inactive nav items, helper text |
| `primary` | #F472B6 | links, text buttons, active nav, focused input stroke, outline button |
| `glossy_top` | #F25BB0 | glossy gradient start |
| `glossy_mid` | #D81B7A | glossy gradient middle (55%) |
| `glossy_bottom` | #9E0F57 | glossy gradient end |
| `pressed_bottom` | #8A0C4C | pressed glossy gradient end |
| `error_border` | #EF4444 | input error stroke |
| `white` | #FFFFFF | text on glossy buttons, highlights |

Status chips (text color on tint background):

| status | Firestore value | label (ID) | text | tint |
|---|---|---|---|---|
| active | `ACTIVE` | Aktif | #93C5FD | #1E2A4A |
| matched | `MATCHED` | Ada kandidat | #FCD34D | #3A2A10 |
| claimed | `CLAIMED` | Diklaim | #C4B5FD | #2E1F4A |
| returned | `RETURNED` | Returned | #86EFAC | #12301F |
| error | — | Gagal / Ditolak | #FCA5A5 | #3B1414 |

Report type badges (Hilang / Temuan) reuse chips: Hilang = error colors, Temuan = active colors.

## 3. Typography (Nunito)

Add `res/font/nunito_regular`, `nunito_semibold`, `nunito_bold`, `nunito_extrabold`
(Google Fonts, OFL) and a `res/font/nunito.xml` font family.

| style | size / line height | weight | use |
|---|---|---|---|
| Display | 32 / 40sp | ExtraBold | splash, onboarding |
| Headline | 24 / 32sp | ExtraBold | screen greeting, big titles |
| Title | 20 / 28sp | Bold | section titles, top bar title |
| TitleSmall | 16 / 24sp | Bold | card titles, item names |
| Body | 16 / 24sp | Regular | body, inputs, descriptions |
| BodySmall | 14 / 20sp | Regular | location, time, helper text |
| Button | 16 / 24sp | ExtraBold | button labels |
| Label | 12 / 16sp | SemiBold | chips, nav labels, input labels |

Create these as `TextAppearance.ReFind.*` styles. `textAllCaps=false` on all buttons.

## 4. Spacing and shape

- 8dp grid. Screen side margin 16dp. Section gap 24dp. Card padding 16dp.
- Radius: cards 16dp, inputs 12dp, icon/photo thumbnails 12dp, buttons and chips = pill.
- No drop shadows on the dark background, except the magenta glow on glossy elements.

## 5. Components

### 5.1 Primary button (glossy) — ONE per screen
- Height 52dp, full width, pill.
- Default: vertical gradient `glossy_top` -> `glossy_mid` (55%) -> `glossy_bottom`;
  white highlight ellipse over the top 45% (white 50% -> 0% alpha); soft magenta glow
  (8dp blur, `glossy_top` ~35%). Label white, Button style.
- Pressed: gradient `glossy_mid` -> `pressed_bottom`, highlight 25%, no glow, looks pushed in.
- XML: `selector` with two `layer-list` items (gradient shape + highlight shape).
  Glow can be approximated with a semi-transparent outer layer or elevation + `outlineSpotShadowColor`
  (API 28+); acceptable to omit glow below API 28.

### 5.2 Secondary button
Pill, transparent fill, 1.5dp stroke `primary`, label `primary`. Pressed: fill `primary` at 12%.

### 5.3 Text button
Label `primary`, no background, min height 48dp. Used for "Lewati", "Ubah lokasi", "Lihat semua".

### 5.4 Input
Height 56dp, fill `surface`, radius 12dp, label above in Label style.
- default: stroke `border` 1dp
- focused: stroke `primary` 1.5dp
- error: stroke `error_border` 1.5dp + error icon at the end + helper text in #FCA5A5
  starting with the same icon.

### 5.5 Card
Fill `surface`, stroke `border` 1dp, radius 16dp, padding 16dp.
Compact report card: 56dp thumbnail (radius 12dp, `border` fill + category icon if no photo),
title (TitleSmall), meta "Lokasi · waktu" (BodySmall, `text_secondary`), status chip.

### 5.6 Status chip (subtle bubble)
Pill, height 32dp (touch area 48dp if tappable), icon 16dp + label (Label style).
Fill = vertical gradient from a slightly lighter tint (top) to the tint (bottom), thin white
highlight over top 40% (white 18% -> 0%), 1dp inner stroke in the status text color at 30%.
No glow, no shadow. Width wraps content (never fixed width).

### 5.7 Quick action tile (Dashboard)
Card style, 2 columns, icon in a 40dp circle filled `border`, title (TitleSmall), caption
(BodySmall). Tiles: Lapor hilang, Lapor temuan, Barang saya, Peta temuan.

### 5.8 Bottom navigation — floating pill
- Pill 380 x 88dp (or match_parent minus 16dp margins), 16dp above screen bottom,
  radius 44dp, fill `surface`, stroke `border` 1dp. Content scrolls behind it, so screens need
  ~120dp bottom padding.
- Items: **Beranda, Laporan, Scan (center), Notifikasi, Profil**. Map is NOT a tab anymore:
  `MapsFragment` is opened from the Dashboard tile "Peta temuan".
- Scan: raised 64dp glossy circle (same recipe as 5.1, radial highlight) with a white
  contactless/NFC icon 28dp, label "Scan" under it. Opens `NfcScanActivity`.
- Active item: icon + label `primary`, a 64x32dp pill behind the icon filled `primary` at 22%,
  icon gets a magenta glow. Inactive: `text_secondary`.
- Notifikasi shows a small `primary` dot badge when there are unread notifications.

### 5.9 Top bar
No colored app bar. Back arrow (24dp, `text`) + Title, on `background`. 56dp tall.

## 6. Screens

Reference PNGs are in `docs/figma/`. Screens marked "code only" have no Figma frame: build
them from the components above and the patterns of the designed screens.

| screen | layout / class | Figma reference | notes |
|---|---|---|---|
| Dashboard | `fragment_dashboard.xml` | `docs/figma/dashboard.png` | greeting "Halo, {nama}", candidate highlight card with the glossy "Lihat kandidat", quick action tiles, "Laporan aktif" list |
| Dashboard empty | same | `docs/figma/dashboard-kosong.png` | empty state card with logo, glossy "Lapor barang hilang", secondary "Lapor temuan", NFC tip card |
| Form laporan hilang | `activity_report_form.xml` | `docs/figma/form-laporan-hilang.png` | photo optional (camera + gallery), name, category chips, warna (opsional), deskripsi (opsional), waktu, lokasi row; sticky glossy "Kirim laporan" |
| Form laporan error | same | `docs/figma/form-laporan-hilang-error.png` | error state on Nama barang and Kategori |
| Form laporan temuan | same | `docs/figma/form-laporan-temuan.png` | starts with "Barang punya stiker NFC?" (yes -> NFC scan); photo recommended; adds verification question + answer |
| Detail kandidat | `activity_report_detail.xml` | `docs/figma/detail-kandidat.png` | match score card (big % + reason chips), photos side by side, map with 2 pins + distance, finder row without personal data, note about verification, outline "Bukan milikku" + glossy "Ini barangku" |
| Detail kandidat tanpa foto | same | `docs/figma/detail-kandidat-tanpa-foto.png` | finder photo replaced by category icon + "Penemu tidak menyertakan foto"; reasons from text + location only. Score is lower (72%) than with photo (87%) |
| Pilih lokasi | `activity_location_picker.xml` | `docs/figma/pilih-lokasi.png` | full map, pin default from GPS, draggable; for Lost ask "Apakah barang hilang di lokasi ini?"; permission denied -> pin at ITS (-7.2819, 112.7951) |
| Scan NFC | `activity_nfc_scan.xml` | `docs/figma/scan-nfc.png` | states: ready (pulsing circle + "Dekatkan HP ke stiker"), success (owner data + "Lanjut"), failed (retry, max 3, then "Buat laporan temuan") |
| Klaim | `activity_claim.xml` | `docs/figma/klaim-verifikasi.png` | question from finder, answer input, "Sisa percobaan: n", states waiting / wrong / rejected |
| Serah terima | in `activity_claim.xml` / detail | `docs/figma/serah-terima-fingerprint.png` | item summary, fingerprint prompt, fallback PIN, success -> chip Returned |
| Login / Register | `activity_login.xml`, `activity_register.xml` | `docs/figma/login.png`, `docs/figma/register.png` | vertical logo, inputs, glossy "Masuk" / "Daftar akun" |
| Laporan, Notifikasi, Profil, Barang saya | fragments / activities | `docs/figma/laporan-pencarian.png`, `docs/figma/notifikasi.png`, `docs/figma/profil.png`, `docs/figma/barang-saya-nfc.png` | list of compact cards, search bar in Laporan, empty state for each |
| Splash | `activity_splash.xml` | code only | vertical logo on `background` |

Design system overview: `docs/figma/gsm.png`. Component sheet: `docs/figma/komponen-mobile.png`.
Responsive form component variants (inputs, chips, pressed states at 360-412dp): `docs/figma/varian-formulir-responsif.png`.
All PNGs are exported at 1x (412dp wide = 412px). Measure sizes in dp directly from them.

## 7. Motion

| type | duration | easing | examples |
|---|---|---|---|
| press feedback | 100ms | ease out | buttons, tiles, cards |
| small state change | 200ms | ease in-out | active nav item, chip change, input focus |
| enter / exit | 250ms | ease out in, ease in out | toast/banner, bottom sheet, dialog |
| screen transition | 300ms | slide / fade | open detail, back |

Max 400ms. Only progress indicators may loop (loading, waiting for NFC scan, matching).
Key moments: incoming match banner slides down from the top and auto-hides after 4s;
NFC ready state pulses; "Mencocokkan dengan laporan lain…" loading after submitting a report;
fingerprint icon pulses then turns into a check.

## 8. Sensors shown in UI

GPS (location pin), **camera** (photo in report form — must open the camera, not only the
gallery), NFC (register/scan tag), fingerprint (handover). README must list 4 sensors.
