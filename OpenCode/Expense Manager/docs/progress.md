# Progress

Live checklist for the build. A session is "done" only when its acceptance test passes
**and** the row here is updated in the same commit.

Legend: `[ ]` not started · `[~]` in progress · `[x]` done · `[!]` blocked

## Status

| Session | Scope | Deliverable | Status |
|---------|-------|-------------|--------|
| S1 | Foundation | Repo, docs, decisions log, API contract, first commit | [x] |
| S2 | Empty app | Gradle project builds, Compose screen runs on emulator | [x] |
| S3 | Design system | Colour/type/spacing tokens + 4 shared components with previews | [x] |
| S4 | Data seam | `TransactionRepository` + fake data + money/date formatters, totals tested | [x] |
| S5 | Login | Layout, validation, fixed OTP `123456`, navigation | [x] |
| S6 | Tree | All → year → month, expand/collapse, selection | [x] |
| S7 | List | Period header, circular total, rows, sorting, empty state | [x] |
| S8 | Detail | Summary card, institution row, direction toggle, notes, read-only SMS | [x] |
| S9 | SMS pipeline | Parser + 8 institution fixtures + dedup + Needs Review | [x] |
| S10 | Hardening | Back stack, a11y, READ_SMS permission + device import, APK on a real device | [x] |
| S10.5 | Persistence | Atomic local snapshot, session persistence, sign-out, Auto Backup + export | [x] |
| S11 | Backend | ASP.NET Core implementing `api-contract.md`, OTP/JWT for real | [ ] |
| S12 | Sync | HTTP repository + Room cache replacing the local one | [ ] |

Current session: **post-S10.5 feature rounds - v0.17.18** (S11 backend remains deferred)

## Toolchain baseline (verified in S2)

| Piece | Version | Note |
|---|---|---|
| AGP | 9.5.2 | Built-in Kotlin — do **not** apply `kotlin-android` |
| Gradle | 9.6.0 | Required minimum for AGP 9.5 |
| Kotlin / KGP | 2.4.21 | Pinned in root `build.gradle.kts` so Compose plugin matches |
| Compose BOM | 2026.11.01 | Compose 1.13 requires `compileSdk` 37.1+ |
| compileSdk | 37 + `compileSdkMinor = 2` | Minor API levels need the separate property |
| targetSdk / minSdk | 37 / 26 | |
| JDK | JBR 25 | `org.gradle.java.home` in `~/.gradle/gradle.properties` |
| Navigation | 2.10.2 | `navigation-compose`, argument-based period routes |
| coroutines-test | 1.11.0 | Test-only `Dispatchers.setMain` for ViewModel tests |
| AVD | `Medium_Phone_API_37.0` | Android 17 x86_64 |
| Maestro | 2.14.0 | `C:\maestro\bin`; UI flows via `tools/run-maestro.ps1`, Jenkins stage `UI tests (Maestro)` |
| Build outputs | `%LOCALAPPDATA%\Temp\opencode\em-build\<module>` | Moved off Google Drive, see below |

`./gradlew assembleDebug` from `app/` and APK install verified on the emulator.

**Why build outputs are outside the repo:** the project sits in a Drive-synced folder,
and Drive intermittently locks files under `build/`, which makes Gradle fail with
`Unable to delete directory .../test-results/...`. A machine-local init script,
`~/.gradle/init.d/local-build-dir.gradle`, redirects `buildDirectory` for this repo
only. Sources still sync; APKs land in the temp folder above. This is not committed,
so a different machine builds into `app/app/build/` as usual.

## Design system (S3)

- Tokens: `ui/theme/Color.kt`, `Type.kt`, `Dimens.kt` (`Spacing`, `Radius`, `Sizes`), `Theme.kt`.
- Components: `MoneyText`, `TreeRow`, `TransactionRow`, `InfoCard`, plus drawn line icons in `Icons.kt`.
- Every amount renders through `formatInr` (`ui/format/Money.kt`) — the only place Indian grouping exists.
- `ui/gallery/ComponentGallery.kt` was temporary: it rendered all of the above for the S3 screenshot and was deleted in S5 once the real screens landed.
- No dynamic colour on purpose (D12); palette is fixed to the mockups.

## Data seam (S4)

- `model/` holds contract-shaped domain types; `Transaction.contributionMinor` is the single
  place D01/D02 turn a direction into a signed total contribution.
- `data/TransactionRepository` is the seam (suspend methods, partial `patch`). Only
  `FakeTransactionRepository` exists; Room (S9) and HTTP (S12) slot in behind it.
- `data/Fixtures.kt` is the seed corpus: 13 months, Jun 2025 – Jun 2026, hand-authored so
  every month, year and the root reconcile with the contract.
- `ui/format/Money.kt` and `ui/format/Date.kt` own all number/date rendering ("30 Jun",
  "Tue, 30th Jun, 11:02 AM"). No screen formats these itself.

## Login (S5)

- `ui/login/LoginRules.kt` is pure validation (`mobileError`, `otpError`, sanitizers), tested
  without Compose. Indian mobiles are 10 digits starting 6–9; a pasted `+91`/`0` prefix is
  normalised rather than rejected.
- `LoginViewModel` is a two-step state machine behind mockup 1's single button: empty OTP
  sends, filled OTP verifies. `inFlight` guards repeat taps (contract §4.2), and the resend
  link counts down 30 s.
- Fixed OTP `123456` (D13). The snackbar says "Debug build — use 123456" because no SMS is
  actually sent; this is deliberate, not a placeholder left behind.
- `ui/nav/AppNavHost.kt` owns navigation. Login is popped after success (LOG-08), so BACK from
  the tree exits instead of returning to the form.
- `ui/terms/TermsScreen.kt` is an in-app placeholder (O01 answer): it states plainly that legal
  copy has not been supplied, plus the on-device data statement. Swap in real copy/URL later.
- `ui/tree/TreePlaceholder.kt` was S5 scaffolding; deleted in S6 when the real tree landed.

## Tree (S6)

- `ui/tree/TreeViewModel` loads `summary()` once and derives every row from it; the
  current year opens by default (newest year if the current one is empty, D19).
- `ui/tree/TreeLogic.kt` holds expansion as pure functions so the toggle matrix is
  unit tested: one year, the root chevron (collapse-all then expand-all), and the
  fallback rule.
- Row taps navigate (TREE-06); only the chevron expands, so opening a year never
  accidentally leaves the screen. Selection is remembered, which is why the visited
  month stays tinted after BACK — matching mockup 2's two tinted rows.
- `ui/tree/TreeScreen.kt` uses a `LazyColumn`, so long histories scroll (TREE-10).
  Toolbar icons are inert except for the snackbar (D20).
- `ui/transactions/TransactionListScreen.kt` was an S6 scaffold proving the period
  reached the list; S7 replaced it with the real screen.
- `ui/components/SystemBars.kt` switches the status bar to white icons while a blue
  app bar is on screen and restores the previous setting on the way out.

## All Transactions (S7)

- `ui/transactions/TransactionListViewModel` owns the current period, reloads both the
  total and the rows on every change, and cancels a superseded load so a slow response
  cannot overwrite a newer period (TXN-02).
- The period menu (D21) lists All Time, every year, and the months of the year being
  viewed; tapping another year switches to it in one tap, and reopening lists that
  year's months. This is the "jump to another year" behaviour requested for v1.
- `TotalRing` (TXN-03) draws the 228dp ring, the arrow badge and the total through
  `MoneyText`, so it cannot disagree with the tree or the rows.
- Rows reuse `TransactionRow` with TXN-08 ordering from the repository. Category
  badges use a drawn glyph per category (`CategoryBadge`, TXN-06) instead of a
  merchant initial; direction still has both a glyph and a text label (TXN-07).
- Rows are one `Surface` each, with rounded corners only on the first and last, which
  gives mockup 3's card without nesting a scrolling `Column` inside a `LazyColumn`.
- Empty periods show an explicit card (TXN-12); the ring shows ₹0.
- Toolbar icons are inert by D05 (snackbar). Tapping a row passes the transaction id
  to `ui/detail/TransactionInfoScreen`, which is an S8 scaffold: it loads that id and
  shows the merchant, amount and timestamp, proving TXN-09.

