# Jira backlog — completed work

**Created.** Every item below exists in Jira space **LAB** (AI-Lab Team), labelled
`expense-manager`. The crosswalk at the end maps each local ID to its `LAB-nn` key.

Purpose: give the work already shipped a home in Jira, so the backlog matches the app
before new features are added. Source material is `docs/progress.md` (34 releases,
0.1.2 → 0.16.3), `docs/decisions.md` (D01–D73) and `docs/requirements.md`.

Stories are written as delivered behaviour, not as changelog entries, so the board
reads as a product backlog rather than a commit log. Every story shipped, so all of
them land as **Done** with the release that carried them.

## Numbering

`F01`…`F11` are features; `F01-S01`… are stories. These local IDs are stable and are
recorded against the Jira key once issues exist, so this file stays useful after the
import.

The feature level is modelled as **Epic** unless the project turns out to have a
**Feature** issue type (Premium/Advanced Roadmaps). Decided after sign-in.

## Features

| Local | Feature | Stories | Covered by |
| --- | --- | --- | --- |
| F01 | Foundation and design system | 5 | S1–S3, 0.8.0–0.9.1, 0.10.0 |
| F02 | SMS ingestion and parsing | 8 | S9, 0.1.4–0.6.0, 0.15.2 |
| F03 | Home tree and totals | 6 | S6, 0.3.0–0.4.0, 0.8.0, 0.9.0 |
| F04 | Transaction list, search and filter | 4 | S7, 0.5.0 |
| F05 | Transaction detail and editing | 4 | S8, 0.3.0, D43, D55 |
| F06 | Manual add and bulk entry | 3 | 0.4.0, D34, D61 |
| F07 | Historic import | 6 | 0.8.1, 0.11.0–0.12.0, 0.14.1, D50–D54 |
| F08 | Exports | 5 | 0.5.0, 0.7.0, D42, D69 |
| F09 | Persistence, backup and restore | 6 | 0.2.0–0.3.0, 0.14.0, D28, D60, D62 |
| F10 | Statement reconciliation | 7 | 0.15.0–0.15.3, D64–D67 |
| F11 | Accounts and identity gate | 6 | 0.15.2, 0.16.0–0.16.3, 0.17.13, D66, D68, D70, D71, D97 |
| F12 | Backend API (S11) | 6 | Pending, v0.19.0 |
| F13 | Sync (S12) | 5 | Pending, v0.19.0 |
| F14 | ICICI and SBI statement profiles | 7 | 0.17.4–0.17.11, D86, D91, D92, D94, D95 |
| F15 | Play Store readiness | 4 | Pending, v0.18.0 |
| F16 | Reconciliation session retention | 4 | Pending, v0.17.0 |
| F17 | Statement completeness reporting | 4 | 0.17.12, D85, D93, D96 |

## F01 — Foundation and design system

| Local | Story | Shipped |
| --- | --- | --- |
| F01-S01 | App builds as a native Kotlin/Compose Android project and runs on a device | S2 |
| F01-S02 | Colour, type and spacing exist as theme tokens rather than hard-coded values | S3 |
| F01-S03 | Shared components — gradient header, chips, money text, total ring — render from the tokens | S3, 0.8.0 |
| F01-S04 | Approved palette applied: `#DBEAFE` canvas, `#60A5FA → #3B82F6` header, Manrope type | 0.9.0, 0.9.1 |
| F01-S05 | Startup never blocks the first frame; loaders are centred and the app opens immediately | 0.10.0 |

## F02 — SMS ingestion and parsing

