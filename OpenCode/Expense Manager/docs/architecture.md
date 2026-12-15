# Solution Architecture - Expense Manager (v1 as built)

| Field | Value |
|---|---|
| Scope | Android application, device-only |
| Status | As-built for v0.17.16 (D115) |
| Target architecture | [architecture-target.md](architecture-target.md) - deferred to S11/S12 |
| Authority | [decisions.md](decisions.md) outranks this document; where they disagree, the decision log wins |

This document describes the system that actually ships in v1. The original
service-based proposal (one Android app + one ASP.NET Core backend + one relational
database) is preserved in [architecture-target.md](architecture-target.md). It is a
design target, not current behaviour: v1 has **no server** (D10) and **no login**
(D34).

## 1. Architecture overview

The app is a single Kotlin/Jetpack Compose Android application. Everything - UI,
domain rules, SMS parsing, statement reconciliation, storage, backup and export - runs
on the device. There is no backend process, no network API and no SQLite/Room
database.

```text
+---------------------------------------------------------------+
| UI layer                     app/.../ui/                       |
| Compose screens + ViewModels, navigation, theme tokens         |
| tree, transactions, detail, add, bulk, search, reconcile,     |
| accounts, terms                                                |
+------------------------------+--------------------------------+
                               | state / events
+---------------------------------------------------------------+
| Domain model                 app/.../model/                    |
| Transaction, Direction, Category, SourceSms, ParseStatus,      |
| PaymentSource, PeriodSelection, Summary, Scope, ...            |
+------------------------------+--------------------------------+
                               | repository + pure logic
+---------------------------------------------------------------+
| Data layer                   app/.../data/                     |
| AppGraph (composition root), TransactionRepository,            |
| sms, imports, reconcile, accounts, backup, export, storage    |
+------------------------------+--------------------------------+
                               | JSON snapshot / SAF

+---------------------------------------------------------------+
| Device storage                                                 |
| Versioned atomic JSON snapshot in app files dir (D10);         |
| Android Auto Backup; user-linked backup document via SAF (D28) |
+---------------------------------------------------------------+
```

No network calls are made by the app itself. Backup writes to a user-selected
Storage Access Framework document (typically in Google Drive) without a Google OAuth
client (D60).

## 2. Components and responsibilities

### 2.1 App entry and composition

| Component | Responsibility |
|---|---|
| `MainActivity` | Hosts Compose content and triggers `AppGraph` initialisation from the first screen so a large snapshot never blocks the first frame. |
| `ExpenseManagerApplication` | Application class; composition root is initialised lazily. |
| `data/AppGraph.kt` | Tiny composition root: wires repository, SMS import coordinator, backup manager, categories, accounts, import cutoff and the reconcile draft store. A fresh install starts empty - no mockup fixtures are seeded. |
| `TransactionRepository` | The data seam. Screens depend on this interface (`summary`, `transactions`, `transaction`, `patch`, `delete`, `addAll`, `clearAll`, `snapshot`, `restoreAll`), not on file formats. |

### 2.2 UI layer

- `ui/nav/AppNavHost.kt` owns navigation (Navigation Compose). The start destination is
  the Tree; there is no login screen (D34). Routes cover Tree, Transactions,
  category-scoped Transactions, Transaction Info, Add Transaction, Bulk Import, Search,
  Reconcile, Accounts and Terms.
- Screen packages pair a Compose screen with a ViewModel: `tree`, `transactions`,
  `detail`, `add`, `bulk`, `search`, `reconcile`, `accounts`, `terms`.
- `ui/components` holds shared controls (rows, total ring, header, icons, money text,
  category badge); `ui/charts` holds the category donut and trend bars; `ui/format`
  holds Indian money and date formatting.
- `ui/theme` holds `Color.kt`, `Type.kt`, `Dimens.kt` and `Theme.kt`: the Material 3
  palette (D12, D100), Manrope type scale, spacing/radius/size tokens and the theme.
  Screens use tokens, not hard-coded colours or sizes.

### 2.3 Domain model

`model/` contains plain Kotlin types with no Android dependencies:

| Type | Meaning |
|---|---|
| `Transaction` | A stored row: amount, merchant, direction, category, payment source, timestamp, notes, optional SMS provenance and dedup identity. |
| `Direction` | Exactly two values: **Expense** and **Non Expense**. `Income` is a category, never a direction. Refunds contribute nothing to any total. |
| `PaymentSource` | Where the money moved: an account (bank + instrument + last4), cash or wallet. |
| `Category` / `CategoryTotal` | The category catalogue and per-category aggregates used by the tree and charts. |
| `SourceSms` | SMS provenance for an imported row, including the deterministic fingerprint (SMS-09) and sender/time metadata. |
| `ParseStatus` | Includes `NEEDS_REVIEW`: rows shown but never auto-categorised (AC-11). |
| `Summary`, `PeriodSelection`, `Scope` | Aggregation shapes and the All / year / month period model (TREE-06). |
| `Institution`, `Instrument`, `AppZone` | Supported institutions, account instrument kinds and app-wide constants. |

### 2.4 Data layer

| Package / component | Responsibility |
|---|---|
| `data/sms` | `SmsInboxReader` reads only candidate transaction messages with the user's consent (SMS-04); `SmsParser` parses supported bank templates; `SmsImporter` / `SmsImportCoordinator` apply duplicate prevention and import policy; `SmsRepair` handles the one-time stored-row repair; `SmsScanStore` remembers scan state; `SmsCorpus` holds anonymised fixtures. |
| `data/imports` | `HistoricImporter` replaces the file range through the chosen month only; `BulkImportMatcher` and the bulk flow append without a month prompt; `TableReader` reads spreadsheet-like input; `ImportCutoffStore` records the historic cutoff. |
| `data/reconcile` | PDF statement reading and reconciliation. `PdfStatementReader` uses PdfBox-Android; `StatementDetector` selects the profile; `HdfcSavingsParser`, `HdfcCardParser`, `IciciSavingsParser`, `IciciCardParser`, `SbiSavingsParser` parse statements; `StatementVerdict` / `StatementOffending` enforce completeness controls; `IdentityGate` blocks rows without a resolved account; `StatementReconciler` and `MerchantSimilarity` match statement rows to app rows. |
| `data/accounts` | `AccountCatalogue` and `AccountResolver` resolve accounts to `bank | SAVINGS or CREDIT_CARD | last4`; `AccountNumbers`, `AccountRetirement` and `SuffixMatch` manage masked suffixes and retirement. |
| `data/storage` | `TransactionFileStorage` / `TransactionSnapshot` / `TransactionCodec` implement the versioned atomic JSON snapshot; `ReconcileDraftFileStorage` / `ReconcileDraftSnapshot` persist an in-progress reconcile batch (D76). |
| `data/backup` | `CreateBackupDocument` and `DriveBackupManager` write a copy after repository changes to a user-selected SAF document; the document is backup-only, while restoring uses Import Transactions or Bulk. Android Auto Backup covers reinstall (D28). |
| `data/export` | `TransactionExports` formats copy/Excel/PDF rows consistently (D88, D89); `XlsxWriter` writes Excel without POI; `PdfExporter` is a pure Kotlin PDF 1.4 writer. |
| `data/Categories`, `CategoryStore`, `Institutions`, `SourceAccount`, `Fixtures`, `FakeTransactionRepository` | Catalogue, preference-backed stores, institution/source definitions, test fixtures and the fake repository used by screens/tests. |

## 3. Persistence and runtime model

- **Primary store:** a versioned JSON snapshot in the app's files directory (D10).
  `TransactionFileStorage` writes to a sibling temp file, flushes with `fsync`, then
  renames over the real file; a crash mid-write leaves the previous snapshot intact.
- **Reconcile draft:** a separate versioned JSON snapshot so leaving the Reconcile
  screen and returning from Accounts does not lose the batch (D76).
- **Small settings:** stored in `SharedPreferences` (`expense_manager`) and preference
  stores (demo flag, import cutoff, category/account state).
- **Backup:** Android Auto Backup covers reinstall; when the user links a backup
  document through SAF, the same snapshot is written there after mutations (D28).
  Restoring data uses Import Transactions or Bulk; a hidden JSON restore remains for
  older snapshots.
- **Build/run:** one debug APK sideloaded to a device or emulator; minSdk 26, target
  and compile SDK 37.

## 4. End-to-end flows

### 4.1 SMS import