## Transaction Info (S8)

- `ui/detail/TransactionInfoViewModel` owns the four editable fields (D06) and soft
  delete. Amount, currency and the source SMS are deliberately absent from its update
  API, so the screen cannot drift them (INFO-06).
- `data/AppGraph` is the composition root. Every ViewModel now defaults to the same
  `TransactionRepository`, which is what makes an edit visible to the list and the tree.
  S9 swaps the fake for Room there.
- List and tree refresh on `ON_RESUME` (silently — no spinner flash), so a direction
  change or delete updates every total on the way back (INFO-04, TREE-08).
- The hero card (INFO-01) renders merchant, amount, direction arrow, category chip and
  timestamp over a gradient, with a faint drawn tower instead of stock photography.
- Institution row (INFO-02, INFO-10) shows `ICICI 870` from the masked suffix and
  "Not available" when the source had none. The switch toggles Expense ↔ Income
  (INFO-03/04); Refund and Transfer rows show their label without the switch and are
  changed in the Edit sheet (D22).
- Edit opens a modal bottom sheet with merchant, category, direction and notes. Delete
  is immediate from the overflow menu, with no confirmation dialog (D22).
- SMS is rendered as plain read-only text in a muted panel and preserves line breaks
  (INFO-06/07); there is no editable field wired to it.

## SMS pipeline (S9)

- `data/sms/SmsParser` is rule-based, one sender-alias table for the 8 institutions
  (D08), and returns `null` for OTPs, promotions, personal messages and unsupported
  senders. It never guesses a merchant or time: missing values become "Unknown
  merchant" / midnight and downgrade the row to `NEEDS_REVIEW` (SMS-05, AC-11).
- It handles the amount spellings in the corpus (`INR 499`, `Rs.85,000.00`, `₹500`),
  four date shapes including yearless `28-Jun`, time inference across New Year, masked
  card/account suffixes only, and bank references with spaces or hyphens.
- `data/sms/SmsCorpus` holds 12 financial templates and 3 noise messages (OTP, promo,
  personal). It is separate from `Fixtures` so the mockup totals stay stable; the
  corpus proves parsing and import in unit tests.
- `data/sms/SmsImporter` parses a batch, rejects non-financial traffic, and dedupes
  both within the batch and against stored rows. Identity is the normalised reference,
  or a SHA-256 fingerprint of sender + receipt instant + body when there is none
  (D23, SMS-09, AC-10).
- `TransactionRepository.addAll` is the idempotent insert. It never overwrites an
  existing row, so a re-import cannot undo a user edit (D03) and does not resurrect a
  soft-deleted transaction.
- Uncategorised transactions are imported and visible, flagged `NEEDS_REVIEW` (D24);
  they are not hidden or held back for confirmation.
- The device `READ_SMS` source, runtime permission and disclosure screen are **not**
  wired yet; they belong to S10, so the app still runs on `Fixtures` for now.

## SMS ingestion on device (S10)

- `READ_SMS` is the only dangerous permission declared. There is no `RECEIVE_SMS`:
  new messages are picked up by re-scanning the inbox whenever the tree resumes. This
  keeps the permission surface minimal while still handling incremental arrivals
  (SMS-02, SMS-10).
- `data/sms/SmsInboxReader` reads supported bank SMS from 1 January 2024 onwards
  (D09) and filters by supported sender before anything leaves the query, so OTP,
  personal and unrelated messages are never retained (SMS-04).
- Onboarding is a disclosure dialog shown immediately after login, before the system
  permission prompt (SMS-01, D25). "Not now" is remembered and leaves a persistent
  "SMS access is off" banner on the tree, whose **Enable** action asks again or opens
  system settings when Android no longer shows a rationale (D14).
- The first import containing at least one parseable transaction clears the seeded
  mockup data and records that in preferences, so a relaunch starts empty and refills
  from the inbox. A denied or empty inbox never wipes the samples (D25).
- Verified on the emulator with real inbox rows: disclosure → system permission →
  import (₹499), incremental second message (₹85,000 rent) after background/resume,
  denied-permission banner, and relaunch with both imported rows and no fixtures.
- Accessibility: icon-only actions now have content descriptions (menu, search,
  filter, back, statement, add transaction, more options); category badges announce
  their category, while the badge next to the category name stays decorative.
- Debug APK copied to `build-artifacts/expense-manager-debug.apk`; install steps and
  HyperOS permission notes are in [install.md](install.md).
- **Still open for S10 sign-off:** installing and running the full journey on the
  physical HyperOS device.
- **0.1.1 real-device fix:** Indian SMS arrive with DLT/operator prefixes
  (`AX-HDFCBK-S`, `VM-HDFCBN-S`, `AX-ICICIO-S`). The reader was cutting at the first
  hyphen, so every bank message looked like it came from `AX` or `VM` and was
  rejected. `SmsParser.resolveInstitution` now takes the longest alphabetic token as
  the header, matches aliases exactly, then falls back to containment (`HDFCBN` →
  HDFC, `ICICIO` → ICICI). Dates like `25 Nov 26` and `01Jan26`, merchants ending in
  a period, and `Sent Rs…` messages are also accepted. Verified on the emulator with
  a real `AX-HDFCBK-S` message: Swiggy ₹500 imported and the sample data was replaced.
- Version bumped to `0.1.1` (versionCode 2); the APK at
  `build-artifacts/expense-manager-debug.apk` is the updated build.
- **0.1.2:** added a real adaptive launcher icon (blue field, white wallet with a
  receipt behind it) in `drawable/ic_launcher_*` + `mipmap-anydpi-v26`, with a
  monochrome layer for Android 13 themed icons and the manifest now declaring
  `android:icon` / `android:roundIcon`. Verified in the emulator app drawer; versionCode
  is 3.
- **0.1.3:** HDFC messages date their transactions as `2026-09-01:17:57:57`. The
  generic `dd-mm-yy` parser matched `26-09-01` inside that string, turning the day into
  the year (hence 2001–2031 in the tree). ISO timestamps now parse first and the
  legacy patterns are guarded with digit boundaries. Card suffixes such as
  `Card 2205`, `CC 2205` and `A/c 1234` are now read, and an unmasked message no
  longer inherits the fixture's sample suffix. Uncategorised rows get an orange badge
  and orange subtitle in the list but keep the same totals. VersionCode is 4.
- The same build moves the inbox query and parsing onto `Dispatchers.IO` behind a
  mutex and runs exactly one scan per resume. The previous double scan could overlap
  and show “No supported bank SMS found” after a successful import (and risk an ANR
  on a full inbox).

## Persistence (S10.5)

- `data/storage/TransactionFileStorage` writes a versioned JSON snapshot to
  `filesDir/transactions.json` through a temp file + fsync + rename. The repository
  calls it after every patch, delete, import and clear, so edits, notes, categories
  and tombstones survive a process restart.
- `data/SessionStore` persists the signed-in flag in SharedPreferences; `AppNavHost`
  starts at the tree when signed in, and the login callback sets the flag.
- The snapshot is deliberately the same format the backup export uses; soft-deleted
  rows are included so a restore cannot resurrect a deletion. Room remains deferred
  behind the same `TransactionRepository` interface.
- Android Auto Backup is enabled with `backup_rules.xml` / `data_extraction_rules.xml`
  covering `transactions.json` and SharedPreferences. A reinstall on the same Google
  account can therefore restore the session and data without an export.
- The tree’s hamburger also offers **Export backup** and **Import backup** through the
  system file picker. Export writes the same JSON (including tombstones); import asks
  for confirmation, replaces all rows, marks demo data as cleared and refreshes the
  tree. The file can be saved to Google Drive from the picker.
- **Automatic linked backup:** `data/backup/DriveBackupManager` stores a persistable
  SAF URI for a user-chosen document and writes the snapshot automatically 1.5 s after
  any import, edit or delete. The menu’s **Google Drive backup** dialog can create a
  file, use an existing backup (restore + link), write now, or stop. The URI grant
  survives restarts but not uninstall; after a reinstall the file is re-linked once.
- Sign-out keeps local data because Auto Backup is best-effort and the linked file is
  user-controlled; the dialog says so.