| Local | Story | Shipped |
| --- | --- | --- |
| F02-S01 | Bank SMS is read from the device inbox with a permission disclosure and sender filter | S9, S10 |
| F02-S02 | Inbox scanning starts at 1 January 2024 and drops orphaned provider rows | 0.1.4, 0.1.5 |
| F02-S03 | Supported institution templates parse into transactions with amount, merchant, date and direction | S9 |
| F02-S04 | Incremental scans resume from a watermark with a five-minute overlap | D57 |
| F02-S05 | Direction is position-aware, so "debited … X credited" stays an expense | 0.4.0 |
| F02-S06 | Merchant extraction reads labels, `Info:` sections, UPI handles and aggregator prefixes | 0.3.0, 0.6.0 |
| F02-S07 | Timestamps always carry the year, including `dd/MMM/yyyy` sources | D58, D65 |
| F02-S08 | Startup repair re-parses non-edited rows while preserving user edits, amounts and deletions | 0.3.1, 0.4.0, 0.15.2 |

## F03 — Home tree and totals

| Local | Story | Shipped |
| --- | --- | --- |
| F03-S01 | Home shows All → year → month with expand and collapse | S6 |
| F03-S02 | Each level shows an aggregate total for its period | S6 |
| F03-S03 | A Years/Categories toggle adds all-time category totals with an All/year/month selector | 0.3.0, 0.4.0 |
| F03-S04 | Refunds contribute nothing to any total | 0.13.0 |
| F03-S05 | Home totals are rounded and symbol-free | D43 |
| F03-S06 | Trends bar chart and category donut visualise the same data | 0.8.0 |

## F04 — Transaction list, search and filter

| Local | Story | Shipped |
| --- | --- | --- |
| F04-S01 | Selecting a period opens a list with header, rows and an empty state | S7 |
| F04-S02 | Global search matches merchant, description, category, notes, amount and date | 0.5.0 |
| F04-S03 | Filtering supports direction, category, inclusive date range, amount range and needs-review | 0.5.0 |
| F04-S04 | A "Filtered — N" banner makes the active filter visible, and exports follow it | 0.5.0 |

## F05 — Transaction detail and editing

| Local | Story | Shipped |
| --- | --- | --- |
| F05-S01 | Detail shows the summary card, institution row, notes and the read-only source SMS | S8 |
| F05-S02 | Direction offers exactly two values, Expense and Non Expense | 0.13.0 |
| F05-S03 | Source, date-time and tag are editable, not just derived from the SMS | D41, 0.7.0 |
| F05-S04 | A category can be created from the edit sheet and is selected automatically | 0.3.0 |

## F06 — Manual add and bulk entry

| Local | Story | Shipped |
| --- | --- | --- |
| F06-S01 | A transaction can be added by hand with amount, merchant, category, direction and notes | 0.4.0 |
| F06-S02 | Add is reachable from the tree and the list toolbar | 0.5.0 |
| F06-S03 | Bulk entry appends rows, warns when rows already exist, and never prompts for a month | D61 |

## F07 — Historic import

| Local | Story | Shipped |
| --- | --- | --- |
| F07-S01 | CSV and XLSX files import with `PLACE`/`DESC` and `ACCOUNT` header detection | 0.8.1 |
| F07-S02 | Choosing a month/year cutoff replaces the file range through that month and leaves later months alone | 0.11.0 |
| F07-S03 | A numeric `DATE` column is reconciled with `MONTH` so rows land in the right period | 0.12.0 |
| F07-S04 | The workbook's 27 categories replace the seeded twelve, with renames applied | D54 |
| F07-S05 | Re-importing removes phantom rows left before the file range by the old misparse | 0.14.1 |
| F07-S06 | Historic duplicate rows are preserved by design | D52 |

## F08 — Exports

| Local | Story | Shipped |
| --- | --- | --- |
| F08-S01 | Visible rows copy to the clipboard as TSV | 0.5.0 |
| F08-S02 | Filtered rows export to Excel through the system picker | 0.5.0 |
| F08-S03 | Filtered rows export to PDF through the system picker | 0.5.0 |
| F08-S04 | Copy, Excel and PDF share the same ten columns | 0.7.0 |
| F08-S05 | The reconciliation mismatch workbook uses ten columns, `CATEGORY = Uncategorized`, and marks probable matches in a note | D69 |

