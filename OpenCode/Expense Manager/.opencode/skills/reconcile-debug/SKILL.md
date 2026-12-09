---
name: Reconcile Debug
description: Diagnose a blocked or incomplete reconciliation — identity gate, statement completeness, account confirmation, matching thresholds and coverage
---

# Diagnose a blocked reconciliation

Use when reconciliation refuses to run, the mismatch Excel is disabled, or coverage
does not reach 100%.

Work through the stages in order; the first failing stage is the cause.

## 1. Identity gate (before any matching)

`data/accounts/IdentityGate.kt` + `AccountResolver.kt`.

| State | Meaning | Fix |
| --- | --- | --- |
| `EXACT` | bank + kind + last4 confirmed | none |
| `CASH_WALLET` | cash/wallet row | excluded by design |
| `MISSING` | bank known, no last 4 | add the account once the number is known |
| `UNKNOWN` | no catalogue entry | **Menu → Accounts → Add account** |
| `AMBIGUOUS` | two accounts share bank/kind/last4 | rename or remove the duplicate |

A missing `last4` cannot come from an SMS. It must come from the statement, passbook or
net banking. The resolve screen shows each row's SMS; use it to decide savings vs card,
and row-level checkboxes to split a mixed group.

## 2. Statement parse and completeness

If the Excel is disabled, `ParsedStatement.control.ok` is false:

- **Savings:** the running balance chain broke. `detail` names the first row whose
  balance does not equal the previous balance ± amount. Usually a wrapped narration or
  a missed opening balance.
- **Card:** not every `date|time` line became a row. Compare the printed line count with
  `rows.size`; check for pagination headers, international sections and reward columns.
- `skipped > 0` means a date or amount failed to parse. Inspect the raw text with
  `PdfStatementReader` before changing regexes.

Never loosen the control to pass; fix the parser (see the `statement-profile` skill).

## 3. Account confirmation at match time

`ReconcileSession.reconcile` returns
`"Account <BANK> <last4> is not confirmed."` when the statement's
`bank + kind + last4` is not in the catalogue. This is separate from the gate: the
statement itself introduces an account the catalogue has never seen. Confirm it from
the results card, then re-run.

## 4. Matching outcome

Read `ReconcileOutcome`: `parsedRows`, `matched`, `probable`, `missing`.

- **probable** rows are exported with a note, not silently added; a high count usually
  means amount/date/merchant thresholds or a suffix mismatch.
- **missing** rows are genuinely absent from the app — check the statement month range
  against the chosen duration.
- One app row can be claimed by only one statement row across the queue. A duplicate
  pair in the app will leave one statement row unmatched — that is expected.

## 5. Coverage

Coverage = matched / statement rows after importing the mismatch Excel and re-running
the same statements and duration. Anything below 100% at this stage is usually:

- the Excel was imported into the wrong month range,
- duplicate app rows consumed a match,
- or a card payment was imported as Expense instead of Non Expense.

## Reproduce in a test first

Add or adjust a case in `data/reconcile/StatementReconcilerTest.kt` with an in-memory
`AccountDirectory` and transaction list. It is much faster than the device, and it pins
the fix.

## Verify

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```