- Verified on the emulator using the Downloads provider through the same SAF path:
  create + link wrote the file, a note edit and a delete rewrote it (tombstone present),
  and “Use an existing backup” restored three rows and updated the file. Google Drive’s
  provider uses the same contract and needs a real-device check.
- **Still pending:** a physical-device uninstall → reinstall test of Android Auto
  Backup (restore depends on the phone's Google backup state).

## Feature round (0.3.0)

- The Google Drive backup dialog opens once automatically on the first tree load, after
  the SMS disclosure; the menu entry remains. The prompt flag is stored separately and
  excluded from Auto Backup, so a reinstall prompts again to re-link.
- Merchant parsing now also reads `towards`, `Merchant:`/`Payee:` labels, `Info:`
  sections (e.g. `Info: UPI/P2M/123/SWIGGY`) and falls back to a UPI handle. Currency
  tokens are rejected as merchants. Remaining odd templates need real samples.
- Transaction Info has a visible **Edit transaction** button below the institution row;
  the overflow Edit remains. The sheet can create a category inline and selects it.
- Custom categories are stored in preferences and survive restarts/Auto Backup.
- The tree has a **Years / Categories** toggle. Category totals are all-time spending;
  tapping a category opens the existing list screen with a category filter.
- Launcher icon replaced with a single upright rupee mark (no directional wallet/coin,
  so no mirrored appearance).
- While the SMS inbox is scanned, the tree shows a linear progress row, or a centred
  “Importing your bank SMS…” card when there is no data yet.
- **0.1.4:** removed the 12-month lookback (D09). The reader now takes every supported
  bank SMS still in the inbox, sender-filtered before retention. The disclosure text
  no longer promises a one-year window. VersionCode is 5.
- **0.1.5:** the 2017–2023 rows turned out to be orphaned entries still present in the
  SMS provider even though Google Messages no longer displays them. D09 was revised to
  start at **1 January 2024**: the reader filters the provider query by date and the
  importer independently drops anything with an earlier transaction timestamp, so an
  odd message cannot slip through. VersionCode is 6.
- **0.1.6:** launcher icon changed to concept C — the white wallet and receipt with a
  gold rupee coin — still with a monochrome themed layer. VersionCode is 7.
- **0.2.0:** atomic local JSON persistence, persistent session and sign-out.
- **0.2.1:** Android Auto Backup rules for the snapshot and preferences, plus
  Export/Import backup in the tree menu. VersionCode is 9.
- **0.2.2:** automatic linked backup document (SAF/Drive): writes after every import,
  edit and delete; restore-and-link from an existing file; 1.5 s debounce. VersionCode
  is 10.
- **0.3.0:** first-run Drive-backup prompt; broader merchant extraction (`towards`,
  `Info:` sections, merchant labels, UPI handles); visible **Edit transaction** button;
  custom categories created from the edit sheet; Years/Categories home toggle with a
  filtered category list; new upright rupee launcher icon; SMS-import progress
  indicator. VersionCode is 11.
- **0.3.1:** startup repair re-parses stored rows whose merchant is still
  "Unknown merchant" from their original SMS, preserving user edits, amounts, dates and
  deletion state. VersionCode is 12.
- **0.4.0:** parser fixes for real bank wording — position-aware direction so
  "debited … X credited" stays an expense, credited-party extraction, leading
  punctuation/underscore merchants, `for` as a merchant terminator and `dispute`
  rejection; startup repair now refreshes merchant, category and direction for every
  non-edited imported row. Categories view gains an All/year/month period selector and
  the drill-down list follows it. Manual **Add transaction** screen with amount,
  merchant, category, direction and notes (entry from the tree FAB) shares the same
  repository, totals and backup path. Launcher icon replaced with the blue gradient
  "E + bars + orbit" adaptive mark. VersionCode is 13.
- **0.5.0:** login removed — the app opens on the tree, the session flag/sign-out are gone and
  Privacy & terms lives in the menu (D34). The bottom FAB is gone; add is the toolbar icon
  on both the tree and All Transactions. Toolbar actions now work: global **Search**
  (merchant/description/category/notes/amount/date), **Filter** (direction, category,
  inclusive date range, amount range, needs-review) with a "Filtered · N" banner, and a
  copy/export menu that copies the visible rows as TSV or saves exactly those rows as
  **Excel** (`.xlsx`) or **PDF** through the system picker. VersionCode is 14.
- **0.6.0:** merchant fallbacks for the three real Unknown rows — `on <date> on
  <merchant>` (Amazon Pay), aggregator `PAY*MYNTRA` → Myntra, and credits named by
  their linked account (`Account 73222`); startup repair still refreshes non-edited
  rows. The SMS inbox is scanned **once per app opening**, not on every return to the
  tree. Transactions gain an optional **Tag** (Edit sheet, Info card, search, backup).
  New transaction gains a **Source** picker (Cash / Bank account / known imported
  accounts) and editable **date and time**, plus Tag. VersionCode is 15.
- **0.7.0:** Source is editable on Transaction Info too. Copy/Excel/PDF share ten
  columns — DATE, TIME, MONTH (Mmm YYYY), MERCHANT, AMOUNT, SOURCE, EXPENSE (Yes/No),
  CATEGORY, TAGS, NOTE. Home totals on the Years and Categories tabs are whole rupees
  without the rupee symbol. The stray `(D10)` reference was removed from the first
  Terms paragraph. VersionCode is 16.
- **0.8.0:** modern UI refresh (indigo palette, new type scale, rounded gradient headers,
  card rows, roomier spacing). **Years → Trends** with a yearly bar chart above the tree;
  Categories gains a donut chart and legend. New **Import transactions** action for
  CSV/TSV/XLSX history: merges rows, skips duplicates, creates unknown custom
  categories, accepts dd-MM-yyyy/Excel serial dates, and is separate from backup
  restore and the SMS 2024 cutoff. VersionCode is 17.
- **0.8.1:** real-workbook import fixes — recognises PLACE/DESC and ACCOUNT headers, skips
  a hidden summary sheet, disambiguates mixed dd/MM vs MM/dd dates with the MONTH
  column, reads two-digit years, and corrects 3016-style year typos. Importing the
  2015–2025 workbook yields ~13,539 rows with only 42 zero/invalid-amount rows skipped.
  The canvas is two shades darker and the app now bundles the Manrope font. Trends
  covers up to 12 years. VersionCode is 18.
- **0.8.2:** home canvas darkened to the approved `#C6D1E2` (chosen from a three-swatch
  preview) for stronger separation from white cards. VersionCode is 19.
- **0.9.0:** visual consistency pass — canvas `#DBEAFE`; Trends/Categories and direction
  chips use the deep header blue with white text; only the selected period row (and
  Categories All) is header-blue with white icon/text; Add and Transaction Info use the
  rounded gradient header; Edit transaction is a filled header-blue button; Add's form
  is a white card; the All Transactions ring uses the header gradient; filter/edit
  sheets are white; the Period label matches the period value. VersionCode is 20.
- **0.9.1:** header/control family lightened to the approved `#60A5FA → #3B82F6`
  gradient with `#3B82F6` controls, applied to every screen that used the old navy
  palette. VersionCode is 21.
- **0.10.0:** non-blocking startup — `AppGraph` opens off the main thread, the splash/window
  uses the app canvas instead of white, and a centred loader replaces the top strip;
  the SMS scan now always shows the centred waiting card. Fresh installs start empty
  (no mockup rows). Historic imports check date-range overlap and offer **Erase and
  load file / Combine data / Keep current data**; combining also skips same-day,
  same-amount, same-merchant rows. Edit-sheet direction chips now use the same
  header-blue style as New/Filter. VersionCode is 22.
- **0.10.1:** “Erase and load file” corrected to **Replace overlapping months** — deletes
  existing transactions only inside the shared calendar-month window, loads all file
  rows, and leaves every month outside the overlap untouched. The dialog names the
  exact months being replaced. VersionCode is 23.
- **0.11.0:** historic import simplified — after choosing a file, pick the **month/year up
  to which** data should be imported. File rows after that month are ignored; existing
  rows from the file's first month through the chosen month are replaced; later months
  are untouched. The three overlap choices are gone. The chosen month becomes the saved
  **SMS import start date** (first day of the next month), so automatic SMS scans cannot
  recreate the overlap after a restart. VersionCode is 24.
- **0.12.0:** workbook alignment — the importer now reconciles a numeric `DATE` with the
  `MONTH` column (day/month swap, wrong year, or one-month offset), so the 147 conflicting
  rows land in their intended month. The workbook's 27 categories replace the seeded
  twelve with Title Case names, alphabetical picker order, hand-drawn glyphs and a stable
  colour each; `Food`/`Education` map forward to `Dining`/`Learning`. VersionCode is 25.
- **0.13.0:** direction reduced to Expense / Non Expense (legacy values migrate), refunds
  no longer affect any total, and the new Income category joins the catalogue. The
  Transaction Info timestamp includes the year. SMS scans are incremental: the last
  successful scan is saved and later launches read only the new window with a five-minute
  overlap. The old custom-category catalogue is cleared once so the picker shows only the
  built-ins. VersionCode is 26.
- **0.14.0:** the linked Google Drive file is now a live `.xlsx` mirror (all rows, no total
  row) with a **Move backup** action that copies to any folder/Drive and deletes the old
  file. Import/Export backup leave the menu; long-press the screen title for the hidden
  JSON restore. The Add control now offers **Single transaction** and **Bulk
  transactions**; Bulk appends rows from an Import-format file and asks whether to skip
  or add rows that already exist. VersionCode is 27.
- **0.14.1:** a historic re-import now removes phantom rows that the old date misparse
  left *before* the file's first month (for example a ₹490 row on 7 Jan 2015 when the
  corrected row is 1 Jul 2015). Only historic-import rows are considered; manual and SMS
  rows are untouched. VersionCode is 28.
