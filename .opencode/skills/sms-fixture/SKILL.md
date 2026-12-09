---
name: SMS Fixture
description: Add or fix SMS parsing for a bank template — anonymised corpus entry, parser change, focused and full tests, and the one-time repair when stored rows change
---

# Add or fix an SMS template

Use when a real SMS did not import, parsed with wrong fields, or a new sender/format
needs support.

## Rules that never bend

- Direction has exactly two values: Expense and Non Expense. `Income` is a category.
- Refunds are Non Expense and contribute nothing to totals.
- Read only fields present in the message. A missing merchant becomes
  `Unknown merchant`; a missing time becomes `00:00`; either one sets
  `ParseStatus.NEEDS_REVIEW`. Never infer from unrelated text.
- Account suffix comes only from an explicit mask (`ending 2205`, `XX2205`). Never
  invent one.

## Workflow

1. **Capture the raw text.** Ask for the SMS body verbatim (sender + text + received
   time). Do not copy it into a commit unchanged:
   - replace names, merchants and references with plausible fakes of the same shape,
   - keep punctuation, currency symbols, spacing and date format exactly,
   - keep the amount digits but change them to round test values only if the format is
     preserved.
2. **Add a corpus entry** in `data/sms/SmsCorpus.kt`:
   - id convention `sms_<bank>_<feature>` (e.g. `sms_sbi_upi_debit`),
   - sender from the supported list in `SmsParser.senderInstitutions`; add aliases
     there only if genuinely observed,
   - `receivedAt` through the existing `at(...)` helper.
3. **Write assertions first** in `SmsParserTest`:
   amount minor units, direction, instrument, merchant, category id, institution id,
   suffix, `occurredAt`, `parseStatus`, reference and `dedupKey`.
4. **Change the parser minimally** — a new amount/date/suffix regex or merchant
   cleanup, not a rewrite. Keep the fall-through behaviour for unknown text.
5. **Run focused, then full:**

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest --tests "*SmsParserTest" --console=plain
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

6. **Stored rows only.** If the change affects rows that already exist (suffix or
   timestamp), add a one-time repair in `SmsRepair` with a new preference key, copying
   only the corrected fields and leaving amounts, notes, categories and edits alone.

## Do not

- Do not hard-code personal data, real phone numbers, UPI IDs or full account numbers.
- Do not test against `LocalDateTime.now()`; use fixed IST instants.
- Do not widen a regex until the old fixtures still pass.
- Do not import promotional, OTP or personal messages — `SmsImportPolicy` decides that.
