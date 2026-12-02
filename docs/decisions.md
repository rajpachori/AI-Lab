# Decision Log

Source documents: [requirements.md](requirements.md), [architecture.md](architecture.md).
Last updated: 2026-11-24.

## Why this file exists

The PRD leaves 15 questions open (PRD §8) and the architecture leaves 4 more (§11).
Every one of them changes code shape. This file is the single answer sheet.

**Rule for every session, human or AI:** if a question is not answered here, do not
invent an answer in code. Add it to *Open questions* below and ask. Silent invention
is the main way this project can drift from its requirements.

**Rule for defaults:** items marked `Decided` may still change, but changing one is a
deliberate edit to this file followed by a code change — not a passing assumption.

---

## Decided for v1

| ID | Question | Decision | Rationale |
|----|----------|----------|-----------|
| D01 | What do All / year / month totals represent? | **Expense outflow only.** Income rows are stored and displayed but excluded from every total. | Product is named Expense Manager; matches mockup data. |
| D02 | Are refunds / transfers included in totals? | ~~Refunds are typed `REFUND` and subtract from the expense total. Transfers are typed `TRANSFER` and excluded.~~ **Superseded by D55 (2026-11-30):** refunds contribute nothing. | Counting a transfer as spending is the classic wrong number (§4.2). |
| D03 | Can users edit category and merchant? | Yes. A manual override is stored on the row and always wins over future auto-classification. | PRD §4.2 final bullet. |
| D04 | Is Notes editable? | Yes, free text, 500-character limit, trimmed. | Screenshot shows a value with no read-only cue. |
| D05 | What do the three toolbar icons on All Transactions do? | **Nothing in v1.** They render and show a "Not available in this version" snackbar. The period dropdown is the only functional control in that row. | PRD explicitly forbids guessing these. |
| D06 | Transaction Info overflow menu | **Edit** (category, direction, notes, merchant) and **Delete** (soft delete: `deletedAt` set, row hidden). | Minimal, defensible, covers PRD INFO-05/INFO-09. |
| D07 | Tree search / filter behaviour | Search matches merchant and notes, case-insensitive substring. Filters deferred to v2. | Search icon is visible in the mockup; filters are not specified. |
| D08 | Which institutions for v1? | Corpus fixtures for ICICI, HDFC, SBI, Axis, Kotak, Amazon Pay, PhonePe, Google Pay. | Enough coverage to prove the parser; not a catalogue commitment. |
| D09 | Historical SMS import window | Supported bank SMS from **1 January 2024 onwards**; older orphaned provider rows are left untouched. | Product owner decision, 2026-11-26: older rows existed in the SMS provider despite being hidden in Google Messages, and were not wanted. |
| D10 | Where does data live? | **Device-first.** A versioned, atomic JSON snapshot in the app's files directory backs the repository. Android Auto Backup and a user-exported backup add reinstall survival (D28). No custom backend. | Room is deferred; the snapshot format is shared with the backup and keeps v1 simple. |
| D11 | Distribution channel | Internal/test APK. Play Store is a separate later track gated on SMS-permission approval. | PRD §1 note; architecture §8. |
| D12 | Geography / currency / locale | India only, `en-IN`, INR, Indian digit grouping (₹8,92,145). | Mockups. |
| D13 | OTP provider and policy | **Superseded by D34**: v1 has no login screen. | Debug build accepted a fixed code with no SMS sent and no server to authenticate; it added friction only. |
| D14 | SMS access revoked after setup | Stop ingestion immediately, keep stored records, show a persistent banner on the tree screen. | PRD §8.14. |
| D15 | Category catalogue | 12 seeded categories: Health, Groceries, Food, Transport, Shopping, Bills, Rent, Entertainment, Education, Travel, Transfers, Uncategorized. | Fixed list, seeded from assets. |
| D16 | How is money represented? | **Integer minor units (paise) in a `Long`. Never `Double`/`Float`.** Formatted to INR at the UI edge. | Floating-point money is a correctness bug waiting to happen. |
| D17 | Date/time storage | Store `Instant` (UTC epoch millis) plus the original offset when the SMS supplies it; display in device timezone. | PRD §5.1 requires transaction time, not SMS receipt time. |
| D18 | Mockup 2's 2025 months contradict its own year total (rows sum to ₹4,60,825, year says ₹4,00,825) | The contract totals win: root ₹8,92,145, 2026 ₹4,91,320, 2025 ₹4,00,825. Dec 2025 is seeded as ₹12,100 so every level reconciles. | A total that does not equal its children is a correctness bug; PRD §3.2 requires them to match. |
| D19 | Tree initial state and row taps | Opens with the **current year** expanded, all other years collapsed. Tapping a year or month navigates to All Transactions immediately; only the chevron expands/collapses (TREE-05/06). If the current year has no rows, the newest year present is opened instead. | Product owner decision, 2026-11-25: the tree should show where you are now, and selection should be one tap away. |
| D20 | Tree toolbar icons | Hamburger, search and filter render to match mockup 2 but do nothing in v1 except a "Not available in this version" snackbar. | Same treatment as D05; search/filter UI is undefined (PRD open question 7). |
| D21 | All Transactions period menu | The menu lists All Time, every year, and the months of the year being viewed. Choosing another year stays on the screen and switches to that year; reopening the menu lists its months. | Product owner decision, 2026-11-25: users must be able to jump years from the period control, not only months of the current year. |
| D22 | Transaction Info editing and delete | Edit is a modal bottom sheet (merchant, category, direction, notes) opened from the overflow. The inline switch toggles Expense ↔ Income; Refund/Transfer are changed in the sheet. Delete runs immediately, with **no confirmation dialog**. | Product owner decisions, 2026-11-25. Soft delete keeps the row recoverable in storage even though v1 exposes no restore UI. |
| D23 | SMS duplicate identity | Same normalised bank/UPI reference = one transaction. When no reference exists, a SHA-256 fingerprint of sender + receipt instant + body is the fallback; importing the same message again is a no-op. | Product owner decision, 2026-11-25, plus SMS-09/AC-10 which require a deterministic fallback. |
| D24 | Insufficient category evidence | Still import the transaction, categorise it as **Uncategorized** and mark it `NEEDS_REVIEW`; it appears in lists and totals like any other row. | Product owner decision, 2026-11-25, aligned with SMS-07/AC-11: fallback, never a guessed category. |
| D25 | SMS onboarding and demo replacement | Disclosure dialog appears immediately after login, before the system `READ_SMS` prompt. Declining is remembered and leaves a persistent banner. The first parseable real import clears the seeded mockup transactions once; later imports are additive. | Product owner decisions, 2026-11-25, plus SMS-01/SMS-04/D14. |
| D26 | SMS sender resolution | Indian addresses arrive as `AX-HDFCBK-S` / `VM-HDFCBN-S`. Take the longest alphabetic token as the DLT header, match the alias table exactly, then fall back to containment for variants (`HDFCBN` → HDFC). | Real-device finding, 2026-11-25: splitting on the first hyphen reduced the sender to `AX` and rejected every bank message. |
| D27 | Needs-review visual treatment | Uncategorised transactions keep their normal totals but use an orange badge, orange category label and a distinct ring glyph in All Transactions. | Product owner request, 2026-11-26: make rows that still need a category easy to spot without treating them as errors. |
| D28 | Survive uninstall | **Android Auto Backup** plus an optional **linked backup document**: the user picks a file (for example in Google Drive) once through the Storage Access Framework, and the app writes the backup automatically after every import, edit and delete. No OAuth client or server. **Updated by D60 (2026-12-01):** the linked file is now an Excel `.xlsx` mirror. | Product owner choices, 2026-11-26. The linked file gives automatic saves without Google Cloud setup; its URI grant is lost on uninstall, so the file is re-linked once. Auto Backup remains the seamless-best-effort path. |
| D29 | Custom categories | User-created categories are stored in preferences (covered by Auto Backup) with `cat_custom_*` ids and a generic icon; names are unique case-insensitively. | Requested 2026-11-26; transaction rows already carry category names, so restored/exported rows stay readable. |
| D30 | Home category view | A Years/Categories toggle on the tree. Category totals are shown for the selected scope — All time, a year or a month — and tapping a category opens All Transactions filtered to that category **and** the same scope. | Requested 2026-11-26; revised the same day: all-time was too coarse once real data arrived. |
| D31 | Manual transactions | A FAB on the home tree opens a full-screen **New transaction** form: amount and merchant are required; category comes from the catalogue, direction uses expense/income/transfer/refund chips, notes are optional. The row is stamped with the current time, gets a `manual_` id with no source SMS, and goes through the same repository, totals and backup writer as imported rows. The first manual row clears the seeded mockups. | Requested 2026-11-26 so cash or missed messages can be captured. Back-dating is deferred. |
| D32 | Parser direction & repair | When a message contains both debit and credit verbs, the earliest verb decides the direction (`debited … X credited` stays an expense; X becomes the merchant). `for` ends a merchant phrase; leading punctuation/underscores are stripped; `dispute` is never a merchant. Startup repair refreshes merchant, category **and** direction on every imported row the user has not edited, while preserving amount, date, notes and deletion state. | Real HDFC/ICICI samples, 2026-11-26. Old rows must pick up fixes without a re-import. |
| D33 | Launcher icon | Blue gradient squircle with a white stylised **E**, cyan bars and light-blue orbit arcs, plus a monochrome themed layer. | Product owner supplied the design and rejected the rupee mark, 2026-11-26. |
| D34 | No login in v1 | The app opens straight to the tree. The login screen, local session flag and sign-out are removed; Privacy & terms moves into the tree menu. | Product owner decision, 2026-11-26: a local-only app has nothing to authenticate, and the fixed OTP protected nothing. Revisit only if the backend lands. |
| D35 | Toolbar actions | Tree: search, filter, add. All Transactions: copy/export menu, filter, add. Filter is a bottom sheet with direction, category, inclusive date range, amount range and "needs review only"; applied filters show a "Filtered · N" banner with Clear. | Requested 2026-11-26; the old toolbar icons were inert. |
| D36 | Copy and export | The copy/statement icon opens a menu: copy the visible rows as TSV, or save exactly those rows as `.xlsx` or `.pdf` through the system document picker. Exports always describe the filtered list, and the file name carries the period and date. XLSX is written with the JDK zip/XML APIs and PDF with a small built-in writer, so no Office/PDF library ships in the APK. | Requested 2026-11-26: filter first, then export the same data. |
| D37 | Unknown-merchant fallbacks | Before giving up, the parser now reads a merchant after a written date (`on 18-Nov-26 on AMAZON PAY IN G`), accepts aggregator `*` forms (`PAY*MYNTRA` → Myntra), and names a credit by its linked account (`Account 73222`) instead of "Unknown merchant". Startup repair applies these to stored rows the user has not edited. | Real ICICI/HDFC messages, 2026-11-27. Unknown should be the exception, not three rows per month. |
| D38 | SMS scan frequency | The inbox scan runs once per app opening (first resume after READ_SMS is granted). Returning to the tree only refreshes totals; the "Importing bank SMS" overlay does not reappear. | Requested 2026-11-27: the overlay showed on every home-screen load. |
| D39 | Tag | Transactions carry an optional free-text Tag. It is editable in the Edit sheet, shown as a card on Transaction Info, saved in the snapshot/backup and included in search. Manual entry also offers it. | Requested 2026-11-27 for personal labels such as Work or Family. |
| D40 | Manual source and date/time | New transaction gains a Source picker (Cash, Bank account, or any account already seen in imported rows) and editable date and time pickers (defaulting to now). Cash rows use `Instrument.CASH` with no institution; account rows keep the institution and suffix. | Requested 2026-11-27. Manual rows previously always used Unknown instrument and the current time. |
| D41 | Source in edit | Transaction Info's Edit sheet offers the same Source picker, so an imported or manual row can be moved between cash and a known account. The repository patch treats a supplied source as a complete replacement, including clearing the institution for Cash. | Requested 2026-11-27. |
| D42 | Export columns | Copy list, Excel and PDF all use the same ten columns in this order: DATE, TIME, MONTH (Mmm YYYY), MERCHANT, AMOUNT, SOURCE, EXPENSE (Yes/No), CATEGORY, TAGS, NOTE. Amount has no currency symbol; DATE is dd-MM-yyyy. | Requested 2026-11-27 so reports can be compared directly. |
| D43 | Home totals | The Years and Categories tabs show whole rupees with Indian grouping and no rupee symbol; paise are rounded to the nearest rupee. Detailed screens keep the full amount with the symbol. | Requested 2026-11-27: aggregate rows were showing decimals. |
| D44 | UI refresh | Fixed indigo palette, refreshed type scale (bundled **Manrope**, OFL) and radii, gradient rounded headers, card-style tree/list rows, pill chips and consistent 16–24dp spacing. The canvas is `#DBEAFE`, chosen by the product owner. Controls and flows are unchanged. | Requested 2026-11-27 for a modern mobile look; shade confirmed from a swatch preview. |
| D45 | Trends and charts | The Years tab is renamed **Trends** and opens with a yearly bar chart (up to the last twelve years) above the tree; tapping a bar opens that year. Categories opens with a donut chart and compact legend for the selected period. Both charts are drawn locally with Compose, no chart library. | Requested 2026-11-27. Yearly bars fit a decade of history; the donut mirrors the category list. |
| D46 | Historic transaction import | A separate **Import transactions** action accepts CSV/TSV or XLSX, adds rows (never replaces), skips rows already stored by minute+amount+merchant+source, keeps identical rows within one file, and turns unknown category names into custom categories. It recognises MERCHANT/PLACE-DESC, SOURCE/ACCOUNT and title rows above the header; reads dd/MM, MM/dd, month-name, two-digit and Excel serial dates (MONTH disambiguates mixed orders), 12/24-hour times, and maps EXPENSE Yes/No to expense/income (Transfers → transfer). Obvious 3016-style year typos are corrected. Independent of backup restore and the 2024 SMS cutoff. | Requested 2026-11-27 to bring in July 2015–March 2025 history. |
| D47 | Header-palette controls | Header gradient `#60A5FA → #3B82F6`; Trends/Categories and every direction chip — including the Edit sheet —, the selected tree row, the Categories All row, Edit transaction and Save use `#3B82F6` with white text (only the selected period is highlighted). New transaction and Transaction Info use the rounded gradient header; Add's form sits on a white card; the All Transactions total ring uses the header gradient; filter and edit sheets are white. Period label type matches the period value. | Requested 2026-11-27; final shades approved after light/dark comparisons. |
| D48 | Launch experience | `AppGraph` is initialised off the main thread from the first screen, so a large snapshot never blocks the first frame. The window/splash background is the app canvas (not white), and a centred loader shows while data opens. The SMS scan uses the same centred waiting card; it no longer draws a strip over the Trends/Categories buttons. | Requested 2026-11-27: white launch flash and top-of-screen import message. |
| D49 | No sample data | A fresh install starts empty; the mockup fixtures are no longer seeded or flashed before real data. The SMS disclosure/backup prompt still appear, and the empty tree points to Enable SMS or Import transactions. | Requested 2026-11-27. |
| D50 | Historic import flow | After choosing a file, the app asks for the **month and year up to which** data should be imported. File rows after that month are ignored; existing transactions from the file's first month through the chosen month are replaced by the file, and every month outside that range is kept. There are no overlap/Combine/Keep choices. | Requested 2026-11-28: simplify the flow and avoid mixing sources. |
| D51 | SMS cutoff after import | The chosen import month advances a saved **SMS import start date** to the first day of the following month. Automatic SMS import ignores messages dated before that day, so replaced months cannot be recreated on the next launch. The cutoff only moves forward and lives in preferences (Auto Backup). | Requested 2026-11-28: SMS re-import was combining with the imported file after each restart. |
| D52 | Historic duplicates are kept | The historic importer does not skip repeated rows. `Expense = Yes` repeats are genuine repeat purchases, and `Expense = No` repeats are income/transfer entries that do not affect expense totals, so neither is treated as a duplicate. No in-file deduplication. | Confirmed 2026-11-30 after reviewing the workbook's 40 repeated groups. |
| D53 | Serial dates reconciled with MONTH | A numeric Excel date is a concrete value, so a sheet that stored dd/MM as MM/dd (or has a year/month typo) is recovered using the `MONTH` column. When the two disagree, try day/month swap, then the hint year, then the hint month; keep the parsed date if none match. Text dates already default to day-first. This applies to every row and changes only conflicts. | Requested 2026-11-30: 147 rows in the workbook had a DATE that contradicted MONTH (77 swaps, 57 year typos, 13 one-month offsets). |
| D54 | Workbook categories | The 27 categories in the historic workbook replace the seeded twelve; `Food` becomes `Dining` and `Education` becomes `Learning`. Title Case names, alphabetically ordered with `Uncategorized` last, one hand-drawn glyph each, and one stable colour each (palette extended to 27). Stored rows resolve unknown IDs by name, and the retired names map forward. | Requested 2026-11-30: the workbook's own categories should appear as-is, with appropriate icons. |
| D55 | Expense / Non Expense only | `Direction` has two values. `Expense = Yes` imports as `EXPENSE`; every `No` row is `NON_EXPENSE`, whatever its category. Legacy `INCOME`/`REFUND`/`TRANSFER` values map to `NON_EXPENSE` on load. Add/Edit/Info use one ON/OFF switch labelled Expense or Non Expense; Filter offers Any / Expense / Non Expense. Only Expense rows count, and a `Refund` category contributes nothing even if marked Expense. | Requested 2026-11-30: remove Transfer/Income/Refund directions and stop refunds affecting totals. |
| D56 | Income category | Add `Income` as the 28th first-class category with its own glyph and colour. SMS credits default to it unless they are transfers or refunds; it is also selectable for manual rows. | Requested 2026-11-30. |
| D57 | Incremental SMS scan | Persist the last successful scan instant. The first scan reads from 1 Jan 2024 (or the import cutoff) to now; later scans read from `watermark − 5 minutes` to the scan start. The overlap plus dedup protects boundary messages, and the watermark advances only after a successful read/import. | Requested 2026-11-30: relaunches were re-reading the whole inbox. |
| D58 | Transaction Info year | The full timestamp includes the year: `Tue, 18th Dec 2025, 8:26 PM`. The Add screen's date preview uses the same formatter. | Requested 2026-11-30. |
| D59 | Old category purge | On upgrade, clear the stored custom-category catalogue once. Earlier imports had created names such as "Cash With", "Household Stuff", "Kids Expenses" and "Auto" that filled the picker; categories created after the purge are kept. | Requested 2026-11-30. |
| D60 | Excel Drive backup | The linked Google Drive file is a live ten-column `.xlsx` containing every non-deleted row (Expense, Non Expense and Refund), with no total row so it stays importable. It is backup-only; restore uses Import Transactions or Bulk. **Move backup** writes to a newly picked file in any folder/Drive account, switches the link, then deletes the old file (best effort). Old JSON links are dropped once. | Requested 2026-12-01. |
| D61 | Bulk transactions | The Add control opens a menu with **Single transaction** (current form) and **Bulk transactions**. Bulk appends rows from an Import-format Excel/CSV file with no month prompt and no replacement. If rows already exist, the user chooses **Skip duplicates** or **Add anyway**. Repeats inside the file are kept (D52). | Requested 2026-12-01. |
| D62 | Hidden JSON restore | Import/Export backup leave the menu, but the JSON restore path stays as a safety net. Long-press the "Expense Manager" title to open it. It restores data only and never links the JSON file as the Drive backup. | Requested 2026-12-01. |
| D63 | Stale pre-range import rows | A historic import now removes leftover historic-import rows that sit before the file's first month in the same year and match an incoming row on merchant, amount, time and source. These are phantoms from the old dd/MM-as-MM/dd parse that the normal month replacement could not reach. Manual and SMS rows are never touched. | Reported 2026-12-01: a ₹490 row stayed on 7 Jan 2015 after the corrected row imported on 1 Jul 2015. |
| D64 | Statement reconciliation | Choose the duration first, then select one or more statement PDFs. PdfBox extracts positioned words; HDFC savings is parsed by column position and HDFC credit card by line pattern. Matching uses account last 4, reference, amount, date and merchant similarity, with one app row usable only once across the queue. Output is one combined ten-column Excel of mismatched rows with `CATEGORY = Uncategorized`; matched rows are never changed. Card payments are included as Non Expense with a note, and savings withdrawals to own accounts/cards are marked Non Expense. HDFC profiles only in v1. | Requested 2026-12-02, with HDFC savings and card samples. |
| D65 | Payment matching and SMS suffix/date | Card-payment rows now participate in matching: an exact-amount Non Expense app row within two days is a match, so an already-stored payment is not exported again; unmatched payments still appear with a note. SMS parsing now reads “card ending 2205” as the account suffix and accepts `dd/MMM/yyyy` dates such as `01/JAN/2026`. These rules are bank-agnostic and will also help SBI/ICICI. | Reported 2026-12-02: a ₹58,235 card payment was stored as plain HDFC and exported as a mismatch. |

