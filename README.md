# Glom

Formerly Luma (renamed in v10.0); the GitHub repo and the
`Luma.apk.b64` update filename keep their old names so installed
apps keep updating.

Liquid-glass study, schedule and homework-reminder Android app by
Mohamed Alaa (Kafka505) — "This app made by le Mohamed Alaa for the
love of le 67 boii". Native Java WebView shell (`src/`) + offline
HTML/CSS/JS UI (`assets/index.html`). Package `com.kafka505.app`,
current version 36.0 (versionCode 36), min SDK 24, target SDK 34.
Arabic/English, light/dark, six UI modes (Liquid Glass, Theme You,
Space, Aurora, Mono, Sunset), profile picture, custom in-app date/time pickers, and no
preloaded content — the user enters everything from scratch.

## Where things are in this repo

- `AndroidManifest.xml`, `build.sh` — app manifest and build script.
- `src/com/kafka505/app/` — Java sources (MainActivity,
  ReminderReceiver, BootReceiver, ApkProvider).
- `assets/index.html` — the whole UI (HTML/CSS/JS, offline).
- `res/` — Android resources (launcher icon XML, file paths).
  The PNG launcher icons are binary and are not in this repo; they
  are regenerable from the 1024px master (v30 glossy 3D glass G
  with gray orbit ring/dots on black; adaptive foreground is a PNG,
  also binary and not in this repo). Mohamed's update image (four-photo
  orbit composite) is in the repo as `update-image.jpg.b64`.
- `announcement.json` (repo root) — Mohamed's announcement to users
  (see v21 below). Changing this file alone sends a new message.
- `update.json`, `Luma.apk.b64`, `update-image.jpg.b64` (repo root) —
  the remote-update files. Installed Glom apps fetch `update.json`
  on launch and, if a newer versionCode is published, download and
  decode `Luma.apk.b64`, verify its SHA-256, and open the Android
  installer. A fresh install of the latest APK is already the
  newest version; updates never need to be installed one by one.

## Signing key

The signing keystore (`debug.keystore`) is intentionally NOT in
this repo and must never be committed (see `.gitignore`). It stays
private so nobody else can sign Glom updates. Building a release
that updates existing installs requires that original keystore.

Build: `PATH=~/workspace/jdk17/bin:$PATH ANDROID_HOME=~/workspace/android-sdk ./build.sh`
-> `Glom.apk`.

## Version history

### v3.0 (formerly Kafka505)
- Dock was hidden until scrolling: `.glass{position:relative}` (class) beat
  `nav{position:fixed}` (element), putting the dock in normal flow after
  `<main>`. Now `#nav` is fixed above the safe area, outside the scroller.
- "Browser tab" sizing: the shell used `setLoadWithOverviewMode(true)`
  (desktop zoom-out) and the whole body scrolled at `min-height:100vh`.
  Now overview mode is off, initial scale/text zoom are 100, zoom controls
  disabled, body is `100dvh` + `overflow:hidden`, only `<main>` scrolls,
  fluid/clamp sizing for 320-430px phones, 44px+ touch targets, 16px inputs.
- Renamed Kafka505 -> **Luma**, minimal droplet icon (adaptive + PNGs).

Tested in headless Chrome at 320x640, 360x740, 390x844, 412x915
(dock visible on every tab without scrolling, no horizontal overflow,
sheets fit, light/dark, Arabic RTL + English LTR).

That build produced `Luma.apk` versionCode 3 / 3.0.

## v4.0 — in-app updates via GitHub

Luma checks for updates automatically on every launch (toggle in
Settings → Updates, on by default) and also has a manual
"Check for updates" button there. It fetches
`https://raw.githubusercontent.com/Kafka505/Luma/main/update.json`;
if the remote `versionCode` is newer, it shows an update dialog,
downloads `Luma.apk.b64`, Base64-decodes it, verifies the SHA-256
from the manifest, and opens the Android installer (the user taps
Install; unknown-sources permission is requested if needed).
Settings also has an About section (Developed by Kafka505,
© 2026 Kafka505, build 4) and a changelog for 1.0–4.0.

A fresh install of the latest APK is already the newest version —
updates never need to be installed one by one, and the in-app
updater jumps straight to the latest version.

### Publishing a future release
1. Bump `versionCode`/`versionName` in `AndroidManifest.xml`, rebuild
   with `./build.sh` (same keystore — never change it).
2. Regenerate `update/Luma.apk.b64` (`base64 -w 76 Luma.apk`) and
   `update/update.json` (new versionCode/versionName, notes_ar/en,
   sha256 of the new APK).
3. Push those two files to the root of `Kafka505/Luma` (main).
   Installed apps will prompt Mohamed automatically on next launch.