## F09 — Persistence, backup and restore

| Local | Story | Shipped |
| --- | --- | --- |
| F09-S01 | Data persists to an atomic local JSON snapshot that survives restarts | 0.2.0 |
| F09-S02 | Android Auto Backup covers the snapshot and preferences | 0.2.1 |
| F09-S03 | A linked SAF/Drive document is written after every import, edit and delete, with a debounce | 0.2.2 |
| F09-S04 | The linked file is a live `.xlsx` mirror of all rows | 0.14.0 |
| F09-S05 | Export/import backup is available, with a hidden JSON restore as a safety net | 0.2.1, D62 |
| F09-S06 | The backup prompt appears once on first load and is excluded from Auto Backup | 0.3.0 |

## F10 — Statement reconciliation

| Local | Story | Shipped |
| --- | --- | --- |
| F10-S01 | A duration is chosen, several PDFs selected, and one combined mismatch workbook produced | 0.15.0 |
| F10-S02 | HDFC savings statements parse only with a valid running-balance chain | 0.15.0 |
| F10-S03 | HDFC card statements parse only when every `date\|time` line is accounted for | 0.15.0 |
| F10-S04 | Card payments match an existing Non Expense row of the same amount within two days | 0.15.1 |
| F10-S05 | A card payment matches only the same card, or a suffixless credit-card row | 0.15.3 |
| F10-S06 | Statement incompleteness hard-blocks the mismatch workbook | D69 |
| F10-S07 | Results report coverage, and re-running the same statements confirms 100% | D69 |

## F11 — Accounts and identity gate

| Local | Story | Shipped |
| --- | --- | --- |
| F11-S01 | A one-time repair copies account suffixes and parsed timestamps into existing SMS rows | 0.15.2 |
| F11-S02 | The account catalogue supports add, rename and remove; manual add needs bank, type and last 4 | 0.16.1 |
| F11-S03 | Every bank or card row resolves to `bank \| kind \| last4`; unresolved rows block matching | 0.16.0 |
| F11-S04 | The resolve screen lists each affected row with a checkbox and a type label | 0.16.1 |
| F11-S05 | Each resolve row shows its source SMS, expanded by default, collapsible on demand | 0.16.2, 0.16.3 |
| F11-S06 | Card sources display as `HDFC Card 2205` | 0.16.1 |

## Resolved

1. **Feature level is `Epic`** — space LAB offers Epic, Story, Bug, Task, Subtask. No
   `Feature` work type (it needs Premium and the Advanced Roadmaps hierarchy).
2. **Space** `LAB` — "AI-Lab Team", team-managed, key permanent.
3. **Required fields** are only summary, work type, space and reporter. No custom
   fields, so no field mapping to maintain.
4. **No Jira versions** — the release number lives in each story's description instead.

## Pending — created as To Do

Epics here are kept as their story tables even after they close. F12, F13 and F15 are still
To Do, and F14, F16, F17, F18 and F19 are Done; each section below records how it closed.

### F12 — Backend API (S11)

| Local | Story | Jira |
| --- | --- | --- |
| F12-S01 | Implement the API contract endpoints from `docs/api-contract.md` | LAB-73 |
| F12-S02 | Issue real OTPs and JWT sessions over the login flow | LAB-74 |
| F12-S03 | Persist transactions server-side with the app's model | LAB-75 |
| F12-S04 | Contract tests cover every endpoint the app calls | LAB-76 |
| F12-S05 | Local run and deployment configuration | LAB-77 |
| F12-S06 | Decide backend architecture: hosting, database, auth and cost | LAB-107 |

`F12-S06` is sequenced first despite its number: implementation should not start until
those choices are recorded as decisions.

### F13 — Sync (S12)