- **0.15.0:** statement reconciliation for HDFC. Choose a duration, select one or more
  savings/card PDFs, and the app parses them with PdfBox, matches per account last 4
  (reference, amount, date, merchant), and produces one combined ten-column Excel of
  mismatched rows with `CATEGORY = Uncategorized`. Matched rows are untouched; card
  payments and own-account transfers are marked Non Expense with a note. VersionCode is 29.
- **0.15.1:** card payments now match an existing Non Expense row with the same amount
  within two days, instead of always being exported as mismatches. SMS parsing also
  captures “card ending 2205” as the account suffix and accepts `01/JAN/2026`-style
  dates. VersionCode is 30.
- **0.15.2:** one-time repair on first launch re-parses non-edited SMS rows and copies
  the account suffix and parsed timestamp, so older rows now show `HDFC 2205` and the
  SMS date. Amounts, notes, categories and edits are untouched. VersionCode is 31.
- **0.15.3:** card payments now match only the same card (last 4) or a suffixless
  credit-card row. A savings-account debit for the same amount is a separate side of
  the transfer, so a missing card-side payment is correctly flagged. VersionCode is 32.
- **0.16.0:** account identity gate and statement coverage. Every bank/card row must
  map to a confirmed `bank + type + last 4`; cash/wallet stay outside reconciliation.
  Matching is blocked until unresolved rows are assigned, new statement accounts are
  confirmed, and a statement with a broken balance chain (savings) or unread
  transaction line (card) cannot export a mismatch Excel. Results show coverage and
  re-running the same statements after import confirms 100%. VersionCode is 33.
- **0.16.1:** resolve groups now list every row with checkboxes and type labels, so a
  mixed “SBI” group can be split. Menu → Accounts shows the catalogue with add, rename
  and remove; manual add needs bank, type and last 4. Card sources display as
  `HDFC Card 2205`. VersionCode is 34.
- **0.16.2:** each resolve row with a source SMS has a **Show SMS / Hide SMS** toggle,
  collapsed by default, showing the sender and full message. VersionCode is 35.
- **0.16.3:** resolve-row SMS text is expanded by default, with Hide SMS to collapse it.
  VersionCode is 36.
- **0.17.0:** SMS times are real and the reconcile batch survives a restart. A body with
  no clock time keeps the message's arrival time, the SMS card shows `Received …`, a
  one-time pass recovers the time for rows imported before that field existed, and a row
  whose source never had a clock says "Time not in source". List rows show the year when
  the list spans years. The reconciliation draft is mirrored to disk and offered back
  after process death with Resume/Discard, and matching can be re-run from the retained
  statements. VersionCode is 37.
- **0.17.1:** the time on Transaction Info matches its own SMS card. `timeMissing` only
  means the body carried no clock, so the hero no longer answers "do we know the time?"
  with it: a row whose arrival was recovered shows the clock with `· time from SMS`, a
  row with no known arrival keeps the date-only "Time not in source", and `Received …`
  is printed on the SMS card only when a receipt time was actually stored. The inbox pass
  now also saves the receipt time it recovers, and runs once more (`v2`) so rows re-timed
  by 0.17.0 stop hiding a clock they carry. 236 unit tests pass. VersionCode is 38.
- **0.17.2:** the header clock is the real one. The `· time from SMS` qualifier is gone: a
  row whose body never carried a clock shows the stored receipt time-of-day plainly, and
  one with no known arrival still shows the date alone with "Time not in source". A row
  still sitting at the midnight placeholder is re-timed from the receipt on every launch
  rather than once, so imports made after an earlier repair cannot slip through, and the
  header substitutes the arrival itself if a row ever escapes that pass. 244 unit tests
  pass. VersionCode is 39.
- **0.17.3:** the completeness verdict comes before matching (F17-S01). Choosing
  statements now ends on a review step that lists every file with its parser verdict —
  `226 rows reconciled to the closing balance`, `Balance chain breaks on …`, or the reason
  it could not be read — plus a `3 of 4 statements read completely` summary and
  **Continue to matching** / **Choose files again**. Accounts found in the statements wait
  until Continue, so their dialog no longer covers the verdict. Matching is deliberately
  still allowed for an incomplete statement; only the mismatch Excel is blocked. 255 unit
  tests pass. VersionCode is 40.
- **0.17.4:** ICICI savings and ICICI credit card statements (F14, LAB-85/LAB-86). The
  statement kind now carries the bank and the product, so the reconciler, the mismatch
  row's instrument and the merchant cleaner read the kind instead of comparing against
  HDFC - an ICICI card row can no longer be resolved as a savings account. Rows are
  rebuilt from positioned words in vertical bands, because ICICI savings wraps a remark
  over several lines that sit above *and* below its date line, and ICICI card has no clock
  at all and marks a credit with `CR` to the right of the amount. Detection is bank-first,
  so an ICICI savings statement is no longer handed to the HDFC parser. Verified against
  the real PDFs before release: 1048 dated ICICI savings rows reconciled to the closing
  balance and the card's two transaction lines were read completely. SBI remains
  unsupported. 290 unit tests pass. VersionCode is 41.
- **0.17.5:** a masked SMS suffix matches the account whose last four digits it ends with
  (D87). An ICICI savings statement read completely - 1048 rows, closing balance
  reconciled - yet matched **0 of 223** January rows, and the app's own January rows
  matched nothing either: every one of them sat on `ICICI 870`, because the SMS mask
  `XX870` had been stored as the suffix while the statement prints `...4870`. The gate
  cleared because each row did resolve, to the truncated identity. Matching now tests a
  row against the account the statement names rather than resolving both to keys, so a
  two- or three-digit tail is enough, provided bank and product agree. Nothing stored is
  rewritten and no account is removed. A run where nothing at all matched now says so
  instead of reporting the rows as individually missing, and a restored draft no longer
  re-offers accounts that are already confirmed. 303 unit tests pass. VersionCode is 42.
- **0.17.6:** exports say what the app says (D88, D89). Two ICICI card rows on one account
  exported as `ICICI 8002` and `ICICI Card 8002`, and an edited row showed 4:55 PM in the
  app but `12:00 AM` in both the exported Excel and the linked backup. `SOURCE` is now the
  confirmed account's name in Excel, PDF, the clipboard and the Drive backup, with the
  instrument only as a fallback, and the source picker uses the same name so choosing an
  option can no longer rewrite a row's instrument. Duplicate detection compares a
  canonical `bank|last four` key, so re-importing the new file still recognises rows stored
  under the old label. `TIME` now comes from one shared rule with the Transaction Info
  header: a known clock, a recovered arrival, or an empty cell - never a fabricated
  `12:00 AM`. Statement rows with no time are stored as `timeMissing`. 321 unit tests
  pass. VersionCode is 43.