4. ALWAYS include Mohamed's four photos in every future update
   message: animated orbit (circular photos connected by gray
   dotted lines, rotating like planets) embedded in the update and
   What's-new dialogs, plus the composite `update-image.jpg.b64`
   referenced as `image_b64_url` in update.json for older apps.
   Update text is always in Mohamed's own casual first-person
   voice, ending with his signature line. His favorite UI mode
   is Space. Dock labels are always visible under every icon.

## v5.0 — new icon, About with soul

White **L** on a completely black background with light gray dots
(adaptive icon + PNGs at all densities, in-app mark matches).
About redesigned around Mohamed's signature line, verbatim:
"This app made by le Mohamed Alaa for the love of le 67 boii".
The "Made with care in Egypt" line was removed. Published remotely
via `update.json` + `Luma.apk.b64` on `Kafka505/Luma` main, so
installed v4 apps prompt on next launch.

## v6.0 — profile picture, Theme You + Space, custom pickers, lighter
- Profile photo via Android photo picker (native bridge, downscaled to
  256px JPEG, stored locally; web file-input fallback), shown in header,
  Settings and About; change/remove; no preloaded photo.
- Three UI modes in Settings (persisted, dock fixed in all): Liquid
  Glass (default), Theme You (Material You/Pixel tonal surfaces, pill
  buttons, Material nav indicator), Space (pure black, canvas starfield
  + blurred white shooting stars, ~30fps cap, DPR cap, pauses hidden).
- Performance without flattening the design: backdrop-filter only on
  small fixed chrome (dock/sheet/toast), scrolling cards use layered
  translucent gradients; smaller/cheaper background blobs; animations
  pause when a sheet is open or the document is hidden.
- Custom in-app bottom-sheet date (calendar grid) and time (hour/minute
  grids + AM/PM) pickers; no native date/time inputs anywhere.
- "What's new in 6.0" dialog on first launch after updating, featuring
  Mohamed's image (embedded). Updater also supports optional
  `image_b64_url` in update.json for future update dialogs.

## v7.0 — update image shown in full, never cropped
- Mohamed's update image is always displayed complete: `.wnImgWrap`
  (dark dotted backdrop) + `.wnImg{width:100%;height:auto;
  max-height:54dvh;object-fit:contain}` in both the update dialog
  and the What's-new dialog. No `object-fit:cover` cropping anywhere
  for this image (profile avatars remain circular by design).
- Changelog 7.0 (Arabic + English). Published remotely via
  `update.json` + `Luma.apk.b64` + `update-image.jpg.b64` on
  `Kafka505/Luma` main, with his image in the update message as always.

## v8.0 — draggable dock, Mohamed's own voice

- Dock is movable: long-press it, drag it anywhere, release and it
  snaps to the nearest edge (bottom/top/left/right, vertical pill on
  the sides). Position persists; Settings has a reset-to-bottom
  option. Normal taps still navigate.
- All update / What's-new / changelog text is written in Mohamed's
  own casual first-person voice, speaking to his users — never
  AI/corporate phrasing. Always ends with his signature line.
- His update image is always shown complete and uncropped.

## v9.0 — floating pill dock (Mohamed's reference)

- Removed the v8 drag-to-edge dock completely (saved v8 dock position
  is ignored/reset on load). The dock is now a compact fully-rounded
  pill floating fixed at bottom center in the same place always
  (dark frosted glass; tonal in Theme You; black/glow in Space), with
  a lighter sliding indicator behind the active tab (icon + label on
  the active tab, icon-only on the rest). No separate side circle.
  The only dock movement is long-press scrub: hold the dock and slide
  a finger across it — the indicator follows the finger and the
  section switches live with a haptic tick per tab. Normal taps
  still work. The add FAB is back to its pre-v9 spot above the dock
  on Schedule/Homework only.
- Update / What's-new text stays in Mohamed's own voice, his image
  always shown complete, signature line verbatim.

## v10.0 — renamed to Glom, G icon, dock labels, four-photo orbit

- Renamed Luma -> **Glom** everywhere user-facing (launcher label,
  header, About, notifications); package `com.kafka505.app` and
  repo `Kafka505/Luma` unchanged so updates keep working.
- New icon: smaller, refined white **G** on black with light gray
  dots (adaptive XML + PNGs all densities, in-app mark matches).
- Dock: every tab always shows its name under its icon (not only
  the active tab); floating pill, sliding indicator and long-press
  scrub kept, all three UI modes, RTL/LTR.
- Update + What's-new dialogs show Mohamed's four photos in a
  circle, each in a circular frame, connected by gray dotted
  lines, slowly orbiting like planets (photos stay upright,
  reduced-motion respected). Older apps see the same design as a
  composite image via `image_b64_url` (`update-image.jpg.b64`).
- Fresh update text in Mohamed's own voice, signature verbatim.

## v11.0 — 🪲Fixed The Icon Bug

- Icon only: the hand-drawn arc G from v10 didn't read as a G, so it
  was replaced with a realistic capital **G** — the actual glyph
  outline from Liberation Sans Bold, white on black with light gray
  dots, slightly smaller than full-bleed (adaptive-icon vector
  foreground + PNGs at all densities, in-app header mark matches).