| Local | Story | Jira |
| --- | --- | --- |
| F13-S01 | HTTP repository implementing `TransactionRepository` against the backend | LAB-79 |
| F13-S02 | Local cache replacing the JSON snapshot | LAB-80 |
| F13-S03 | Offline-first sync with retry and conflict resolution | LAB-81 |
| F13-S04 | One-time migration from the JSON snapshot | LAB-82 |
| F13-S05 | Surface sync state in the UI | LAB-83 |

### F14 — ICICI and SBI statement profiles

Release target v0.17.0, labelled `v0.17.0`. ICICI savings and card shipped in v0.17.4, SBI
savings in v0.17.8 and the SBI card in v0.17.9 — every profile in the story is built. The
card's number prints as `XXXX XXXX XXXX XX55`, so its four digits are asked for once and the
two it reveals are used to recognise the account (D90, D92).

Both SBI profiles were verified on the device at v0.17.11, which closed the last two stories;
all eight issues in this epic are **Done** in Jira. Three defects surfaced during that
verification and were fixed in the same feature, not carried as follow-ups:

- v0.17.10 (D94): the reader took PdfBox text in content-stream order, so the SBI savings
  account header `CIF Number : 80324478440` was read as `Number :CIF` and the file was
  reported as an unsupported layout. It now extracts in visual order and keeps a word's box
  as the extent of its characters.
- v0.17.11 (D95): matching compared a statement's printed digits with an SMS suffix one way
  only, and compared merchants by whitespace-separated words. An SBI card row carried `55`
  against the SMS `9555`, and an SBI card SMS writes the payee as one word, so 32 exact rows
  were all reported as *possible* matches. The saved statement now reconciles at 35 matched,
  1 possible, 1 missing of 37 rows.

| Local | Story | Jira | Status |
| --- | --- | --- | --- |
| F14-S01 | ICICI savings profile with a running-balance completeness check | LAB-85 | Done |
| F14-S02 | ICICI credit-card profile covering every transaction line | LAB-86 | Done |
| F14-S03 | SBI savings profile with a running-balance completeness check | LAB-87 | Done |
| F14-S04 | SBI credit-card profile covering every transaction line | LAB-88 | Done |
| F14-S05 | Anonymised fixtures and parser tests per profile | LAB-89 | Done |
| F14-S06 | Extend the identity gate and account catalogue to the new banks | LAB-90 | Done |
| F14-S07 | Wire the new profiles into the statement picker and reconciliation | LAB-91 | Done |

### F15 — Play Store readiness

SMS permission is a restricted Play permission, so review approval gates any release.

| Local | Story | Jira |
| --- | --- | --- |
| F15-S01 | Declare and justify READ_SMS in the Play Console | LAB-93 |
| F15-S02 | Produce a signed release build and Play-compatible bundle | LAB-94 |
| F15-S03 | Publish privacy policy and terms copy linked from the app | LAB-95 |
| F15-S04 | Verify backup restore on a clean install | LAB-96 |

### Pending epics

| Local | Epic | Jira | Release |
| --- | --- | --- | --- |
| F12 | Backend API (S11) | LAB-72 | v0.19.0 |
| F13 | Sync (S12) | LAB-78 | v0.19.0 |
| F15 | Play Store readiness | LAB-92 | v0.18.0 |

### F16 — Reconciliation session retention

Closed at **v0.17.0**. It closes the two 2026-12-04 gaps: the batch is not kept across
navigation (D69), and opening Menu → Accounts discards the resolve session (D70).

| Local | Story | Jira | Status |
| --- | --- | --- | --- |
| F16-S01 | The reconciliation batch survives navigating away and back | LAB-98 | Done |
| F16-S02 | Opening Accounts mid-reconcile does not discard the resolve session | LAB-99 | Done |
| F16-S03 | An unfinished batch survives app restart and process death | LAB-100 | Done |
| F16-S04 | Coverage can be rerun against the retained batch | LAB-101 | Done |