## Open questions (must be answered before the session that needs them)

| ID | Question | Needed by |
|----|----------|-----------|
| O01 | ~~Exact OTP message copy, Terms & Privacy URL~~ — answered in S5: OTP feedback is "Debug build — use 123456"; Terms link opens an in-app placeholder screen. Real legal copy and a hosted URL are still unsupplied, tracked as debt | S5 (Login) |
| O02 | ~~Real bank SMS boilerplate for the 8 institutions~~ — S9 ships representative templates in `SmsCorpus`; real device samples may refine the regexes later | S9 (SMS pipeline) |
| O03 | ~~Which fields the Edit sheet exposes first~~ — answered in S8: merchant, category, direction, notes (D06/D22) | S8 (Detail) |

## Rejected / deferred

- **Backend in v1** — the architecture specifies ASP.NET Core, but v1 ships device-only.
  The repository interface is the seam; Stage C adds the HTTP implementation. Recorded
  in [progress.md](progress.md).
- **Budget, split expenses, receipt photos** — explicitly out of scope (PRD §1.3).
- **Multi-currency, non-India numbers** — out of scope (D12).

## Change history

| Date | Change |
|------|--------|
| 2026-11-23 | Initial decisions D01–D17 from PRD §8 and architecture §11. |
| 2026-11-24 | D18: mockup 2's 2025 month figures are inconsistent with its year total; contract totals applied. |
| 2026-11-24 | O01 answered: OTP feedback names the debug code; Terms opens an in-app placeholder. Legal copy/URL still outstanding. |
| 2026-11-25 | D19/D20: current year expands by default, year/month taps navigate immediately, tree toolbar stays inert in v1. |
| 2026-11-25 | D21: All Transactions period menu can jump to any year and lists that year's months. |
| 2026-11-25 | D22: editing lives in a bottom sheet; delete has no confirmation dialog. |
| 2026-11-25 | D23/D24: reference-first dedup with fingerprint fallback; uncategorised messages import as Uncategorized + Needs Review. |
| 2026-11-25 | D25: disclosure immediately after login; first real import replaces demo data; denial leaves a persistent banner. |
| 2026-11-25 | D26: DLT-prefixed sender IDs are resolved by their longest token, not the text before the first hyphen. |
| 2026-11-26 | D27: uncategorised rows use orange badge/label as a Needs Review cue. |
| 2026-11-26 | D09 changed: import all supported bank SMS still in the inbox instead of a 12-month window. |
| 2026-11-26 | D09 revised again: start at 1 January 2024; orphaned 2017–2023 provider rows are ignored. |
| 2026-11-26 | D28: Android Auto Backup plus manual Export/Import instead of a Google Cloud OAuth/Drive integration. |
| 2026-11-26 | D28 expanded: optional linked Drive file (SAF) is written automatically after every change; no OAuth setup. |
| 2026-11-26 | D29/D30: custom categories in preferences; home Years/Categories view with all-time category totals. |
| 2026-11-26 | D10 revised to a local atomic JSON snapshot (Room deferred) and the D28 backup path. Local persistence, session and sign-out implemented. |
| 2026-11-26 | D30 revised: category totals and drill-down follow an All/year/month selector. |
| 2026-11-26 | D31–D33: manual Add Transaction, position-aware direction plus full startup repair, and the blue "E" adaptive icon. |
| 2026-11-26 | D34–D36: login removed, working toolbar search/filter/add, and filter-then-copy/Excel/PDF export. |
| 2026-11-27 | D37–D40: broader Unknown-merchant fallbacks, once-per-launch SMS scan, Tag field, and manual source/date-time. |
| 2026-11-27 | D41–D43: source in Edit, unified ten-column exports, and rounded symbol-free home totals. |
| 2026-11-27 | D44–D46: modern UI refresh, Trends bar chart + category donut, and CSV/XLSX historic import. |
| 2026-11-27 | D47: header-coloured toggles/chips, selected rows, gradient headers on Add/Info, gradient total ring, and white filter/edit sheets. |
| 2026-11-27 | D48–D50: non-blocking launch with centred loaders, no seeded sample rows, and Replace/Combine/Keep choices when a historic import overlaps. |
| 2026-11-27 | D50 corrected: “Replace overlapping months” deletes only the shared month window and preserves all other months. |
| 2026-11-28 | D50/D51 simplified: month/year import cutoff, scoped replacement, and an SMS import start date so replaced months are not recreated. |
| 2026-11-30 | D52: historic duplicate rows are intentional; the importer keeps them. |
| 2026-11-30 | D53/D54: serial dates reconciled with MONTH, and the workbook's 27 categories replace the seeded twelve. |
| 2026-11-30 | D55–D59: two-state direction, refunds excluded, Income category, incremental SMS scan, year in timestamps, and a one-time old-category purge. |
| 2026-12-01 | D60–D62: Excel Drive backup with move, Bulk transactions under Add, and a hidden JSON restore. |
| 2026-12-01 | D63: historic re-import removes phantom rows left before the file range by the old date misparse. |
| 2026-12-02 | D64: PDF statement reconciliation for HDFC savings and credit cards, with a multi-file queue and one combined mismatch Excel. |
| 2026-12-02 | D65: card payments match existing Non Expense rows; SMS captures “ending 2205” and `dd/MMM/yyyy` dates. |