- **0.17.7:** the identity contract is finished (D90). An account identity is exactly four
  digits: `confirm()` rejects two, three, five and six, a legacy suffix holding more than
  four normalises to its last four, and two suffixes that normalise alike collapse into one
  account. A two- or three-digit mask from an SMS still *recognises* an account whose four
  digits end with it - the identity gate, `accountFor` and matching all share that one rule -
  but it can never *create* one: when a statement prints fewer digits, as an SBI card does
  (`XXXX XXXX XXXX XX55`), the app asks for the four and checks they end with the mask.
  Ambiguity resolves to nothing rather than a guess, and a truncated account is retired once
  no live row depends on it, never while a row would be stranded. No stored suffix is
  rewritten. 351 unit tests pass. VersionCode is 44.
- **0.17.8:** SBI savings statements (F14, LAB-87). StatementKind.SBI_SAVINGS and
  SbiSavingsParser read the account statement: the two date columns, the right-aligned
  debit/credit/balance columns and the descriptions that wrap above and below the date
  line. The transaction date is kept rather than the value date, so the PMSBY and PMJJBY
  renewals that print 30/05 with a July value date stay in May, where their SMS is. The
  completeness control now checks six things against the statement's own summary - row
  count vs the printed Dr/Cr counts, both totals, the derived opening vs Brought Forward,
  the running chain and the final balance vs Closing Balance - and a file whose summary
  cannot be read is reported incomplete rather than trusted. Detection decides SBI first,
  because the statement's own rows name ICICI and HDFC and it prints Statement of
  Account, so both other branches would otherwise be tried before it. Against the
  reference PDF: 145 rows, 54 debit, 91 credit, opening 26,424.42, closing 39,057.91, zero
  chain breaks. 372 unit tests pass. VersionCode is 45.
- **0.17.9:** SBI credit-card statements (F14, LAB-88), and the app now says which
  build it is (D92, D93). `StatementKind.SBI_CARD` and `SbiCardParser` read the card
  statement: three-word dates (`18 Feb 26`), a letter after the amount that decides the
  direction (`C`/`T` credit, `D`/`EN`/`FP`/`EMD`/`BT`/`M` debit, anything
  else unread rather than assumed), and no absolute column, because the reference
  statement's second page prints its amounts nine points right of the first page's - the
  amount is the rightmost money cell and the marker is the first word after it. A card
  statement has no balance chain, so completeness is checked against the printed ACCOUNT
  SUMMARY: every dated line read, debits against Purchases & Other Debits plus fees and
  interest, credits against Payments. Against the reference PDF: 37 rows, 36 debit and 1
  credit, 45,454.15 and 97,234.00 - both exactly the printed totals, zero unread lines.
  The number prints as `XXXX XXXX XXXX XX55`, so only two digits are known: matching
  resolves them through the D90 tail rule, refuses to choose between two cards that end in
  them, and a mismatch row stores the resolved four digits rather than `55`. The
  unsupported-layout message is now generated from `StatementKind` instead of naming HDFC
  and ICICI by hand, it names what the detector saw, and Menu -> Accounts prints the
  version. 398 unit tests pass. VersionCode is 46.
- **0.17.10:** the SBI savings statement reads on the device (D94). It was being reported
  as an unsupported layout because of how the PDF's text was extracted, not because of the
  parser: PdfBox emits text in content-stream order unless told to sort, and this
  statement prints its account header as `CIF Number : 80324478440`, so the colon arrived
  first and the word became `:CIF` with its left edge taken from the colon and its right
  edge from the label - an inverted box, which then sorted to the wrong side of `Number`.
  `cif number` therefore never appeared, no parser claimed the file, and the app said
  unsupported. The reader now extracts in visual order and keeps each word's box as the
  extent of its characters. The earlier check had missed it because the local harness set
  `sortByPosition(true)` while the app never did, so the fixtures and the dumps agreed
  with each other and not with the app; reading all four reference statements the app's way
  now gives 1048, 2, 145 and 37 rows with every control green. 403 unit tests pass.
  VersionCode is 47.
- **0.17.11:** an SBI card row that the app already holds is matched instead of flagged as
  possible (D95). Two things were wrong, and both were in matching, not in the parser: the
  statement prints only ``XXXX XXXX XXXX XX55``, so its row carried ``55`` while the SMS
  carried ``9555``, and the comparison asked whether ``55`` is a tail of itself and answered
  no for every row on the card; and an SBI card SMS writes the payee as one word, so word
  overlap scored 0.0 against every printed description. Both are fixed - the digits now agree
  whichever side is the tail, and the merchant is also compared by the longest contiguous
  run of letters. On the reference statement and the real store: 32 possible and 2 missing
  became 35 matched, 1 possible and 1 missing out of 37. The one remaining possible is a real
  question - a fuel purchase at Rs 434.67 against the app's Rs 430.37, exactly 1% more - and
  the one remaining missing is genuinely absent. 424 unit tests pass. VersionCode is 48.
- **0.17.12:** a rejected statement names the line that failed it (D96, F17-S02). A control
  used to report a count - ``Read 3 of 4 dated rows`` - which says something is wrong and
  nothing about what to look at, and by the results screen the row is gone. Each parser now
  records the first offending line while it still holds the printed words: the page, the
  line as printed, the narration when the layout wraps it above and below the date, and the
  reason (no amount, both columns read, a marker outside the legend, a date that would not
  parse). A broken balance chain names the row and both figures, printed against expected.
  The verdict screen and the results card print it under the failed check. Nothing about
  passing or failing changed, so no statement that passed before fails now: the real SBI
  savings and card statements still report ok with no line named. 443 unit tests pass.
  VersionCode is 49.
- **0.17.13:** the Source dropdown lists an account once (D97, F11-B01). One account can
  reach the store under several institution ids - ``inst_sbi`` from an SMS,
  ``acct_sbi_credit_card_9555`` from the resolve dialog, one from the historic importer -
  and the picker grouped by the institution while labelling from the confirmed account, so
  the same name appeared two or three times. Grouping now uses the resolved account, and a
  merged entry stores the canonical ``Institution(account.id, bank, last4)``, so the
  duplicates stop being created rather than only being hidden; a card account reports
  ``Instrument.CREDIT_CARD`` whatever its rows recorded, which removes the route by which
  selecting a duplicate rewrote a card purchase. No migration: old rows keep their ids and
  still resolve to the same name. 447 unit tests pass. VersionCode is 50.
- **0.17.14:** the add-accounts dialog no longer opens empty (D98, F11-B02). Re-entering
  Reconcile after a finished run showed ``Add new accounts?`` with nothing in it, because
  the dialog trigger was seeded from the draft, the draft saves the accounts it found, and a
  finished run leaves that list empty - so the saved value was an empty list while the
  screen tested only for null. Cancel in that dialog clears the statements, gate and stage,
  so a stray empty dialog could discard a batch the user came back for. The dialog is now
  opened only by Continue and only when ``pendingConfirmations`` returns something, with an
  ``isNotEmpty`` guard at render as well. 449 unit tests pass. VersionCode is 51.
- **0.17.15:** a visual round (D99, F18). Controls - Trends/Categories, direction chips,
  every button, text button, switch, spinner and the All Transactions ring - turn green
  ``#15803D``; a selected tree row and the Categories All row stay blue ``#3B82F6``, so blue
  keeps one job. The ring drops from 228dp to 180dp and steps its total down a size when
  the string is longer than nine characters, because the chord it sits on shrank by 55dp.
  Each category glyph takes its own colour from the same palette the donut uses, on a 12%
  tint of that colour, and each year's trend bar gets its own colour instead of the single
  cyan-to-blue gradient. That exposed a real palette defect: 28 colours for 28 categories
  plus Uncategorized meant Maintenance and Uncategorized shared a grey, so a 29th colour
  was added. The launcher icon is the supplied rupee-cycle mark: white adaptive background,
  the logo keyed out of its white field into the 66dp safe zone, and a black monochrome
  layer for Android 13 themed icons. 459 unit tests pass. VersionCode is 52.