### F17 — Statement completeness reporting

Closed at **v0.17.12** (epic LAB-102). It explains a rejection instead of only blocking,
and breaks coverage down per statement. Two of its four stories needed no code: they had
shipped under D85 and D92/D93 and were never transitioned, which is why the epic still
looked open after v0.17.0. Only F17-S02 was actually unbuilt.

| Local | Story | Jira | Status |
| --- | --- | --- | --- |
| F17-S01 | Each selected statement shows a completeness verdict before matching starts | LAB-103 | Done |
| F17-S02 | A rejected statement names the failed check and the offending row | LAB-104 | Done |
| F17-S03 | Results show a per-statement coverage breakdown | LAB-105 | Done |
| F17-S04 | Skipped and unsupported files are listed with a reason | LAB-106 | Done |


### F18 - Green accent and multi-colour category markers

Shipped in **v0.17.15** (epic LAB-112), with the green withdrawn in **v0.17.16**. A
visual round requested on 2026-12-13: the controls turn green, the category glyphs and
the trend bars stop being one blue, the All Transactions ring shrinks, and the launcher
icon becomes the supplied rupee mark. D99 was the rule behind it - green means press,
blue means selected - and it reversed D47's control colour only, not its structure.

The green did not survive a device check, so D100 put the controls and the ring back to
blue while keeping everything else from the round. F18-S01 and F18-S03 are therefore the
two stories that changed colour twice; their Jira descriptions record the green, and
LAB-113 carries a comment with the reversal.

| Local | Story | Jira | Status |
| --- | --- | --- | --- |
| F18-S01 | Controls are green `#15803D` while a selected row stays blue | LAB-113 | Done |
| F18-S02 | Every category glyph carries its own colour on every screen | LAB-114 | Done |
| F18-S03 | The trend bars use one colour per year and the total ring is smaller | LAB-115 | Done |
| F18-S04 | The launcher icon is the rupee-cycle mark on a white field | LAB-116 | Done |
| F18-S05 | The green is withdrawn: controls and the ring return to blue `#1D4ED8` | LAB-117 | Done |

Building F18-S02 exposed a palette defect worth recording: `chartPalette` had 28
colours for 28 categories plus `Uncategorized`, so Maintenance and Uncategorized shared
`ChartSlate`. A 29th colour, `ChartRust`, now carries Maintenance and the grey stays
with "unknown". `CategoryPaletteTest` fails if two built-in categories ever share a
colour again.

F18-S05 also corrected D99's arithmetic. D99 justified the green with "the old control
blue was 3.68:1 with white", but 3.68:1 is `#3B82F6` - the *filled* buttons and the
header chip - while the `BrandBlue` `#2563EB` the text buttons used was 5.17:1 and
already cleared AA. The green never fixed a contrast failure; it unified two blues that
disagreed. `#1D4ED8` unifies them at 6.70:1, and `CategoryPaletteTest` pins all three
ratios so the figure cannot drift back.

### F19 — Year visibility on Home (hidden years)

Drafted 2026-12-18 from the "Hide years from Home roll-ups" cycle. Logged in Jira on
2026-12-19 (epic `LAB-119`, five stories) after the Human Tech Lead approved the
requirement/story set and Q1–Q9 (D130). Requirement IDs `HIDE-01`–`HIDE-15` and
acceptance criteria `AC-13`–`AC-20` are in `docs/requirements.md` §10; D129 and the
amended D19/D21/D45/D62 are in `docs/decisions.md`. Shipped in **v0.17.17** (commit
`aa418d9`, tag `expense-manager-v0.17.17`); all six issues are Done (verified 2026-12-22).