- Update message: same four-photo orbit as v10; the text is exactly
  "🪲Fixed The Icon Bug" and nothing else.

## v12.0 — nine new features, organized on Home

- Exam countdown + study streak (activity = finished homework or a
  focus session), homework photo attach (photo picker, thumbnail,
  full view), focus stats per subject (timer subject + weekly bars),
  a real Android home-screen widget (today's homework, next class,
  next exam/streak; refreshed from the WebView on every save and
  every 30 minutes), grades tracker with per-subject trend, flashcards
  (decks, tap-to-flip study, shuffle, known/still-learning), notes per
  subject with search, backup export/import with validation +
  confirmation, and achievements with unlock toasts.
- All nine live as dashboard cards on Home (dock unchanged: 5 tabs,
  labels always visible, long-press scrub). Each can be hidden in
  Settings → Features without deleting its data.
- Update message: same four-photo orbit, text lists all the new
  stuff in Mohamed's voice, signature verbatim.

## v13.0 — backup to Settings, visual effects, subject colors

- Backup card removed from Home; backup export/import lives in
  Settings only (no feature toggle for it anymore).
- Visual effects: slide+fade transitions between sections and
  feature views, Home dashboard cards stagger in with press
  scale/ripple feedback, animated progress rings for the exam
  countdown, study streak and focus stats (plus mini rings on the
  Home cards), and an achievement-unlock celebration overlay with
  shine/scale (unlocked badges shine in the grid too).
  Reduced-motion and effects-off are respected.
- A color per subject across the whole app (schedule color wins,
  otherwise a stable palette hash): schedule, homework, exams,
  grades (tags, average, sparkline), flashcards, notes and focus
  bars all use it, in all three UI modes, RTL/LTR.
- Update message: same four-photo orbit, Mohamed's voice,
  signature verbatim.

## v14.0 — adhkar reminders + forced smoothness

- Daily adhkar notifications (AdhkarReceiver, re-armed on boot and
  after each firing): morning adhkar 06:00, the salawat verse
  (Al-Ahzab 56, in full) 12:00, evening adhkar 20:00, plus extra
  Friday salawat at 10:00 and 16:00. Times are editable and each
  reminder is individually toggleable in Settings; tapping a
  notification opens the Adhkar page (singleTop + `openAdhkar` extra
  delivered to `window.__openAdhkar`). Exact alarms when permitted
  (`USE_EXACT_ALARM` on API 33+, user-granted `SCHEDULE_EXACT_ALARM`
  on API 31-32), otherwise inexact `setAndAllowWhileIdle` fallback —
  no permission is forced and installs never break.
- Adhkar page on Home (hideable in Settings → Features): complete
  morning/evening adhkar (Ayat al-Kursi, the three Quls x3, Sayyid
  al-Istighfar, Raditu billah, Bismillah alladhi, Hasbiyallah x7,
  SubhanAllah wa bihamdih x100, La ilaha illallah wahdahu x10,
  istighfar x100, salawat x10, morning/evening variants), tap counter
  per dhikr with haptic, progress ring, per-day persistence, reset.
- Forced smoothness: native side picks the highest-refresh display
  mode at the current resolution (`preferredDisplayModeId` +
  `preferredRefreshRate`), hardware-accelerated window/WebView layer;
  dock pill animates via `translate3d` instead of `left`, Space
  starfield runs every rAF (30fps cap removed), animations stay on
  transform/opacity with will-change. Settings shows the live Hz.
- Update message: same four-photo orbit, Mohamed's voice,
  signature verbatim.

## v15.0 — no homework photo, search/calendar/star/recurring, hub squares

- Homework Photo removed completely: no attach/thumbnail/full view,
  no Home or Settings entry/toggle, stored homework photo data is
  stripped on load, and the native sized-photo bridge is gone (the
  photo picker is for the profile picture only).
- Global search from Home across homework, notes, subjects, exams
  and flashcards, grouped results, tap to navigate. Monthly
  calendar with homework/exam dots in subject colors, day detail,
  month navigation, today highlighted, recurring occurrences
  projected. Starred (important) homework pins to the top with a
  distinct badge; weekly recurring homework (choose weekdays)
  creates its next occurrence when completed, with delete-series.
  Search/calendar are Home features; star/recurring live in
  Homework; all four are hideable in Settings → Features.
- Home dashboard is now equal squares (aspect-ratio 1/1) grouped
  into hubs — Adhkar, Organize (search/calendar/widget), My
  progress (exams/grades/focus/achievements), Study tools
  (flashcards/notes) — a complete 2x2 grid with no orphan card;
  if hiding features leaves an odd hub count, the last card spans
  the full width. Hub views group the related features as chips.
  Bottom stat squares are equal too, with extra bottom padding so
  the dock never overlaps them.
- Update message: same four-photo orbit, Mohamed's voice,
  signature verbatim.


