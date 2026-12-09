---
name: Statement Profile
description: Add or fix a bank/credit-card PDF statement profile (SBI, ICICI, HDFC) — parser, completeness control, fixtures and reconciliation wiring
---

# Add a statement profile

Use when the user supplies a new bank statement PDF, asks for SBI/ICICI support, or
reports that a statement parser misses or misreads rows.

## Before writing code

- Read `docs/decisions.md` D64, D67, D68, D69 and the "Known gaps" rows about
  unsupported banks.
- Read `data/reconcile/StatementModels.kt`, `StatementDetector.kt`,
  `PdfStatementReader.kt` and an existing parser (`HdfcSavingsParser.kt` or
  `HdfcCardParser.kt`) end to end.
- **Never commit a real statement.** It contains the account, name, address and full
  transaction history. Extract text locally, then rebuild the fixture from synthetic
  `StatementWord`s in the test, as `HdfcSavingsParserTest` does.

## Workflow

1. **Dump the layout first.** Read the PDF with PdfBox and print each page's words with
   their x/y coordinates. Identify:
   - the account/card number anchor (`Account No`, `Credit Card No`),
   - the statement period anchor,
   - the date column x-range and format,
   - amount columns and whether debits/credits are separate or signed,
   - the running-balance column (savings) or the `date|time` transaction-line shape
     (card).
2. **Add the model.** Extend `StatementKind` with the new kind and set the correct
   `bank` in `ParsedStatement` — `ReconcileSession` matches the account on
   `bank + kind + last4`, and the default is `"HDFC"`.
3. **Write the parser** as `XxxSavingsParser` / `XxxCardParser` returning
   `ParsedStatement?`:
   - return `null` when the anchor or period cannot be read,
   - count unreadable rows in `skipped`,
   - set `control = StatementControl(...)` from an independent check.
4. **Completeness control (hard gate, D69).**
   - Savings: every row's closing balance must equal previous balance ± amount. A break
     means `ok = false` with the first failing row in `detail`.
   - Card: every line matching the transaction pattern must produce a row; report the
     expected vs parsed count. Do not trust header totals.
5. **Wire detection.** `StatementDetector.parse` currently routes on HDFC-specific text.
   Add an unambiguous marker per bank and test both directions (HDFC must not be
   captured by the new branch).
6. **Fixture and tests.** Build synthetic word lists in
   `app/app/src/test/.../data/reconcile/XxxParserTest.kt`:
   - a clean statement with wrapped narrations and multi-page rows,
   - a broken balance chain / missing line that must set `ok = false`,
   - the account last-4 and period assertions.
7. **Reconcile test.** Add a case to `StatementReconcilerTest` proving rows match the
   confirmed account and that an unconfirmed account still produces the
   "not confirmed" error.
8. **Docs.** Add a `Dxx` decision row and timeline entry, update `progress.md` (release
   note + known gaps), and note the sample source. Then run the full suite.

## Verify

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Then install on the device and reconcile the real PDF for one month: parsing must show
every row, completeness must be "complete", and coverage must reach 100% after the
mismatch Excel is imported.

## Do not

- Do not relax the balance chain or line count to make a statement pass.
- Do not guess a bank from the file name; use statement text.
- Do not add the bank to `StatementDetector` before its parser returns a valid
  `ParsedStatement`.
- Do not derive a missing `last4` from anything other than the statement header.