| Local | Story | Jira | Status |
| --- | --- | --- | --- |
| F19-S01 | Per-year Hide action on the Home tree, "Hidden years" section, and Show/Unhide restore (HIDE-01, HIDE-06, HIDE-07; AC-13, AC-15) | LAB-121 | Done |
| F19-S02 | Hidden years excluded from the Home tree, Trends yearly bar chart, All total and Categories totals/donut (HIDE-02, HIDE-03; AC-14) | LAB-122 | Done |
| F19-S03 | Hidden years excluded from the All Transactions "All" list and period dropdown; Search and Transaction Info unaffected; hidden year rows are not selectable periods (HIDE-04, HIDE-05, HIDE-14, HIDE-15; AC-14, AC-20) | LAB-123 | Done |
| F19-S04 | Last-visible-year guard and newest-visible-year default expansion when the current calendar year is hidden (HIDE-08, HIDE-09; AC-16, AC-17) | LAB-120 | Done |
| F19-S05 | Hidden-year state persists across restart and backup/restore (older data defaults to visible), stays hidden across imports, edits and reclassifications, and hiding changes no stored transaction (HIDE-10, HIDE-11, HIDE-12, HIDE-13; AC-18, AC-19, AC-20) | LAB-124 | Done |

## Still open

1. Board filter for the product view: `project = LAB AND labels = expense-manager`
   (verified 2026-12-25 after the v0.17.18 hotfix: 125 items, 106 Done, 19 To Do, nothing
   In Progress).
   The 19 To Do items are F12 backend (7 — epic LAB-72, LAB-73…77 and LAB-107), F13 sync
   (6 — epic LAB-78, LAB-79…83), F15 Play Store readiness (5 — epic LAB-92, LAB-93…96) and
   the `LAB-118` SonarQube quality-gate task. The latest release is the v0.17.18 hotfix
   for `F09-B01` (`LAB-125`, Done 2026-12-25; commit `084c58d`, tag
   `expense-manager-v0.17.18`). F19 is the most recent epic to reach
   Done, shipped at v0.17.17 on 2026-12-22 (epic `LAB-119`, stories `LAB-120`–`LAB-124`);
   before it F18 shipped at v0.17.15 and was amended at v0.17.16, F17 closed on
   2026-12-13 at v0.17.12, and F14 the day before when both SBI profiles were verified on
   the device at v0.17.11. The last two defects, `LAB-110` and `LAB-111`, were closed on
   2026-12-14.

   Count each status side separately. The unfiltered query returns at most 100 rows and
   silently drops the rest, so an earlier figure here of "83 Done, 17 To Do" was a sample of
   the first 100 keys rather than the board — the real split was 91 and 18.
2. Known-gap items not yet turned into tickets — for example per-column export
   selection, an import preview with column remapping, and restore/undo for
   soft-deleted rows. These are documented in `docs/progress.md` under Known gaps /
   debt and need a product decision on whether each is wanted at all.

## Defects found while testing

Raised during device testing. `F04-B01` and `F02-B01` came from the v0.17.0 pass on
2026-12-10 and shipped in v0.17.12; `F11-B01` and `F11-B02` were raised 2026-12-13 and
shipped in v0.17.13 and v0.17.14. Those four are Done. `F09-B01` was raised by the Human
Tech Lead on 2026-12-22 against v0.17.17 and fixed in the v0.17.18 hotfix; all five are
Done.

| Local | Defect | Under | Jira | Status |
| --- | --- | --- | --- | --- |
| F04-B01 | Transaction rows in Search and All Transactions omit the year | F04 list/search | LAB-108 | Done |
| F02-B01 | SMS-captured transactions default to 12:00 AM instead of a real time | F02 SMS parsing | LAB-109 | Done |
| F11-B01 | The Source dropdown lists one account once per institution id | F11 accounts | LAB-110 | Done |
| F11-B02 | An empty `Add new accounts?` dialog opens over the untouched Reconcile screen | F11 reconcile | LAB-111 | Done |
| F09-B01 | Linked Drive backup overwrites an existing backup file with SMS-imported data after reinstall (v0.17.17) | F09 backup/Drive | LAB-125 | Done |