1. The user grants SMS permission; `SmsInboxReader` selects candidate transaction
   messages only - unrelated messages are never retained (SMS-04).
2. `SmsParser` identifies supported sender/institution templates and extracts amount,
   merchant, date/time (with year), direction and masked account suffix when present.
3. OTP and marketing traffic is rejected (SMS-04); unknown merchants/categories are
   still imported and flagged `NEEDS_REVIEW` (AC-11).
4. `SmsImporter` deduplicates by deterministic fingerprint and transaction attributes
   (SMS-09, AC-10); re-importing the same batch is idempotent.
5. Rows persist through `TransactionRepository` into the JSON snapshot.

### 4.2 Manual and bulk input

- Add Transaction opens from the Tree/list with amount, merchant, category, direction
  (Expense / Non Expense), source, date/time and notes.
- Bulk Import appends rows with no month prompt or replacement; if rows already exist
  it warns and offers skip/add.

### 4.3 Historic import

`HistoricImporter` replaces the file range through the chosen month only; later
months are untouched. Historic duplicate rows are intentional and are not deduped
(D52).

### 4.4 Statement reconciliation

1. The user picks a bank/credit-card PDF; `PdfStatementReader` extracts text and
   `StatementDetector` chooses the profile.
2. The profile parser reads statement rows and running balances. `StatementVerdict`
   hard-blocks the mismatch Excel when a savings balance chain is invalid or a card
   has any unparsed `date|time` line.
3. `IdentityGate` requires every bank/card row to resolve to
   `bank | SAVINGS or CREDIT_CARD | last4`; unresolved rows block reconciliation.
   Cash and wallet rows are outside reconciliation entirely.
4. `StatementReconciler` matches statement rows to app rows using date, time,
   amount, account/suffix and merchant similarity; probable matches are included in
   the mismatch export with a note.
5. The mismatch Excel has ten columns, `CATEGORY = Uncategorized`, and marks card
   payments and own-account transfers as Non Expense.

### 4.5 Aggregation and export

- The Tree aggregates All, year and month totals (TREE-06); refunds contribute
  nothing; `Income` is a category.
- List, category and search views share filters and export through clipboard, Excel
  (`XlsxWriter`) and PDF (`PdfExporter`), all using the same row formatting.

## 5. Technology stack

| Area | Choice |
|---|---|
| Language / platform | Kotlin on Android, minSdk 26, target/compile SDK 37 |
| Build | Gradle 9.6, AGP 9.5.2 with built-in Kotlin (no `kotlin-android` plugin), Compose compiler plugin |
| UI | Jetpack Compose (BOM 2026.11.01), Material 3, Navigation Compose, lifecycle ViewModels |
| Persistence | `kotlinx.serialization` JSON snapshots, `SharedPreferences`; no Room/SQLite |
| PDF input | PdfBox-Android |
| PDF/Excel output | Pure Kotlin `PdfExporter` and `XlsxWriter` (no POI) |
| Tests | JUnit 4 + `kotlinx-coroutines-test`; pure parsing/matching logic kept in `data/` and `model/` |
| CI | Local Jenkins controller runs the four gates (tests, ktlint, Android Lint errors-only, debug APK) plus SonarQube analysis; see `docs/pipeline.md` |

## 6. Product invariants enforced by this architecture

- India only: `en-IN`, INR with Indian digit grouping, +91 phone input.
- No login gate; the app opens on the Tree.
- Direction is exactly Expense and Non Expense; `Income` is a category.
- Refunds contribute nothing to any total.
- Every bank/card row resolves to `bank | SAVINGS or CREDIT_CARD | last4` before
  reconciliation; unresolved rows block it.
- Statement completeness hard-blocks the mismatch Excel.
- Historic import replaces through the chosen month only; bulk import appends.
- Timestamps always include the year.
- A missing `last4` cannot be derived from an SMS; it must come from the bank.

## 7. Deferred target and known limitations

- The ASP.NET Core backend, REST API, OTP/JWT authentication and relational database
  remain the long-term target in [architecture-target.md](architecture-target.md) and
  are deferred to S11/S12. `docs/api-contract.md` fixes the seam between the on-device
  implementation and that future backend.
- Current caveats (unsupported SBI card statements, partial statement controls,
  clockless rows, account disambiguation and others) are listed under *Known
  limitations* in [progress.md](progress.md).