- **0.17.16:** the green is withdrawn (D100). On device it read as awkward, so every
  control - buttons, text buttons, switches, spinners, the direction chips, the
  Trends/Categories chips - is blue ``#1D4ED8`` again, and the
  All Transactions ring is back to the header-gradient sweep with a ``#3B82F6`` disc.
  The ring keeps its 180dp diameter and its step-down, and the multi-colour category
  glyphs, the per-year trend bars and the rupee-cycle launcher icon are untouched.
  The blue is ``#1D4ED8`` rather than the pre-D99 ``#2563EB``, and checking that turned
  up an error in D99's reasoning: the 3.68:1 it quoted was the *filled* buttons'
  ``#3B82F6``, not the ``#2563EB`` text buttons (5.17:1, already AA). ``#1D4ED8`` is
  6.70:1 and unifies both. ``ControlGreen``, ``ControlGreenDark``, ``ControlGreenLight``
  and ``DarkControlGreen`` are gone; ``ControlBlue`` replaces them. 460 unit tests pass.
  VersionCode is 53.
  The 14 icon defaults are the one exception: they read ``MaterialTheme.colorScheme.primary``
  rather than a fixed blue, because a pinned ``#1D4ED8`` on the dark surface is 2.73:1 -
  worse than the 3.73:1 the green managed - while the theme primary is ``#93B4FF`` in dark.
- **F17 verified (2026-12-13):** the device pass covered all three remaining stories at
  v0.17.12, and the epic is Done. Both real statements still pass, so the failing cases were
  made from copies in a temp directory - a middle page removed from the savings PDF (balance
  chain breaks, the row named with its narration and both figures), the first page removed
  (count fails, no line named), a middle page removed from the card PDF (printed totals
  disagree, no line named), and a truncated file (verdict only). That last pair is the
  boundary now written into D96: a row is named only where a row failed to parse. F17-S03 and
  F17-S04 needed no code - they had shipped under D85 and D92/D93 and were never
  transitioned, which is why the epic looked overdue at v0.17.0 while only one of its four
  stories was actually open. With F17 closed, every open item on the board is backend (F12),
  sync (F13) or Play Store readiness (F15).
- **Repository layout (2026-12-09):** the project moved from `C:\OpenCode\Expense Manager`
  to `C:\AI-Lab\OpenCode\Expense Manager`, one folder inside the private **AI-Lab**
  umbrella repository (git root `C:\AI-Lab`), and GitHub mirrors the same tree. Only
  paths changed — no app code. The Gradle init script, install docs, release skill and
  resolve-command paths were updated, and the release guard now matches repo paths by
  suffix because they carry the `OpenCode/Expense Manager/` prefix. Still v0.16.3,
  VersionCode 36.
- **Jira intake (2026-12-10):** Jira Cloud is connected through the official Atlassian
  MCP server, and `/ticket <KEY>` ingests an issue into `docs/requirements.md` with the
  key recorded in `docs/jira-map.md`. The decision log still outranks Jira, and
  deleting an issue is blocked by policy. No app code changed; still v0.16.3,
  VersionCode 36.
- **Jira backfill (2026-12-10):** the shipped work is recorded in Jira space `LAB`
  ("AI-Lab Team") as 11 Epics and 60 Stories, all Done and labelled
  `expense-manager`, with the local-ID crosswalk in `docs/jira-backlog.md`. The space
  models the team rather than the product, so numbering stays continuous when the team
  moves on (D74). No app code changed.
- **Jira pending backlog (2026-12-10):** the unstarted work is recorded in the same
  space as 4 Epics and 21 Stories in To Do — backend API (S11), sync (S12), ICICI/SBI
  statement profiles and Play Store readiness — bringing space LAB to 96 items
  (71 Done, 25 To Do). No app code changed.
- **Reconciliation retention (2026-12-10):** added F16 to the To Do backlog (4 stories)
  for the D69/D70 gaps — the batch is lost on navigation and opening Accounts discards
  the resolve session. Space LAB is now 101 items (71 Done, 30 To Do).
- **v0.17.0 scope (2026-12-10):** the release is F16 (session retention) plus F17
  (statement completeness reporting: per-statement verdict, the failed check and row,
  per-statement coverage, skipped files with a reason). Both epics and their 8 stories
  carry the `v0.17.0` label (D75), so the release is one filter. Space LAB is now
  106 items (71 Done, 35 To Do).
- **Release sequencing (2026-12-10):** v0.18.0 is Play Store readiness (F15) on its own,
  because distribution does not depend on the backend and the SMS-permission review is
  the project's biggest unknown. v0.19.0 pairs Backend API (F12) with Sync (F13) and
  opens with F12-S06, an architecture decision story. ICICI/SBI profiles (F14) join
  v0.17.0, since they unblock the pending SBI reconciliation, but their parsers need
  real sample PDFs before work can start. Space LAB is now 107 items (71 Done,
  36 To Do), of which 17 are in v0.17.0.

- **Reconcile draft retained (2026-12-10):** leaving the reconcile screen no longer
  throws the batch away. `AppGraph.reconcileDraft` holds the duration, outcomes,
  unresolved rows, the parsed statements needed to re-run matching and the gate report,
  so Menu → Accounts → return resumes the same run; a Clear action on the results header
  discards it (D76, F16-S01/S02). 196 unit tests pass; version still 0.16.3 and device
  verification of the flow is still pending.
- **F16-S01/S02 verified (2026-12-10):** device check confirmed the batch and resolve
  session survive leaving to Accounts and returning. Both stories are Done in LAB.
- **Defects raised (2026-12-10):** F04-B01 (`LAB-108`) list rows omit the year on Search
  and All Transactions; F02-B01 (`LAB-109`) SMS rows default to 12:00 AM. Both are in
  v0.17.0 and To Do; the second needs a decision on the received-time fallback first.
- **Defects fixed (2026-12-10):** D77 — All Transactions and Search rows now read
  `30 Jun 2026`, while month/year lists keep `30 Jun`. D78 — a body with no clock time
  uses the SMS receipt time (seconds dropped) instead of midnight, and a one-time
  startup repair re-times existing midnight rows that have a source SMS and no user
  edits. D79 — a snapshot written before D78 stored no receipt time, so those rows were
  left at midnight; a second one-time pass reads the device inbox and re-times them from
  the message's own arrival, matching on message id or sender+body **and** the same
  arrival day so a repeated body is never borrowed. D80 — `Transaction.timeMissing`
  marks a row whose source had no clock, and Transaction Info says
  "Time not in source" instead of `12:00 AM`; the SMS card now shows `Received …`.
  213 unit tests pass; device check of the re-timed rows still pending.
- **Reconcile draft survives process death (2026-12-10):** the draft is mirrored to
  `files/reconcile-draft.json` through a versioned codec and an atomic write, on a single
  IO thread. On launch it is pruned against the live transaction ids and offered by a
  banner with **Resume** or **Discard**; resume re-runs the identity gate and matching from
  the retained statement rows, so coverage can be re-run without picking the PDFs again
  (D81, F16-S03/S04). A draft older than 30 days or written by a newer build is dropped.
  227 unit tests pass; device check of resume after force-stop still pending.
- **CI evidence surface (2026-12-15):** Step 6 on the dashboard now renders its artifacts,
  with links to the merged JUnit, each flow's JUnit and Maestro debug bundle, and the
  Jenkins build, JUnit trend and archived evidence. The Jenkins post block archives
  `build-artifacts/maestro/**` (D123); the CI card splits the merged JUnit into 461 unit
  tests and 4 UI flows. No app code changed; still v0.17.16, VersionCode 53.
- **Local release step (2026-12-15):** D125 - `tools/release.ps1` builds the signed R8
  release APK (`assembleRelease`), verifies it with `apksigner`, runs `maestro/smoke.yaml`
  against the release build, records the APK, `mapping.txt`, `release.json` and smoke
  evidence under `build-artifacts/releases/vX.Y.Z/`, refreshes
  `build-artifacts/expense-manager-release.apk`, and creates and pushes the annotated tag
  `expense-manager-vX.Y.Z`. Signing comes from git-ignored `app/key.properties` (setup in
  `docs/release.md`). No distribution and no Jenkins release job; still v0.17.16,
  VersionCode 53.