## v16.0 — data protection, never again

Mohamed briefly lost all his data updating to v15 (it came back, but
the bug was real): the old load path kept everything in one
localStorage key (`kafka505_v2`) and, if that JSON was missing or
unreadable at launch, silently replaced it with empty defaults and
pushed the empty state to the reminder/widget mirrors. v16 makes that
impossible:

- Dual rotating localStorage slots (`kafka505_v2_a`/`_b`, wrapper with
  sequence number + checksum), written alternately; load picks the
  newest valid copy, real data always beats empty defaults.
- Legacy `kafka505_v2` still written every save as a mirror, so
  v15-format data migrates in place and downgrades stay safe.
- Native mirror file in `filesDir` via the Android bridge
  (`saveDataMirror`/`readDataMirror`), atomic temp+rename writes,
  previous mirror kept, and an empty payload can never replace a real
  mirror. One automatic snapshot per day, last 7 kept, restorable
  from Settings → Data.
- Unreadable data is quarantined verbatim
  (`kafka505_v2_quarantine_<ts>_…`), never overwritten; salvage/repair
  is attempted, and a recovery scan checks every other localStorage
  key plus both native mirrors.
- No blind init `save()`: fresh/protected state persists nothing and
  pushes nothing to reminder/widget mirrors until the user sets the
  app up, imports, or changes something.
- Save failures (e.g. storage quota) toast a warning telling the user
  to export a backup — never silent.
- Prominent "import backup" button on the welcome screen.

Verified with jsdom recovery tests (31/31): v15-format data → v16
preserved and migrated to slots+mirror, corrupt newest slot recovers
from the older slot, empty localStorage restores from the native
mirror, corrupt data is quarantined and originals untouched, fresh
install persists nothing, quota failure warns, snapshot restore works.

### v16 security + account (same 16.0, before publishing)

- Organize hub text overlap fixed: hub summaries are short counts,
  summaries/feature lists clamp to 2 lines with proper line-height,
  hub chips are a wrapping grid — no overlapping text in any hub
  square or hub view (Arabic/English, 320-412px).
- Optional app lock (OFF by default, opt-in only): 4-8 digit PIN
  stored only as a salted iterated hash, set/change/remove in
  Settings, wrong-PIN shake + escalating delay, lock on open and
  after leaving the app (immediately / 1 / 5 / 15 min), biometric
  unlock via Android BiometricPrompt bridge with PIN fallback.
- Local account in Settings (no server, no sign-in): name, profile
  photo, local-account-since date, data counts, plain backup
  export/import, optional password-protected backup
  (WebCrypto AES-GCM + PBKDF2, plain import still works), and the
  automatic daily snapshots restore list.
- No chat between users (Mohamed agreed to skip it).

## v17.0 — 🪲Squashed sum bugs

Mohamed reported: delete buttons did nothing (homework, cards, …),
the focus timer flickered every second and stopped when leaving the
app, and done homework still sent its reminder. Root causes + fixes:

- **Deletes**: the WebView had no `WebChromeClient`, so Android
  silently auto-cancelled every JS `confirm()` — all confirm-gated
  deletes (homework/series, schedule, exams, grades, decks, notes,
  plus import/restore/reset) were dead buttons. `MainActivity` now
  implements `onJsConfirm`/`onJsAlert`/`onJsPrompt` with native
  dialogs (the prompt fix also un-breaks encrypted-backup passwords).
  Entity ID comparisons are string-safe throughout.
- **Done-homework reminders**: `Bridge.scheduleReminders` wrote the
  new reminder list to prefs *before* `ReminderReceiver.scheduleAll`
  read the "previous" list to cancel removed alarms — so previous ==
  new and alarms for done/deleted homework were never cancelled.
  The bridge no longer pre-writes; `scheduleAll` reads the previous
  list first, cancels alarms (and shown notifications) for anything
  removed, and uses exact alarms when permitted.
- **Timer flicker**: the 1s interval re-rendered the whole timer page
  (`innerHTML`), replaying the stagger animation every second. The
  tick now updates only the clock text, ring stroke and liquid height
  in place (250ms interval, no DOM rebuild).
- **Timer survives leaving**: timestamp-based state persisted in
  `DB.timerState` (mode/running/endAt/left/total/subject); remaining
  time derives from the wall clock, a native alarm
  (`scheduleTimerAlarm`, re-armed on boot) fires the completion
  notification even if Glom is closed, and a session that finished
  while away is logged to focus stats exactly once on return.
  Pause/resume/reset persist and sync the alarm.
- Update message: same four-photo orbit; text is exactly
  "🪲Squashed sum bugs" in both languages.

## v18.0 — visual glow-up (16 effects)

Mohamed approved all 16 suggested visual/UI effects. All are
transform/opacity only, rAF-throttled, pause when hidden, and respect
the effects setting (off/subtle/full) + prefers-reduced-motion.
v16 data protections and v17 bug fixes untouched.