`F11-B01` is D97: the picker grouped by the row's institution while labelling from the
confirmed account, so one account stored under `inst_sbi` and `acct_sbi_credit_card_9555`
appeared twice under one name. Raised 2026-12-13 and fixed in v0.17.13.
`F11-B02` is D98: the draft stored an empty account list after a finished run while the
screen tested only for null, so any non-null list opened the dialog and its Cancel could
throw away a batch. Fixed in v0.17.14. Both were closed on the board on 2026-12-14, once
the fixes had been confirmed on device.

`F11-B02` is D98: the add-accounts dialog was seeded from the draft, and a finished run
saves an empty account list, so re-entering Reconcile opened the dialog with nothing in it.
Raised 2026-12-13 and fixed in v0.17.14.

Both `LAB-110` and `LAB-111` are Bugs whose parent could not be set through the MCP tool —
neither at creation (`parent` is accepted but ignored) nor afterwards. They belong under the
F11 epic (`LAB-65`).

`F04-B01` is a formatting rule: `formatRowDate` uses `d MMM`, which is right for a
month- or year-scoped list and wrong for All Transactions and Search.

`F02-B01` needs a decision before code: when a bank body carries no clock time, the row
should use the SMS received time-of-day rather than midnight. The fallback also feeds
duplicate detection (D61), which compares date and time to the minute.

`F09-B01` (2026-12-22, `LAB-125`, Bug, priority High): on v0.17.17 (versionCode 54) after
uninstall/reinstall, granting SMS access populated local data, then the first-run **Google
Drive backup** prompt was pointed at an existing non-empty linked `.xlsx` and its older
content was completely overwritten with the SMS-imported rows. In the v0.17.17 UI the
**Use this Excel file?** dialog warns that the contents will be replaced, but its only
non-cancel action is **Link and overwrite**; there is no restore-from-file or
save-local-as-new choice and no check that the file or local data is non-empty. The
link/overwrite rule is recorded as **D137** (2026-12-22); requirements `BKP-01`–`BKP-07`,
acceptance criteria `AC-21`–`AC-25` and resolved questions Q-BKP1–Q-BKP5 are in
`docs/requirements.md` §11. `LAB-125` was created without a parent (parent assignment
fails through the MCP tool); its natural epic is F09 (LAB-50). Shipped in the **v0.17.18**
hotfix (commit `084c58d`, tag `expense-manager-v0.17.18`, 2026-12-25); `LAB-125` is Done
(verified 2026-12-25).

## Jira crosswalk

Space **LAB**, label `expense-manager` on every item.