- **Governance dashboard publication (2026-12-15):** D126 - the project README now carries
  an "Engineering governance dashboard" section explaining the generated page, its three
  tabs, the report-backed figures and how to regenerate it; the stale README (S2 status,
  Room, server/) was refreshed at the same time. The committed screenshot under
  `docs/images/` waits for the first signed release so the Step 7 card is populated.
  `build-artifacts/dashboard.html` is listed as a local artifact in `docs/pipeline.md` and
  `docs/release.md`. No app code changed; still v0.17.16, VersionCode 53.
- **Dead Actions workflow removed (2026-12-15):** D127 - deleted
  `.github/workflows/verify.yml` after it stayed active under the account billing lock and
  marked docs-only pushes with a failed check. Jenkins remains the only CI carrier; the
  Actions history stays in `docs/pipeline.md`. Still v0.17.16, VersionCode 53.
- **Agent roles established (2026-12-18):** D128 - added custom OpenCode agents
  `lead` (primary, coordination only), `product-owner`, `developer` and `tester` under
  `.opencode/agents/`, with `docs/agents.md` defining the authority matrix, handoff
  contract and decision escalation to the Human Tech Lead. Role edits are bounded by tool
  permissions (PO: requirements/Jira docs; Developer: `app/**` minus tests/Maestro;
  Tester: tests/Maestro only). Pilot one small ticket through the Lead before expanding.
  Still v0.17.16, VersionCode 53.
- **0.17.17:** hidden years on Home (D129, F19, LAB-119). Each visible year row on the Trends tree has a Hide action; a hidden year leaves the Home tree, the Trends yearly bars, the All and Categories totals (including the donut), the All Transactions "All" list and the period menu, while Search and Transaction Info still reach its transactions. Hidden years appear greyed in a "Hidden years" section with Show/Unhide; the last visible year cannot be hidden, and if the current year is hidden Home opens on the newest visible year. The hidden set is kept in the snapshot and defaults to none for older data. F19 quality/CI closure: D136 excludes TreeScreen.kt and TreeRow.kt from coverage measurement only, 7 added tests bring 513 unit tests, and tools/run-maestro.ps1 tolerates adb daemon-start stderr, cold-boots with a 900 s timeout, captures boot logs and tears down cleanly. Jenkins build #25 is green (519 JUnit tests, SonarQube gate GREEN at 83.7%, Maestro 6/6). VersionCode is 54.
- **0.17.18:** hotfix for F09-B01 (LAB-125, D137) — reinstall + SMS import + linking an existing Google Drive `.xlsx` backup no longer overwrites it. Linking an existing non-empty file checks it read-only and shows an explicit choice: **Restore existing backup (default)**, **Keep local and save to a new file** (existing untouched), or **Overwrite existing file** only after a second confirmation; restore never writes pre-restore local rows over the file; Create new / Link existing / Restore from existing are separate actions; corrupt/non-backup zips are rejected as invalid. `DriveBackupManager` delegates write-hold/mutex serialization to pure JVM `BackupWriteGate`; 43 new unit tests bring 556 unit tests, and 8 new Maestro backup flows bring 14 flows. CI #27 green (556 unit + 14 Maestro, SonarQube gate GREEN 85.2% new-code coverage). VersionCode is 55.

## Roadmap

| Release | Scope | Jira filter |
| --- | --- | --- |
| v0.17.0 | Reconciliation: session retention (F16), completeness reporting (F17), ICICI/SBI profiles (F14) | `project = LAB AND labels = v0.17.0` |
| v0.18.0 | Play Store readiness (F15) — signed bundle, READ_SMS justification, privacy copy, restore check | `project = LAB AND labels = v0.18.0` |
| v0.19.0 | Backend API (F12) and Sync (F13), opening with the architecture decision story | `project = LAB AND labels = v0.19.0` |

F14 is in v0.17.0 but its parsers cannot start until real SBI and ICICI sample PDFs
exist; F16 and F17 are not blocked and can proceed first.

Why Play Store ships before the backend: distribution does not depend on S11/S12, and the
SMS-permission review is the project's largest unknown, so it should be tested on a small
release rather than discovered after a sync stack exists.

A release is defined by a `vX.Y.Z` label rather than a Jira version, so targeting does
not require admin changes (D75).

## Acceptance tests per session

| Session | Done when |
|---------|-----------|
| S1 | `git log` shows one commit containing docs, mockups, `.gitignore` |
| S2 | `./gradlew assembleDebug` succeeds and the app opens on the emulator |
| S3 | A gallery screen renders every component and visually matches the mockups |
| S4 | Unit tests prove 2026 = ₹4,91,320, 2025 = ₹4,00,825, All = ₹8,92,145 |
| S5 | Invalid number and invalid OTP both show errors; `123456` navigates |
| S6 | Tree matches mockup 2; selecting Jun 2026 opens the filtered list |
| S7 | List matches mockup 3; tapping a row opens that transaction's detail |
| S8 | Toggle persists across navigation and updates totals; SMS field is not editable |
| S9 | Corpus tests pass; re-importing the same corpus creates zero duplicates |
| S10 | Full journey works on a physical device; SMS permission imports real messages; TalkBack announces direction in text |

## Known gaps / debt