1. Glass shine follows the finger on cards/dock (pointer-tracked
   radial highlight, one reusable node per card).
2. Magnetic dock: icon near the finger scales up and pulls toward
   the touch, neighbors shift; labels always visible, long-press
   scrub + taps intact.
3. Background parallax from device tilt (`deviceorientation`, no
   permission prompt) with pointer-parallax fallback; lerped.
4. Liquid/morph section transitions (slide + scale + slight
   rotateX, springy staggered cards).
5. Count-up numbers on Home stats, progress %, streak and exam
   countdown (ends exactly on the real value).
6. Press ripple wave in the subject color on cards/homework rows.
7. Floating focus pill while the timer runs outside the Timer
   section; tap returns to the timer. Updated in place per tick.
8. Bigger celebrations: star/confetti burst + confetti rain on
   achievement unlock and when all of today's homework is done.
9. Animated dock icons on tap (home bounce, schedule flip, book
   rotateY, timer hand spins, settings sliders shift).
10. Colored shadows: card/homework/hub shadows tinted by subject
    (or hub) color via `--sc`.
11. Breathing background: slow color glow pulse in all modes
    (Space stays black-dominant).
12. Swipe homework: right = done (again = undo), left = delete
    behind the existing confirm dialog; elastic rubber-band,
    direction-locked so vertical scrolling is never hijacked.
13. Long-press a card: it lifts/scales above a dimmed blurred
    scrim; release drops it; the tap is suppressed.
14. Liquid progress bars: animated wave crest + sheen inside
    `.bar i` / `.barFill` / update progress.
15. Space: brighter twinkling stars with sparkle crosses on bright
    stars, occasional bigger shooting star.
16. Animated greeting on Home: time-of-day greeting, name assembles
    letter by letter (word by word for Arabic so joining stays
    intact), plays once per session.

Update message: same four-photo orbit, Mohamed's casual first-person
voice (Arabic + English), signature line in What's-new.

## v19.0 — performance pass (dock lag + heavy Settings)

Mohamed sent a screen recording: dragging/scrubbing the dock hung, and
Settings scrolled with difficulty; card glow was fine on Home but heavy
in Settings. Root causes + fixes (Home stays lively):

- `render()` rebuilt **all five pages** on every navigation (Settings
  alone is a huge template), so each dock-scrub tab crossing paid for
  every page; stale hidden pages also ghosted through transitions.
  Now only the active page renders and inactive pages are emptied.
- Card shine/ripple/long-press lift are **Home only** (Mohamed's
  instruction); colored glow shadows scoped to Home; Settings cards
  get plain shadows, no glass-sheen layer, and
  `content-visibility:auto` so offscreen cards skip rendering.
- Dock scrub + magnetic: geometry (button centers/widths) cached on
  press, pointermove coalesced through rAF, transform-only; the SVG
  `transition:transform` that fought the magnet is gone; dock/pill
  backdrop blur reduced. Live section switching kept, but page/stagger
  entrance animations are disabled while scrubbing.
- Transitions: killed the double page animation (`pageIn` + morph),
  stagger only on section entry (not every render/scroll), count-ups
  only on entry, scroll position resets before render.
- Focus pill: content bottom padding grows while the pill is shown
  (`body.pill-on`), so buttons (Export backup, Add homework, schedule
  rows) always scroll clear of it; pill blur reduced.
- Background: breathing/blobs/liquid bars/badge shine pause while
  scrolling and in Settings; parallax is mouse-pointer/tilt only and
  pauses while scrolling/scrubbing; Space starfield capped at 30fps,
  DPR 1.25, 80 stars, no `shadowBlur` (wide faint stroke instead),
  skips redraws while scrolling. Blanket `will-change` removed.

Update message: same four-photo orbit, Mohamed's casual first-person
voice (Arabic + English), signature line in What's-new.

## v20.0 — long-press lift fix + greeting redesign

Mohamed's video showed the whole screen blurring on long-press,
including the card itself, plus Android's text-selection menu
(Copy/Share/Select all) popping up. Root cause: the lifted card's
z-index was trapped inside the page stacking context, so it painted
under the blurred scrim. Now a fixed clone of the card sits above the
blurred+dimmed scrim (z 71 > 70), sharp and scaled up, while the
original stays in flow (invisible) so layout never jumps; release /
Esc drops it back smoothly. Cards/hub squares have
`-webkit-user-select:none` + `-webkit-touch-callout:none` and
contextmenu is suppressed on them, so no selection menu; inputs keep
selection. Glow stays Home-only (v19 rule).

Greeting redesigned like Mohamed's screenshot: small line icon
(sunrise / sun-behind-cloud / sunset / moon by time of day) +
medium gray greeting ("Good Afternoon" / Arabic equivalents) on one
line, then the user's name HUGE bold below it. The name comes from
Settings (whatever the user typed), letter-assemble animation kept
subtle, once per session. Header sub-line is now just the date.