| Local | Jira |
| --- | --- |
| F01 (Epic) | LAB-1 |
| F01-S01 | LAB-2 |
| F01-S02 | LAB-3 |
| F01-S03 | LAB-4 |
| F01-S04 | LAB-5 |
| F01-S05 | LAB-6 |
| F02 (Epic) | LAB-7 |
| F02-S01 | LAB-8 |
| F02-S02 | LAB-9 |
| F02-S03 | LAB-10 |
| F02-S04 | LAB-11 |
| F02-S05 | LAB-12 |
| F02-S06 | LAB-13 |
| F02-S07 | LAB-14 |
| F02-S08 | LAB-15 |
| F03 (Epic) | LAB-16 |
| F03-S01 | LAB-17 |
| F03-S02 | LAB-18 |
| F03-S03 | LAB-19 |
| F03-S04 | LAB-20 |
| F03-S05 | LAB-21 |
| F03-S06 | LAB-22 |
| F04 (Epic) | LAB-23 |
| F04-S01 | LAB-24 |
| F04-S02 | LAB-25 |
| F04-S03 | LAB-26 |
| F04-S04 | LAB-27 |
| F05 (Epic) | LAB-28 |
| F05-S01 | LAB-29 |
| F05-S02 | LAB-30 |
| F05-S03 | LAB-31 |
| F05-S04 | LAB-32 |
| F06 (Epic) | LAB-33 |
| F06-S01 | LAB-34 |
| F06-S02 | LAB-35 |
| F06-S03 | LAB-36 |
| F07 (Epic) | LAB-37 |
| F07-S01 | LAB-38 |
| F07-S02 | LAB-39 |
| F07-S03 | LAB-40 |
| F07-S04 | LAB-41 |
| F07-S05 | LAB-42 |
| F07-S06 | LAB-43 |
| F08 (Epic) | LAB-44 |
| F08-S01 | LAB-45 |
| F08-S02 | LAB-46 |
| F08-S03 | LAB-47 |
| F08-S04 | LAB-48 |
| F08-S05 | LAB-49 |
| F09 (Epic) | LAB-50 |
| F09-S01 | LAB-51 |
| F09-S02 | LAB-52 |
| F09-S03 | LAB-53 |
| F09-S04 | LAB-54 |
| F09-S05 | LAB-55 |
| F09-S06 | LAB-56 |
| F10 (Epic) | LAB-57 |
| F10-S01 | LAB-58 |
| F10-S02 | LAB-59 |
| F10-S03 | LAB-60 |
| F10-S04 | LAB-61 |
| F10-S05 | LAB-62 |
| F10-S06 | LAB-63 |
| F10-S07 | LAB-64 |
| F11 (Epic) | LAB-65 |
| F11-S01 | LAB-66 |
| F11-S02 | LAB-67 |
| F11-S03 | LAB-68 |
| F11-S04 | LAB-69 |
| F11-S05 | LAB-70 |
| F11-S06 | LAB-71 |
| F12 (Epic) | LAB-72 |
| F12-S01 | LAB-73 |
| F12-S02 | LAB-74 |
| F12-S03 | LAB-75 |
| F12-S04 | LAB-76 |
| F12-S05 | LAB-77 |
| F13 (Epic) | LAB-78 |
| F13-S01 | LAB-79 |
| F13-S02 | LAB-80 |
| F13-S03 | LAB-81 |
| F13-S04 | LAB-82 |
| F13-S05 | LAB-83 |
| F14 (Epic) | LAB-84 |
| F14-S01 | LAB-85 |
| F14-S02 | LAB-86 |
| F14-S03 | LAB-87 |
| F14-S04 | LAB-88 |
| F14-S05 | LAB-89 |
| F14-S06 | LAB-90 |
| F14-S07 | LAB-91 |
| F15 (Epic) | LAB-92 |
| F15-S01 | LAB-93 |
| F15-S02 | LAB-94 |
| F15-S03 | LAB-95 |
| F15-S04 | LAB-96 |
| F16 (Epic) | LAB-97 |
| F16-S01 | LAB-98 |
| F16-S02 | LAB-99 |
| F16-S03 | LAB-100 |
| F16-S04 | LAB-101 |
| F17 (Epic) | LAB-102 |
| F17-S01 | LAB-103 |
| F17-S02 | LAB-104 |
| F17-S03 | LAB-105 |
| F17-S04 | LAB-106 |
| F12-S06 | LAB-107 |
| F04-B01 | LAB-108 |
| F02-B01 | LAB-109 |
| F11-B01 | LAB-110 |
| F11-B02 | LAB-111 |
| F18 (Epic) | LAB-112 |
| F18-S01 | LAB-113 |
| F18-S02 | LAB-114 |
| F18-S03 | LAB-115 |
| F18-S04 | LAB-116 |
| F18-S05 | LAB-117 |
| F19 (Epic) | LAB-119 |
| F19-S01 | LAB-121 |
| F19-S02 | LAB-122 |
| F19-S03 | LAB-123 |
| F19-S04 | LAB-120 |
| F19-S05 | LAB-124 |
| F09-B01 | LAB-125 |