| Date | Item | Owner |
|------|------|-------|
| 2026-11-23 | No backend yet by design (D10) — API contract is implemented locally | — |
| 2026-11-23 | Play Store SMS-permission approval untouched (D11) | — |
| 2026-11-23 | `docs/requirements.md` image links point at `../mockups/` because the screenshots live there, not in `docs/screenshots/` | — |
| 2026-11-24 | Mockup 2's 2025 month rows sum to ₹4,60,825 but its own year row says ₹4,00,825. Contract totals win, so the Dec 2025 fixture is ₹12,100 (D18) | — |
| 2026-11-24 | Terms & Privacy Policy has no supplied legal copy or URL; the in-app screen says so rather than inventing terms | — |
| 2026-11-25 | Deleted transactions are soft-deleted in storage but there is no restore/undo UI in v1 (D22) | — |
| 2026-11-25 | `READ_SMS`, disclosure and device ingestion landed in S10; physical-device sign-off still pending | — |
| 2026-11-26 | Auto Backup restore after uninstall is best-effort and needs the same Google account; export/import is the guaranteed path. Physical uninstall test pending (D28) | — |
| 2026-11-26 | Manual Add entry can choose date/time and a source; exports include tags but there is no per-column selection yet (D39/D42) | — |
| 2026-11-27 | Historic import accepts CSV/TSV/XLSX, not legacy binary `.xls`; there is no preview or column-remapping screen yet (D46) | — |
| 2026-11-27 | Trends bars cover the most recent twelve years; older years remain reachable in the tree (D45) | — |
| 2026-11-27 | Import skips rows with zero/invalid amounts (42 in the supplied 2015–2025 workbook) and does not show a row-by-row error list yet (D46) | — |
| 2026-11-27 | Replace-import deletes transactions only inside the shared month window; the category catalogue and preferences are kept (D50) | — |
| 2026-11-30 | Category names/icons on already-imported rows update on launch; the 147 date fixes apply only on the next import of the workbook (D53/D54) | — |
| 2026-11-30 | Refunds stay visible in lists but contribute 0; the app still shows only an expense total, not an income total (D55) | — |
| 2026-11-30 | The first launch after upgrading performs one full SMS scan; later launches use the saved watermark (D57) | — |
| 2026-11-30 | Old custom categories are purged once; unedited rows that referenced them keep their stored label until the workbook is re-imported (D59) | — |
| 2026-12-01 | The Drive `.xlsx` is data-only: it has no tombstones or SMS provenance, so a restore can let SMS re-create a deleted row after the cutoff. The hidden JSON restore remains for old full snapshots (D60/D62) | — |
| 2026-12-01 | Bulk duplicate detection is exact on date, time to the minute, merchant, amount and source; a changed timestamp or source will not be flagged (D61) | — |
| 2026-12-01 | Android Auto Backup can restore an old `transactions.json` after a reinstall; re-importing with D63 removes the matching phantom rows, and unrelated old rows remain until app data is cleared | — |
| 2026-12-02 | Statement reconciliation supports HDFC savings and HDFC credit card only; ICICI and SBI profiles need samples (D64) | — |
| 2026-12-02 | Reconciliation needs text-based, unlocked PDFs; encrypted files are skipped with a message. International card sections and unusual layouts may need profile work | — |
| 2026-12-02 | Matching thresholds may need tuning against real statements; probable matches are included in the Excel with a note rather than auto-added | — |
| 2026-12-02 | PdfBox-Android and BouncyCastle grow the debug APK from ~14 MB to ~24 MB | — |
| 2026-12-04 | Account identity currently supports HDFC savings and card; ICICI/SBI profiles still need samples (D64/D68) | — |
| 2026-12-04 | After importing the mismatch Excel, coverage is checked by re-selecting the same statements and duration; the batch is not retained across navigation yet (D69) | — |
| 2026-12-04 | Savings completeness uses the printed running balance; card completeness counts date|time lines rather than the statement’s header totals (D69) | — |
| 2026-12-04 | The resolve screen assigns whole groups; a group containing rows from different accounts must be split manually in the transaction list first (D68) | — |
| 2026-12-04 | Row-level selection now allows splitting a group (D70). Navigating to Menu → Accounts loses the current resolve session, so add an account before starting reconciliation (D70) | — |
| 2026-12-04 | The app cannot derive a missing last 4 from an SMS; the number must come from the bank statement, passbook or net banking before the account can be added manually (D70) | — |
| 2026-11-28 | Historic import always replaces the file range through the chosen month; there is no “add without replacing” mode (D50) | — |
| 2026-11-27 | The launch loader says “Preparing your transactions”; the SMS scan then uses the centred “Importing bank SMS” card (D48) | — |
| 2026-11-26 | Custom categories live in preferences/Auto Backup; manual/Drive transaction backups carry their names inside rows but not the catalogue itself (D29) | — |
| 2026-11-26 | Merchant extraction covers common HDFC/ICICI templates but unusual bank wording may still fall back to Unknown merchant | — |
| 2026-11-25 | Parse status is stored; a numeric confidence score is not (SMS-11 is a Should) | — |
| 2026-12-10 | A draft older than 30 days, or one written by a newer build, is discarded on launch rather than restored (D81) | — |
| 2026-12-10 | A restored draft re-parses nothing from the PDFs — only the stored statement rows are reused — and its duration is fixed until the run is discarded (D81) | — |
| 2026-12-10 | Rows whose SMS has left the device inbox keep 00:00 and are labelled "Time not in source"; the receipt time cannot be recovered from a message that no longer exists (D79/D80) | — |
| 2026-12-10 | A row whose receipt time was never stored shows no `Received …` line on the SMS card, because the value would be its own timestamp read back; the body is still shown (D83) | — |
| 2026-12-10 | The inbox time pass runs once per install (`sms_inbox_time_repair_v2`); a wrong result needs app data cleared, not a reinstall (D79/D83) | — |
| 2026-12-12 | A card row whose statement amount includes a surcharge (1% on fuel) differs from the SMS amount by design, so it stays a possible match for review rather than a confirmed one (D95) | - |
| 2026-12-12 | Matching confirms a row on the same confirmed account, an exact amount and the same day even when the payee text disagrees, so a coincidence of amount and date would be confirmed rather than reported (pre-existing; D95 keeps it) | - |
| 2026-12-11 | The PDF reader has no JVM test seam, so the word-box rule is unit-tested but a change to the extraction settings is caught only by the diagnosis message naming what the detector saw (D94) | - |
| 2026-12-11 | A letter marker the statement's legend does not define leaves that row unread, so a new marker is reported instead of silently counted as a debit (D92) | - |
| 2026-12-11 | An SBI card number prints as `XXXX XXXX XXXX XX55`, so its four digits must be entered once; two cards ending in the same two digits block matching instead of guessing (D92) | - |
| 2026-12-11 | An SBI card statement's only cross-check is its printed summary: a card has no running balance, so a partial file whose summary cannot be read is reported incomplete rather than trusted (D92) | - |
| 2026-12-11 | An SBI savings row's month is its transaction date, so the PMSBY and PMJJBY renewals that print a July value date sit in May; a July-only reconcile does not list them (D91) | - |
| 2026-12-11 | The SBI savings control needs the statement's printed Statement Summary: a partial or re-printed file without it is reported incomplete rather than trusted on the balance chain alone (D91) | - |
| 2026-12-11 | SBI credit card statements are still unsupported; the detector leaves them unsupported until the card profile lands (LAB-88) | - |
| 2026-12-11 | An account with fewer than four digits is never removed while a row would be stranded without it; it stays on Accounts with a `Needs its last four digits` note (D90) | - |
| 2026-12-11 | Two accounts at one bank ending in the same digits still need a manual decision; the gate blocks those rows rather than guessing between them (D90) | - |
| 2026-12-11 | A truncated account is retired automatically once every row it holds resolves to a four-digit account, so the rows' displayed name changes from `ICICI 870` to `ICICI 4870` while their stored suffix is untouched (D90) | - |
| 2026-12-11 | A row with no clock and no recoverable arrival exports an empty TIME cell, so a spreadsheet sort by time places it first rather than inventing midnight (D89) | - |
| 2026-12-11 | A clockless row that has been edited stays at midnight in storage and only the display and the export substitute the arrival; storage is never rewritten by this release (D89) | - |
| 2026-12-11 | SOURCE is the account, so a row stored as a card and a row stored as UPI on that card print one name; two accounts of the same bank with the same last four collapse into one source key for duplicate detection (D88) | - |
| 2026-12-11 | Two accounts ending in the same digits are not disambiguated by this rule; the statement's own four digits decide, and a genuinely different account must be fixed in Accounts | - |
| 2026-12-11 | Removing a short-masked account makes its rows unconfirmed, and the identity gate runs before matching, so the run blocks (D87) | - |
| 2026-12-11 | An account whose last four digits were never confirmed still exists under its short mask (`ICICI 870`) and still holds rows; matching reaches it, but Accounts shows both (D87) | - |
| 2026-12-11 | The ICICI card sample on hand has two transactions, so its line-count control is exercised but only thinly | - |
| 2026-12-11 | ICICI rows carry no clock because neither layout prints one, so same-day ordering and minute-level matching use the date alone | - |
| 2026-12-11 | SBI savings and SBI credit card statements are still unsupported; the detector routes HDFC and ICICI only (D86, LAB-87/LAB-88) | - |
| 2026-12-11 | Re-timing a row to its receipt time changes its position in same-day sorting and its minute-level reconciliation match, and an already-exported mismatch Excel will not line up with the new time (D84) | — |
| 2026-12-13 | A failed control names only the first offending line, so a statement with several bad rows has to be corrected one row at a time to surface the rest (D96) | - |
| 2026-12-11 | An incomplete statement still runs matching and still shows results; only the mismatch Excel is withheld, so a weak file is diagnosed rather than blocked (D85) | - |
| 2026-12-15 | Release is local-only: no distribution, no Jenkins release job and no Play upload (D11, D125). Signing needs the one-time `app/key.properties` setup; `key.properties` is git-ignored | - |
| 2026-12-15 | Release smoke covers `maestro/smoke.yaml` only, because the seeded Maestro flows need the debug-only fixture seam that release builds exclude (D118, D125) | - |
| 2026-12-22 | Hidden-year management lives on the Trends tab only; a hidden year with no stored transactions stays hidden in the snapshot but is not listed in the "Hidden years" section until it has a transaction (D129/Q1/Q7) | - |
| 2026-12-22 | SonarQube coverage measurement excludes TreeScreen.kt and TreeRow.kt (D136); Compose UI behaviour is verified by Maestro flows rather than JVM unit tests | - |

## How to resume in a fresh session

1. Read `docs/decisions.md` — it overrides guesswork.
2. Read the row for the current session above.
3. Read only the source-document sections that session touches.
4. Open the relevant mockup.
5. Implement, build, update this file, commit.

Do not paste the whole PRD or architecture into a session; point at the files and the
section IDs (`TREE-06`, `INFO-04`, `AC-10`).