Update message: same four-photo orbit, Mohamed's casual first-person
voice (Arabic + English), signature line in What's-new.


## v21.0 — announcements from Mohamed (no update needed per message)

Mohamed can send a message to everyone using Glom without shipping an
app update. `announcement.json` at the repo root carries
`{id, title_ar, title_en, body_ar, body_en}`; `{name}` in the text is
replaced with the user's Settings name, and the ar/en text follows the
app language. The app checks the file on launch and roughly every
6 hours in the background (inexact alarm, re-armed on boot). A new
unseen `id` posts ONE native notification (personalized); tapping it
opens Glom to the in-app announcement dialog (four-photo orbit
header). The dialog also shows on opening the app. Dismissing it
marks that `id` seen forever — it never re-notifies or re-shows.
Launch order is What's-new (on upgrade) -> announcement -> update
check, so dialogs never stomp each other.

### Sending a future announcement
Edit only `announcement.json` at the repo root: give it a NEW unique
`id` (e.g. `2026-12-20-hello`) and the ar/en title/body (use `{name}`
for the user's name), then push that one file to `Kafka505/Luma`
main. Users on 21.0+ get the notification within ~6 hours (or the
dialog on next launch). Same `id` = never shown twice, so always
bump the `id` for a new message. First announcement shipped with
21.0: id `2026-12-12-glom20` (Mohamed's Glom 20 message, verbatim).


## v22.0 — announcement delivery fix

v21 only checked for announcements on a fresh page load, so a message
sent while Glom sat open/in the background never appeared when Mohamed
returned from recents. v22 re-checks on every app resume
(`MainActivity.onResume` -> `__resumeAnnouncementCheck`, plus
visibility/focus in JS, throttled), marks an announcement seen only
after its dialog is actually shown and dismissed (button or backdrop
tap; a notification alone never marks it seen), and adds a manual
"Messages from Mohamed / رسايل من محمد" button in Settings -> Updates
that fetches and shows the latest announcement anytime, even if
already seen (`fetchLatestAnnouncement` bridge; never marks seen or
notifies by itself).

## v23.0 — Squashed sum bugs 🐛

Full line-by-line audit fix release, no feature or design changes.
Update message text is exactly "Squashed sum bugs 🐛" in both
languages, with the same four-photo orbit.

- Import/load hardening: imported or stored data is sanitized in
  `normalizeV12` (settings types, start tab, name/avatar, accent,
  numeric clamps, entity ids made onclick-safe and unique, malformed
  schedule/homework/deck/grade items repaired instead of crashing
  every launch). Avatar/subject/snapshot escaping fixed.
- Quarantine copies are deterministic per source and capped at 3
  instead of growing a new copy on every launch; recovery scan skips
  quarantine keys. Reset clears quarantine keys.
- `save()` returns success; "saved" toasts no longer overwrite the
  save-failure warning. Reminder scheduling is guarded and uses
  collision-free sequential alarm ids.
- Update/announcement dialogs queue behind any open sheet instead of
  stomping unsaved edits; queued announcements flush after What's-new
  and after PIN unlock; announcement fetch has a timeout; update
  result parsing and missing-bridge paths fail gracefully.
- Recurring homework: next occurrence is computed from today when
  overdue (no past-dated chain), un-completing removes the spawned
  next occurrence, and hiding the feature no longer breaks a series.
- Time picker: midnight (00:xx) stays midnight and minute rounding
  carries into the hour. Calendar selection follows the shown month.
- Timer: import re-syncs/cancels the native timer alarm; focus/break
  durations are clamped. Home progress ring gradient now renders.
  Changelog Glom/Luma naming compares versions numerically. Welcome
  name survives language switching. Numeric ids compare string-safe.
  Encrypted backup honors the stored PBKDF2 iteration count. PIN
  lockout attempts persist across restarts.
- Native: WebView navigation is locked to the bundled page so the
  Android bridge is never exposed to external pages; profile photo
  decodes with sampling (no OOM crash); download/import sizes are
  capped; update SHA-256 is required and the APK URL must be https;
  mirror writes rename without delete-first; intent delivery waits
  for page load; WebView destroyed in onDestroy; configChanges
  covers density/fontScale/locale; timezone/time changes re-arm
  alarms; reminder scheduling is per-item guarded; announcement
  periodic check no longer resets its 6h clock on every app open and
  fits the goAsync window; adhkar defaults do not arm before first
  configuration; ApkProvider serves only Glom-update.apk.
- build.sh refuses to mint a new signing key if debug.keystore is
  missing (a new key would break in-app updates for everyone).


## v30.0 — Le major update boi 😂🫱🦶

Mohamed's dictated update message, verbatim and unified for Arabic
and English (notes_ar == notes_en == in-app What's-new):
"Le major update boi 😂🫱🦶". Four-photo orbit header unchanged.

- The existing glass design upgraded in place (no separate mode):
  deeper layered gradients, edge light, inner accent glow.
- New live backgrounds: bubbles, waves, touch-following glow;
  aurora ribbons. New modes Aurora / Mono / Sunset; Space gained a
  faint nebula, Liquid Glass and Theme You refined.
- Colors from your photo: manual only, a Settings button extracts
  accent + accent2 from the profile photo (never automatic);
  picking a swatch/custom color clears the photo accent2.
- Home Bento: hero card (greeting, huge name, today's-progress
  ring, streak/next-class/homework chips), asymmetric hub grid,
  bento stat tiles.
- Dock: improved floating capsule, center + quick-add button sized
  to fit (homework/class/note/deck/exam/grade), labels always
  visible, scrub grabs after ~100ms of touch (was 320ms) and
  moving early never cancels it; FAB retired. Dock styles:
  capsule/compact/wide.
- New icon: glossy 3D liquid-glass G (gradient + highlight + rim
  light) on black with gray orbit ring/dots, all densities +
  adaptive foreground PNG; in-app mark matches.
- Splash screen: G forms from converging dots/stars, fades out,
  pointer-events none, never blocks start or the PIN lock.
- Morphier page transitions, animation-speed setting
  (calm/normal/fast), haptics + soft sounds toggles.
- Customization studio in Settings (mode, accent/photo colors,
  background effect, glass, corners, animation speed, dock style,
  haptics, sounds, font, density), Settings search, friendlier
  section order (account, studio, personal, features, adhkar,
  security, updates, about, data).
- Timer: immersive hero (bigger ring/clock, mode chips).
  Schedule: today timeline with now marker + weekly list.
- Data: schema backward compatible; new settings normalized
  defensively (bogus mode/bg/speed/dock/accent2 repaired). v16
  protections untouched. Verified headlessly (jsdom, 59 checks):
  v23-format data loads/migrates intact, all tabs/features/modes
  render, scrub timing, settings search, photo-color extraction,
  fresh install persists nothing.
- Bug found & fixed while working: stray orphan CSS declarations
  left in the v9 dock block (invalid, silently dropped by the
  browser) removed.


## v33.0 — Squashed sum bugs 🐛

- Splash redone frame-by-frame from Mohamed's video: solid white G
  still on pure black, then it suddenly glows, the fill fades leaving
  a hollow white outline with the app showing inside the letter, and
  the outline (with a matching SVG mask hole in the black veil) keeps
  enlarging past the screen edges so the app is revealed from inside
  the G. ~1.9s, every cold open, tap to skip, PIN above it.
- Glass intensity fixed: it only set --blur before, and the dock
  hardcoded its own blur, so the slider did nothing visible (worst on
  Space, whose .glass rule also out-specified the intensity rules).
  Now --glassK drives sheen, border light, glow and card opacity and
  --blur drives dock/sheet backdrop blur; 0 is flat with no blur,
  max is strong glass. Slider applies live while dragging.
- Dock style setting removed completely (old saved value deleted on
  load); one dock only, rounder (fully pill-shaped), five equal slots.
- Faster: applySettings cached (skipped when nothing changed),
  native reminder/widget syncs coalesced after saves, cheaper blob
  blur, grain without mix-blend, decorative loops pause while
  scrolling/in Settings, fewer stars, debounced settings search.
  Headless: 200 tab renders 207ms -> 112ms, 100 saves 26ms -> 8ms.
- Update message: "Squashed sum bugs 🐛", same four-photo orbit.

## v32.0 — Squashed sum bugs 🐛

- Dock redesigned premium with five exactly-equal slots (Home,
  Schedule, center +, Timer, Settings); Homework slot removed since
  the + quick-add covers it (homework view still opens from Home/+,
  and the + highlights while it's open). 100ms scrub kept.
- Settings reorganized into grouped entries with sub-pages:
  Customization (glass, font, colors, background, dock, motion),
  Theme (interface modes + appearance), account, features, adhkar,
  backup & security, about & updates. Search filters across groups
  and is no longer sticky (it overlapped content while scrolling).
- Automatic saved copies show only the latest copy, renewing daily.
- New opening animation on every cold start: solid white G on pure
  black morphs into an expanding outline (Mohamed's music-app
  reference), tap to skip, PIN lock stays above it, black native
  window background so there's no white flash.
- Faster: settings main page renders a light entry list instead of
  every card (479 -> ~171 DOM nodes headless), dock buttons are no
  longer rebuilt on every render, avatar DOM cached, cheaper blob
  blur, off-screen cards skip rendering via content-visibility.
- Update message: "Squashed sum bugs 🐛", same four-photo orbit.

## v31.0 — Squashed sum bugs 🐛

Visual bug-fix release from Mohamed's screenshot of 30.0. Update
message text is exactly "Squashed sum bugs 🐛" in both languages,
with the same four-photo orbit.

- Dock: all six slots (Home, Schedule, Add, Homework, Timer,
  Settings) are exactly equal width — the active tab was flex:1.12
  and the center + was flex:.78, and the indicator was a full-height
  circle. Now flex:1 1 0 for every slot, indicator is a subtle
  rounded rect inset inside its slot, the + ball is 34px (icon-row
  size), and a fixed icon row puts every label on the same baseline.
  100ms scrub grab unchanged and re-tested.
- Home: hub grid is a balanced 2-column layout (the full-width lead
  card orphaned Study tools); paired cards equal height, summaries
  clamp to 3 lines instead of truncating early, stat tiles equal,
  hero fully visible under the header with a calmer name size,
  corner radius toned down, and bottom padding clears the dock.
- Verified headlessly in Chrome at 412x915 with Mohamed-like data:
  dock slots 63.7px each on all five tabs, labels aligned, hubs
  185px wide with equal row heights, stats equal, hero below header,
  no horizontal overflow, scrub inactive at 50ms / active by 160ms,
  existing data preserved. No feature or data changes.


## v34.0 — Squashed sum bugs 🐛

Dock redesigned to Mohamed's Google Clock reference video (measured:
360x58dp floating pill, 25dp side margins, 10dp bottom, #2c2c2c
surface, #4b4b4b selected pill inset 3dp, 24dp icons, 11sp labels),
adapted to Glom's five slots (Home, Schedule, +, Timer, Settings; the
+ is now a uniform slot, no ball). Selection pill slides in 300ms;
100ms scrub-grab kept. Opening G refined to his earlier video: small
(~80px) solid white G dead-center, still, sudden glow, hollow thin
outline accelerating huge (~0.5s morph, 1.4s total), app revealed
from inside the letter. Nothing else changed.

## v35.0 — Squashed sum bugs 🐛

Mohamed: the v34 dock was way too small and fixed gray. Dock size
restored to the original v32/v33 dimensions (428px max / 100vw-22,
min-height 72, padding 7, bottom 14, 40px icon row, 10.5px labels;
390x76 measured at 412px wide, five slots 74.8px each, labels on one
baseline). Five equal slots, sliding pill, 100ms scrub and uniform
+ slot kept from v34. Dock/pill/icon/label colors now follow the
active theme via --bg/--accent/--accent2/--text/--muted/--border,
--glassK and --blur, with per-mode tints (Space black+accent, Aurora
teal/blue, Sunset orange/pink, Theme You tonal accent, Mono neutral,
light themes light) instead of fixed #2c2c2c/#4b4b4b. Verified
headlessly in Space/Liquid Glass/Aurora/Sunset/Theme You/Mono and
light: themed dock, readable labels, slide + scrub working, zero
page errors, seeded data preserved. Nothing else changed.
Update message: "Squashed sum bugs 🐛", same four-photo orbit.

## v36.0 — Squashed sum bugs 🐛 (performance)

Mohamed: dock is beautiful but the app is very slow — make it fast
like before (or rewrite in Rust with the same look). No Rust rewrite:
it would break the in-app update path, data and native features.
Instead profiled headlessly (412x915, 4x CPU throttle, software GL):
scroll ~19fps, idle ~19fps. A/B tests isolated the causes: removing
backdrop-filter alone took scroll to ~44fps; removing the animated
background layers to ~39fps. Root causes: dock backdrop-blur
re-blurring scrolling content every frame, three huge filter-blurred
blobs drifting forever, full-screen grain/breathe/aurora-blur layers,
background-position bubble animation (full repaint), pill width
transition (layout), giant card shadows, and an explicit hardware
layer on the WebView forcing one giant texture.

Fixes, same look (screenshot pixel diff vs v35: home 1.5, settings
0.8, aurora ~5 of 255, mostly random stars/blob phase): dock/focus
pill glass is now a near-opaque theme gradient with no backdrop
blur (it was already 74-94% opaque, so the blur was barely visible);
sheets/toast keep capped blur; blobs use soft centered radial
gradients with no filter; grain dropped; breathe is opacity-only;
aurora band unblurred; bubbles move by transform; finger-glow and
breathe layers leave compositing while scrolling and return at
rest; smaller shadow blur; no box-shadow transitions; pill slides
by transform only; content-visibility only on Settings/homework
lists; starfield 24fps at DPR 1.0 and paused under sheets; parallax
and magnetic dock update less; WebView hardware layer removed.
Glass intensity still drives sheen/border/glow/tint (verified
0 vs max), dock size/colors and splash G unchanged, data untouched.

After (same harness): idle 61fps, scroll ~31fps under 4x throttle +
software rendering (real GPU compositing on the phone is far ahead
of swiftshader), backdrop-filter elements on Home 6 -> 4 (hidden
sheets/toast only), filter-blur elements 3 -> 0, zero page errors,
all tabs render, scrub/slide work, seeded data preserved.
Update message: "Squashed sum bugs 🐛", same four-photo orbit.
