**PRODUCT REQUIREMENTS DOCUMENT**

Expense Manager  
Android Application

Functional and non-functional requirements for the four-screen user flow

| **Document attribute** | **Value**                                                                                      |
|------------------------|------------------------------------------------------------------------------------------------|
| Product                | Expense Manager – Android app                                                                  |
| Document type          | Product Requirements Document (PRD) / Functional Requirements Specification                    |
| Version / status       | 1.0 – Draft for review                                                                         |
| Date                   | 23 November 2026                                                                               |
| Source material        | Four user-provided screen references and the stated SMS-based transaction-management objective |
| Primary user           | Individual app user managing personal expenses and income                                      |

**Purpose**

Define the expected behaviour of the Login, Expense Manager, All Transactions and Transaction Info screens, and specify the supporting SMS ingestion and transaction-classification capabilities needed to make the screens work as one end-to-end application.

**Important implementation note**

The app’s central capability depends on accessing financial SMS messages. Android / Google Play treats SMS permissions as highly sensitive and restricts their use. The proposed financial-SMS money-management use case is listed in Google Play policy but is subject to review and approval. This must be validated before committing to a Play Store release.

# 1. Introduction

## 1.1 Product objective

The Expense Manager app will help a user track and review transactions by reading relevant SMS messages, extracting transaction details, identifying the financial institution and account/instrument, classifying the transaction, and presenting the resulting records in a period-based expense hierarchy and transaction list.

## 1.2 In-scope capabilities

- Mobile-number-based sign-in using a one-time password (OTP).

- Consent-driven access to transaction-related SMS messages, subject to Android and app-distribution policy requirements.

- Identification and parsing of supported financial transaction messages.

- Identification of the financial institution and associated account/card/instrument where the SMS contains sufficient information.

- Automatic classification of transaction direction as expense or income, and assignment of a category using available transaction information.

- Aggregation of transaction amounts by month, year and all-time period.

- Navigation from the expense hierarchy to a transaction list and then to an individual transaction record.

- Display of the source SMS as a non-editable informational field on Transaction Info.

## 1.3 Out of scope for this version

- Bank or payment-account integration through open banking, account aggregator, UPI or bank APIs.

- Initiating payments, fund transfers, bill payments or other financial transactions.

- Budget creation and budget-versus-actual views; these are not present in the supplied screen references.

- Split-expense and receipt/photo-attachment features; these are not present in the supplied screen references.

- Web, iOS or desktop applications.

- A final category taxonomy, supported financial-institution catalogue, or detailed filter/export behaviour; these require product-owner decisions.

# 2. User journey and screen sequence

The required primary navigation sequence is:

| **Step** | **Screen**       | **Primary action / outcome**                                                                                                                             |
|----------|------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1        | Login            | The user enters an Indian mobile number, receives an OTP, verifies the OTP and signs in.                                                                 |
| 2        | Expense Manager  | The user sees the expandable All → Year → Month hierarchy and selects a period.                                                                          |
| 3        | All Transactions | The app displays transactions for the selected period, with the period total and transaction rows.                                                       |
| 4        | Transaction Info | The user opens a transaction to review its merchant, amount, category, date/time, institution/account, expense/income designation, notes and source SMS. |

## 2.1 Supporting system flow

1.  After successful login, explain why transaction SMS access is needed and request the applicable permission/consent at the appropriate point in the journey.

2.  On first authorised use, scan the approved SMS history window and process new incoming messages thereafter.

3.  Identify candidate financial transaction messages; ignore unrelated personal messages, OTPs, promotional messages and non-transactional alerts.

4.  Parse the message, detect the financial institution/account, determine debit or credit, assign a category and save the transaction with a link to its source SMS.

5.  Update the period totals and transaction list. When a user opens a row, show the saved transaction and its original SMS content.

# 3. Screen requirements

## 3.1 Screen 1 – Login

Reference: “1. Login_screen”. The screen contains the Expense Manager brand, Welcome back heading, mobile-number field with +91 country code, OTP field, Resend OTP action, Verify & Continue button, security message and Terms & Privacy Policy link.

### Functional requirements

| **ID** | **Requirement**                                                                                                    | **Priority** | **Notes / rule**                                                         |
|--------|--------------------------------------------------------------------------------------------------------------------|--------------|--------------------------------------------------------------------------|
| LOG-01 | Display the Expense Manager brand, welcome message and a brief sign-in explanation.                                | Must         | Use the supplied blue-and-white visual direction.                        |
| LOG-02 | Provide a mobile-number input with India country code (+91) and accept a 10-digit Indian mobile number.            | Must         | Country-code strategy for non-India numbers is a product decision.       |
| LOG-03 | Validate the mobile number before requesting an OTP; show a clear validation message for missing or invalid input. | Must         | Do not silently truncate or alter the entered number.                    |
| LOG-04 | Send an OTP to the validated mobile number and provide clear feedback that the OTP has been sent.                  | Must         | OTP delivery provider and resend limits are implementation choices.      |
| LOG-05 | Provide an OTP input that accepts a six-digit code.                                                                | Must         | The visual reference shows a six-digit OTP.                              |
| LOG-06 | Enable Resend OTP after a configurable cooldown and show the remaining wait time or disabled state.                | Must         | Cooldown duration and retry limits must be configured.                   |
| LOG-07 | Verify the OTP when the user selects Verify & Continue.                                                            | Must         | Show invalid, expired and server/network error states.                   |
| LOG-08 | On successful verification, establish the authenticated session and navigate to Expense Manager.                   | Must         | Do not navigate on failed or incomplete verification.                    |
| LOG-09 | Display a security reassurance message and a navigable Terms & Privacy Policy link.                                | Should       | Link destination and legal copy must be supplied by the product owner.   |
| LOG-10 | Support OTP autofill where available without requesting broad access to the user’s SMS inbox.                      | Should       | Prefer SMS Retriever / SMS User Consent APIs for the app’s own OTP flow. |

### Validation and error behaviour

- Mobile number is required and must meet the configured country-specific format.

- OTP is required and must contain exactly six digits before submission.

- The app must distinguish invalid OTP, expired OTP, too many attempts, resend cooldown and service-unavailable conditions.

- A repeated tap on Verify & Continue must not create duplicate authentication requests or multiple sessions.

## 3.2 Screen 2 – Expense Manager (clickable tree view)

Reference: “2. Expense_manager_screen”. The screen has a blue title bar with menu, search and filter icons, followed by a hierarchy showing All, calendar years and months. Amounts are aligned to the right. In the reference, the All and selected month rows have blue highlight backgrounds.

### Functional requirements

| **ID**  | **Requirement**                                                                                  | **Priority** | **Notes / rule**                                                                 |
|---------|--------------------------------------------------------------------------------------------------|--------------|----------------------------------------------------------------------------------|
| TREE-01 | Display a root-level All row with the aggregate amount for all available transactions.           | Must         | Aggregation definition is subject to the decision in Section 8. Hidden years are excluded (HIDE-02, HIDE-03; Section 10).                  |
| TREE-02 | Display transaction years beneath All, with one aggregate amount per year.                       | Must         | Show only years with transactions unless the product owner requests empty years. Hidden years are listed in the separate Hidden years section (HIDE-02, HIDE-06; Section 10). |
| TREE-03 | Allow the user to expand/collapse each year to show/hide its months.                             | Must         | Use a visible chevron or equivalent affordance.                                  |
| TREE-04 | Display months under each year with an aggregate amount for that month.                          | Must         | Months must be grouped under the correct year.                                   |
| TREE-05 | Allow the user to select All, a year or a month.                                                 | Must         | The selected row must have a clear visual state. Hidden years are not selectable periods; the Hidden years section offers Show/Unhide only (HIDE-15; Section 10).                                 |
| TREE-06 | On selection, navigate to All Transactions with the selected period applied.                     | Must         | All = all-time; year = that year; month = that month. For All, hidden years are excluded (HIDE-04, HIDE-05; Section 10).                            |
| TREE-07 | Display years in descending order and months from January to December or latest-to-oldest.       | Should       | Recommended default: newest year first and newest month first.                   |
| TREE-08 | Recalculate and refresh displayed totals when a transaction is imported, edited or reclassified. | Must         | Totals must remain consistent with the transaction query. Hidden-year exclusions still apply after the refresh (HIDE-11, HIDE-12; Section 10).                        |
| TREE-09 | Provide search and filter entry points in the toolbar.                                           | Should       | Detailed behaviour and filter dimensions are to be defined.                      |
| TREE-10 | Support scrolling when the number of years/months exceeds the visible screen area.               | Must         | Keep the toolbar available or use standard Android scrolling behaviour.          |

### Hierarchy and calculation rules

- All is the root node. Year nodes are children of All. Month nodes are children of their corresponding year.

- A month total must equal the aggregation of transactions assigned to that calendar month. A year total must equal the aggregation of its months. The All total must equal the aggregation across all included years. Hidden years (Section 10) are not included years.

- The same currency and direction-inclusion rule must be used consistently at All, year and month levels.

- If no transactions exist for a period, show a zero or an empty-state label consistently; do not show a misleading blank amount.

- A newly imported transaction must appear in the correct year/month after parsing and classification are complete.

## 3.3 Screen 3 – All Transactions

Reference: “3. All_transactions_screen”. The screen contains a back action, All Transactions title, selected month dropdown, three toolbar icons, a circular period-total visual and a scrollable transaction list. Each row contains an icon, merchant/counterparty name, category or description, amount, direction marker and transaction date.

### Functional requirements

| **ID** | **Requirement**                                                                                    | **Priority** | **Notes / rule**                                                              |
|--------|----------------------------------------------------------------------------------------------------|--------------|-------------------------------------------------------------------------------|
| TXN-01 | Display the All Transactions title and the currently selected period.                              | Must         | The period is inherited from the tree selection.                              |
| TXN-02 | Provide a period selector/dropdown to change the displayed month/period.                           | Must         | Changing the period refreshes both summary and list. Hidden years are not listed in the period dropdown (HIDE-05; Section 10).                          |
| TXN-03 | Display a prominent circular summary visual with the aggregate amount for the selected period.     | Must         | The same period and aggregation rules as the tree view must apply.            |
| TXN-04 | Display transactions belonging to the selected period in a scrollable list.                        | Must         | Do not include unrelated dates.                                               |
| TXN-05 | For each row, display merchant/counterparty, category or transaction description, amount and date. | Must         | Use a fallback label where a field could not be parsed.                       |
| TXN-06 | Visually distinguish the transaction category/type using an icon or category marker.               | Should       | Use a consistent icon mapping; do not rely on colour alone.                   |
| TXN-07 | Visually indicate transaction direction (expense/debit or income/credit).                          | Must         | Exact iconography to be confirmed; direction must also be accessible in text. |
| TXN-08 | Sort transactions by transaction date/time, newest first by default.                               | Should       | Provide deterministic ordering when timestamps are equal.                     |
| TXN-09 | Open Transaction Info when the user selects a transaction row.                                     | Must         | Pass the selected transaction ID; not just the merchant name.                 |
| TXN-10 | Return to the prior Expense Manager context when the user selects Back.                            | Must         | Retain selected period, expansion state and scroll position where feasible.   |
| TXN-11 | Provide toolbar entry points for the three icons shown in the reference.                           | Must         | Exact actions are unresolved; see Section 8. Do not assign guessed functions. |
| TXN-12 | Show a helpful empty state when no transactions exist for the selected period.                     | Must         | The summary should display zero or an agreed empty-state value.               |

### Transaction-row display rules

- Merchant/counterparty: use the parsed merchant or sender/counterparty. If unavailable, show a neutral label such as “Unknown merchant”.

- Secondary line: show the assigned category or a short description/notes value, according to the agreed display precedence.

- Amount: show the transaction amount with the configured currency format (the reference uses INR and Indian digit grouping).

- Date: show the transaction date in a concise format. The exact timestamp remains available on Transaction Info.

- Tapping anywhere in the row should open the same transaction detail, unless a separate explicit action is added.

## 3.4 Screen 4 – Transaction Info

Reference: “4. Transaction_info_screen”. The screen contains a back action, Transaction Info title, overflow menu, a transaction summary card, a financial-institution/account row with Expense toggle, a Notes card and an SMS card. The SMS field is explicitly informational and non-editable.

### Functional requirements

| **ID**  | **Requirement**                                                                                         | **Priority** | **Notes / rule**                                                                   |
|---------|---------------------------------------------------------------------------------------------------------|--------------|------------------------------------------------------------------------------------|
| INFO-01 | Display the merchant/counterparty name, amount, category and transaction date/time in the summary card. | Must         | Values must match the selected transaction.                                        |
| INFO-02 | Display the financial institution name and masked account/card identifier when available.               | Must         | Example shown: ICICI 870. Do not expose full account/card numbers.                 |
| INFO-03 | Display an Expense/Income designation control for the transaction.                                      | Must         | The reference shows Expense selected. Toggle semantics must be confirmed.          |
| INFO-04 | Allow the user to change the transaction designation between Expense and Income.                        | Should       | On change, persist the designation and refresh affected totals.                    |
| INFO-05 | Display the Notes field and its saved value.                                                            | Must         | Example value shown: Medicine. Editability is not clear in the supplied reference. |
| INFO-06 | Display the original source SMS text in a field labelled SMS.                                           | Must         | The SMS content is read-only / non-editable.                                       |
| INFO-07 | Preserve line breaks and display long SMS content using a scrollable or expandable read-only region.    | Should       | Avoid truncating the content without an affordance.                                |
| INFO-08 | Allow the user to navigate back to All Transactions.                                                    | Must         | Preserve the prior list state.                                                     |
| INFO-09 | Provide the overflow menu shown in the header.                                                          | Must         | Menu actions are unresolved and must be specified before implementation.           |
| INFO-10 | If a field is unavailable from the SMS, show a clear “Not available” or equivalent state.               | Must         | Do not infer or fabricate financial-institution/account details.                   |

### Information-field behaviour

| **Field**                       | **Expected behaviour**                                        | **Source / mutability**                                                                 |
|---------------------------------|---------------------------------------------------------------|-----------------------------------------------------------------------------------------|
| Merchant / counterparty         | Show detected merchant or transaction counterparty.           | Parsed from SMS; may need manual correction (decision required).                        |
| Amount                          | Show the exact parsed amount and currency.                    | Parsed from SMS; read-only is recommended unless manual correction is explicitly added. |
| Category                        | Show the category assigned by classification.                 | Auto-assigned; manual correction is a recommended product decision.                     |
| Date / time                     | Show the transaction timestamp.                               | Parsed from SMS; preserve source timezone/offset if available.                          |
| Financial institution / account | Show institution plus masked account/card suffix where found. | Parsed from SMS; do not display full credential/account values.                         |
| Expense / Income                | Show the current direction and support user correction.       | Editable designation, subject to confirmation.                                          |
| Notes                           | Show transaction note/description.                            | Screen shows a value; editability is not established by the reference.                  |
| SMS                             | Show the original message text exactly as captured.           | Read-only; must not be altered by parsing or user edits.                                |

# 4. SMS ingestion and transaction processing requirements

This section describes the system behaviour required to populate the screens. The supplied images show the final transaction information, but do not specify the parsing algorithm or the permission/onboarding interaction; these requirements are therefore necessary supporting requirements and should be validated during technical design.

| **ID** | **Requirement**                                                                                                                                  | **Priority** | **Notes / rule**                                                             |
|--------|--------------------------------------------------------------------------------------------------------------------------------------------------|--------------|------------------------------------------------------------------------------|
| SMS-01 | Explain to the user what SMS data will be accessed, why it is required, what will be extracted and how it will be used before requesting access. | Must         | Provide prominent disclosure and obtain applicable user consent.             |
| SMS-02 | Request only the Android permissions and access required for the approved financial-SMS management use case.                                     | Must         | Google Play policy eligibility/review is a release gate.                     |
| SMS-03 | Identify candidate financial transaction messages from supported banks, card issuers, UPI/payment providers and wallets.                         | Must         | Supported sender/template coverage must be maintained.                       |
| SMS-04 | Ignore unrelated personal conversations, OTP messages, marketing/promotional messages and non-transactional alerts.                              | Must         | Do not process or retain unrelated message content.                          |
| SMS-05 | Parse amount, currency, transaction date/time, debit/credit direction, merchant/counterparty and financial institution when present.             | Must         | Any unavailable field remains unknown rather than guessed.                   |
| SMS-06 | Extract a masked account/card identifier or last digits when provided by the source message.                                                     | Should       | Never infer the full account/card number.                                    |
| SMS-07 | Assign transaction type and category using available parsed fields and configured rules.                                                         | Must         | Use an Uncategorized/Needs Review fallback when confidence is insufficient.  |
| SMS-08 | Store the original SMS text associated with the transaction so it can be displayed in the SMS field.                                             | Must         | SMS field on Transaction Info is non-editable.                               |
| SMS-09 | Avoid duplicate transaction records when the same transaction is detected more than once.                                                        | Must         | Use bank reference where available and a deterministic fingerprint fallback. |
| SMS-10 | Support initial import of eligible historical messages and processing of newly received messages.                                                | Must         | Historical look-back period and incremental-sync design are open decisions.  |
| SMS-11 | Record parse status and confidence so uncertain transactions can be identified.                                                                  | Should       | At minimum: Parsed, Needs Review, Unsupported / Failed.                      |
| SMS-12 | Update month/year/all totals and the transaction list after an imported transaction is saved or corrected.                                       | Must         | Avoid showing partially processed transactions as final.                     |
| SMS-13 | Support financial-institution detection from sender ID and/or message content.                                                                   | Must         | Maintain an institution alias/sender mapping catalogue.                      |
| SMS-14 | Detect refund, reversal and own-account transfer messages distinctly where source content permits.                                               | Should       | Avoid incorrectly treating all credits as income.                            |

## 4.1 Recommended transaction-processing sequence

| **Stage**        | **Processing rule**                                                                                                           | **Outcome**                            |
|------------------|-------------------------------------------------------------------------------------------------------------------------------|----------------------------------------|
| 1\. Acquire      | Read only within the user-authorised SMS scope and policy-approved permissions.                                               | Candidate messages                     |
| 2\. Filter       | Identify financial transaction messages; exclude OTP, promotional and unrelated messages.                                     | Relevant messages only                 |
| 3\. Parse        | Extract date/time, amount, currency, debit/credit, merchant/counterparty, institution and available account suffix/reference. | Structured candidate transaction       |
| 4\. Normalize    | Normalize currency, amount precision, date/time, institution aliases and merchant text.                                       | Consistent transaction fields          |
| 5\. Classify     | Determine Expense/Income and category using available signals and configured rules.                                           | Classified transaction or Needs Review |
| 6\. De-duplicate | Check unique bank reference; otherwise compare a stable fingerprint of source, account, date, amount and message details.     | One logical transaction                |
| 7\. Persist      | Save transaction fields, parse status and source SMS text under the user account.                                             | Stored transaction record              |
| 8\. Aggregate    | Update month/year/all totals and transaction-list indexes.                                                                    | Updated screens                        |

## 4.2 Direction and category classification

- A debit from an account is a candidate expense; a credit is a candidate income. The system must use message semantics and transaction context, not only the presence of “debited” or “credited”.

- Refunds, reversals, chargebacks and transfers between the user’s own accounts should be separately identifiable where the message contains enough information. Product rules must define whether and how they affect expense/income totals.

- Category assignment should consider merchant identity, transaction description, keywords, sender/institution and previously confirmed merchant-category mappings.

- When the available information is insufficient or conflicting, the system should not invent a category. It should store an explicit Uncategorized/Needs Review state.

- A manually corrected designation/category (if approved for this release) should take precedence over future automatic reclassification for the same transaction.

# 5. Core data requirements

## 5.1 Transaction record

| **Field**                       | **Description**                                                       | **Requirement**                                                               |
|---------------------------------|-----------------------------------------------------------------------|-------------------------------------------------------------------------------|
| Transaction ID                  | Unique identifier for the transaction.                                | Required; stable across screen navigation.                                    |
| User ID                         | Owner of the transaction.                                             | Required; all reads/writes must be user-scoped.                               |
| Merchant / counterparty         | Merchant, beneficiary, payer or transaction party.                    | Optional; use fallback if missing.                                            |
| Amount and currency             | Transaction value and ISO currency code.                              | Required for a valid financial transaction.                                   |
| Transaction date/time           | Date/time of the transaction, not merely SMS receipt time.            | Required where message provides it; otherwise retain receipt time separately. |
| Direction / type                | Expense, income, refund, reversal or transfer classification.         | Required; user correction rules to be confirmed.                              |
| Category                        | Assigned category identifier and display label.                       | Optional until classification; support Uncategorized.                         |
| Financial institution           | Bank, issuer, payment provider or wallet name.                        | Optional where not detectable.                                                |
| Account/instrument reference    | Masked account/card suffix or alias.                                  | Optional; masked only.                                                        |
| Notes                           | Human-readable transaction note/description.                          | Optional; source and editability to be confirmed.                             |
| Source SMS                      | Original SMS body and necessary source metadata.                      | Required for SMS-imported records; read-only in the UI.                       |
| Source message ID / fingerprint | Identifier or deterministic fingerprint used for duplicate detection. | Required for SMS-imported records.                                            |
| Parse status / confidence       | Processing status and optional confidence value.                      | Recommended for error handling and review.                                    |
| Created / updated timestamps    | Record lifecycle timestamps.                                          | Required for audit and synchronization.                                       |

## 5.2 Supporting reference data

- Financial institution catalogue: normalized institution name, known SMS sender IDs, aliases and parsing/template rules.

- Account/instrument catalogue: user-visible masked identifier, institution, instrument type and user association.

- Category catalogue: category ID, display name, icon, parent/group if applicable, active flag and matching rules.

- Merchant mapping: normalized merchant identifier/name and any user-confirmed category override.

- SMS parsing patterns: versioned rules or parser configuration with test examples and effective dates.

# 6. Non-functional requirements

| **Area**               | **Requirement**                                                                                                                                                                                   |
|------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Privacy & transparency | Present a clear in-app disclosure before SMS access. Explain purpose, data fields used, retention, sharing and deletion. Do not use SMS content for advertising or unrelated purposes.            |
| Permission compliance  | Validate the exact permission/use-case path against current Android and Google Play rules before release. Keep a Play Console declaration/review approval as a release dependency where required. |
| Data minimization      | Process only financial transaction messages and retain only information required for expense management and the visible SMS record. Do not copy unrelated messages.                               |
| Security               | Use TLS for network traffic, encryption at rest for stored transaction/SMS data, secure session handling and least-privilege access controls.                                                     |
| Sensitive data display | Mask account/card identifiers. Never expose full PAN, credentials, PIN, CVV, OTP or authentication secrets in transaction screens, logs or analytics.                                             |
| Reliability            | Parsing failures and unsupported formats must not crash the app or create malformed transactions. Failed messages should be safely retryable.                                                     |
| Duplicate prevention   | Repeated delivery, re-scanning or parser retries must not create duplicate logical transactions.                                                                                                  |
| Performance            | The tree and transaction list should load within an agreed target on the supported device baseline. Use pagination/lazy loading for large histories.                                              |
| Offline access         | Previously synchronized transactions should remain viewable offline. New SMS ingestion and server sync may be deferred until connectivity returns.                                                |
| Accessibility          | Support readable text, adequate contrast, screen-reader labels and touch targets. Do not communicate expense/income state by colour alone.                                                        |
| Localization           | Use locale-aware date, time, currency and number formatting. The provided screens use INR and Indian digit grouping.                                                                              |
| Auditability           | Keep sufficient audit metadata for transaction changes, manual corrections and parser updates without storing unnecessary message content in diagnostic logs.                                     |

# 7. Error handling and acceptance scenarios

## 7.1 Key error and empty states

| **Scenario**                  | **Expected behaviour**                                                                                                                                                                                        |
|-------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| SMS permission denied         | Explain that automatic transaction import is unavailable; allow the user to continue only if the approved product design supports a limited/manual alternative. Do not repeatedly prompt without user action. |
| No supported SMS found        | Show an informative empty state; do not fabricate transactions.                                                                                                                                               |
| Unsupported SMS format        | Keep the message out of the transaction list or mark it for review according to retention policy; capture a safe diagnostic reason.                                                                           |
| Incomplete message            | Do not create a complete financial record unless minimum required fields are present. Store a review item only if product policy allows.                                                                      |
| Duplicate SMS / transaction   | Do not add a second logical transaction.                                                                                                                                                                      |
| Unknown financial institution | Display “Unknown institution” or omit the field; do not guess an institution from weak evidence.                                                                                                              |
| Network unavailable           | Show cached records, queue permitted sync work and communicate that the latest data may not yet be synchronized.                                                                                              |
| No transactions for period    | Show zero total and an empty-state message.                                                                                                                                                                   |
| User changes Expense/Income   | Persist the correction, update affected summaries and preserve the source SMS unchanged.                                                                                                                      |

## 7.2 Acceptance scenarios

| **ID / scenario**              | **Acceptance condition**                                                                                                                                                                   |
|--------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| AC-01 Login success            | Given a valid registered mobile number, when the user enters the valid non-expired six-digit OTP, then the app creates an authenticated session and opens Expense Manager.                 |
| AC-02 Login validation         | Given an invalid mobile number or OTP, when the user submits, then the app shows a clear error and does not authenticate.                                                                  |
| AC-03 Tree hierarchy           | Given transactions spanning multiple calendar years, when Expense Manager opens, then All, year totals and expandable month totals are displayed in the agreed descending order.           |
| AC-04 Tree navigation          | When the user selects a year or month, then All Transactions opens with exactly that period applied.                                                                                       |
| AC-05 Period total             | Given transactions in a selected month, when All Transactions opens, then the circular summary equals the total calculated for that period under the agreed inclusion rules.               |
| AC-06 Transaction row          | Given an imported transaction, when it appears in the list, then its merchant/counterparty, category or description, amount and date are displayed correctly or have an explicit fallback. |
| AC-07 Detail navigation        | When the user selects a transaction row, then Transaction Info displays the same transaction ID and matching values.                                                                       |
| AC-08 Source SMS visibility    | Given an SMS-imported transaction, when Transaction Info opens, then the original source SMS is displayed in a non-editable SMS field.                                                     |
| AC-09 Direction correction     | If Expense/Income correction is enabled, when the user changes the designation, then the transaction and relevant aggregates are updated without changing the original SMS.                |
| AC-10 Duplicate prevention     | Given the same SMS is processed during initial import and again during incremental sync, then only one logical transaction is present.                                                     |
| AC-11 Uncertain classification | Given a message with insufficient category evidence, then the app does not guess; it assigns Uncategorized/Needs Review.                                                                   |
| AC-12 Sensitive data           | Given a transaction message containing a card/account reference, then the UI displays only the permitted masked identifier and diagnostic logs do not contain the full sensitive value.    |
| AC-13 Hide action and section  | When no year is hidden, Home shows no "Hidden years" section; each visible year row on the Home tree has a per-year Hide action (HIDE-01, HIDE-06).                                        |
| AC-14 Hide excludes a year     | Given at least two visible years, when a year is hidden, its row leaves the Home tree, its Trends bar disappears, the All total and Categories totals (including the category donut) exclude its expenses, All Transactions with "All" selected excludes its transactions, the period dropdown no longer lists it, and Search still returns its transactions (HIDE-02, HIDE-03, HIDE-04, HIDE-05, HIDE-13, HIDE-14). |
| AC-15 Hidden years section     | Once at least one year is hidden, a "Hidden years" section lists every hidden year greyed out with a Show/Unhide action; unhiding restores the year's row, chart bar, roll-up totals, All Transactions inclusion and period-dropdown entry (HIDE-06, HIDE-07). |
| AC-16 Last-visible-year guard  | With exactly one visible year, attempting to hide it is blocked with a clear message and the year stays visible (HIDE-08).                                                               |
| AC-17 Default expansion        | When the current calendar year is hidden and another year is visible, opening Home expands the newest visible year and collapses the remaining visible years (HIDE-09).                    |
| AC-18 Hidden state persists    | Hide/Unhide state survives an app restart and a backup/restore round trip; restoring older saved data without hidden-year information defaults to all years visible (HIDE-10).               |
| AC-19 Hidden year stays hidden | Importing, editing or reclassifying a transaction inside a hidden year leaves the year hidden and excluded from the totals and All list; after unhiding, the new or edited transaction is reflected in Home totals and the chart (HIDE-11, HIDE-12). |
| AC-20 No stored row altered    | Hiding a year deletes or alters no stored transaction; Search and Transaction Info still work for its transactions (HIDE-13, HIDE-14).                                                     |

# 8. Assumptions and product decisions to close

The following items are not fully specified by the four screen references. They should be resolved before the backlog is baselined and before implementation estimates are treated as committed.

| **\#** | **Decision required**                                                                                    | **Recommended starting point / impact**                                                                                                                                |
|--------|----------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1      | What do All / year / month totals represent: expenses only, income only, gross debits, or net cash flow? | Because the product is named Expense Manager, start with expense outflow only; show income separately only when the design is extended. Confirm before implementation. |
| 2      | Are refunds, reversals and own-account transfers included in expense totals?                             | Track them as distinct transaction types and define explicit aggregation rules. Avoid counting own-account transfers as spending.                                      |
| 3      | May users manually change the category and merchant?                                                     | Recommended: yes, with a user override that takes precedence over automatic classification.                                                                            |
| 4      | Is Notes editable?                                                                                       | The screenshot shows Notes but does not indicate edit behaviour. Confirm read-only vs editable.                                                                        |
| 5      | What is the exact purpose of the three toolbar icons on All Transactions?                                | Specify icon actions, labels, filters, account selector, export/reporting or other behaviours. Do not infer from icon appearance alone.                                |
| 6      | What actions are available under the Transaction Info overflow menu?                                     | Define the menu entries and confirmation behaviour.                                                                                                                    |
| 7      | What should the tree-screen search and filter controls do?                                               | Define supported search fields and filter dimensions (e.g. category, institution, direction and date range).                                                           |
| 8      | Which banks, card issuers, UPI/payment providers and wallets are supported initially?                    | Create a prioritized coverage list and a test corpus of real, consented and redacted message examples.                                                                 |
| 9      | How much historical SMS should be imported on first use?                                                 | Use a configurable look-back window and give the user a clear explanation of the import period.                                                                        |
| 10     | Where will transaction data and raw SMS be stored: device only, backend, or hybrid?                      | Choose based on privacy, backup, multi-device access and deletion requirements. Minimize raw SMS retention.                                                            |
| 11     | Will the app be distributed through Google Play?                                                         | Treat Play policy review and the financial-SMS permission declaration/approval as an early feasibility gate.                                                           |
| 12     | What is the supported geography, currency and country-code scope?                                        | Reference screens show +91 and INR; confirm India-only MVP or future multi-country support.                                                                            |
| 13     | What authentication service, OTP expiry, resend cooldown and attempt limits will be used?                | Specify the identity provider and security policy; use managed configuration rather than hard-coded values.                                                            |
| 14     | What should happen when SMS access is revoked after setup?                                               | Stop reading messages immediately, explain import status, and keep previously stored records subject to the retention/deletion policy.                                 |
| 15     | What is the category list and who maintains it?                                                          | Define a seeded category catalogue, ownership and future update process.                                                                                               |

# 9. Release gates and traceability

- Screen layout and navigation approved against the four supplied references.

- SMS acquisition approach validated for the target Android versions and the intended distribution channel.

- Google Play policy eligibility, declaration requirements and review approval confirmed for SMS-based money management before Play release.

- Initial supported bank/provider list, representative message test corpus and parsing accuracy acceptance threshold approved.

- Direction, refund/reversal/transfer and aggregation rules finalized.

- Privacy notice, consent UX, retention/deletion policy and security review approved.

- End-to-end test passes from OTP login through imported SMS, month aggregation, transaction list and read-only SMS detail.

# 10. Hidden years on Home (year visibility)

Added 18 December 2026 for the "Hide years from Home roll-ups" cycle. Home normally shows every year present in the stored data, including older years (for example 2015 onwards). A calendar year can be hidden so it no longer clutters Home or rolls up into totals, while its transactions stay stored and searchable. This section is the authoritative requirement for hidden years; where it narrows TREE-01/02/05/06/08 or D19/D21, this section and the recorded decision amendments apply.

In this document, **Home** is the Expense Manager screen with its Trends and Categories tabs (D30, D45). "All Transactions" is Screen 3 (§3.3); "Search" is the global search (D07, F04-S02).

## 10.1 Functional requirements

| **ID** | **Requirement** | **Priority** | **Notes / rule** |
|--------|-----------------|--------------|------------------|
| HIDE-01 | Provide a per-year Hide action on each visible year row of the Home tree (Trends tab). | Must | Action is separate from row selection: tapping the year row still navigates to All Transactions and only the chevron expands (D19). Affordance (Q4, approved 2026-12-19): trailing overflow/menu with a "Hide year" item (§10.5). |
| HIDE-02 | When a year is hidden, its year row disappears from the Home year tree and its bar disappears from the Trends yearly bar chart. | Must | D45 chart. Twelve-year window counts the newest visible years only (Q2, approved 2026-12-19; §10.5). |
| HIDE-03 | Exclude hidden years from the All row total and from the Categories totals, including the category donut. | Must | D01: expenses only; hidden years contribute nothing. Category scope/selector details are Q1 (approved 2026-12-19; §10.5). |
| HIDE-04 | Exclude transactions from hidden years from the All Transactions list when the period "All" is selected. | Must | TXN-04; applies to the All selection. Filtered-list interaction is Q8 (approved 2026-12-19; §10.5). |
| HIDE-05 | Exclude hidden years from the All Transactions period dropdown. | Must | Amends D21: the menu lists visible years only. |
| HIDE-06 | Show a separate "Hidden years" section on Home only when at least one year is hidden; list every hidden year row greyed out with a Show/Unhide action. | Must | No section when no year is hidden. Grey styling must be paired with a text label/action, not colour alone (§6 accessibility). Placement is Q5 (approved 2026-12-19; §10.5). |
| HIDE-07 | Selecting Show/Unhide restores that year's row to the Home tree, its bar to the Trends chart, its contribution to the All and Categories totals, its transactions in All Transactions under "All", and its entry in the period dropdown. | Must | |
| HIDE-08 | Prevent hiding the last visible year: show a clear message and leave that year visible. | Must | At least one year must remain unhidden. Exact message copy is left to implementation. |
| HIDE-09 | Home opens with the current calendar year expanded and all other visible years collapsed; if the current calendar year is hidden, Home opens with the newest visible year expanded and all other visible years collapsed. | Must | Amends D19. As today (D19), if the current year has no rows the newest visible year opens instead. Mid-session behaviour is Q6 (approved 2026-12-19; §10.5). |
| HIDE-10 | Persist the hidden-year set across app restarts and backup/restore round trips. Existing stored data and backups without hidden-year information default to no hidden years (all years visible). | Must | Storage location and the backup paths that must carry it are Q3 (approved 2026-12-19; D129; §10.5). |
| HIDE-11 | Keep a year hidden when transactions are imported, edited or reclassified into it, until the user explicitly unhides it. | Must | Historic replacement (D46/D50), bulk append (D61) and manual/SMS imports included; no import path changes the hidden set. |
| HIDE-12 | After a hidden year is unhidden, transactions imported, edited or reclassified while it was hidden are reflected in Home totals and the chart. | Must | TREE-08 refresh applies. |
| HIDE-13 | Hiding a year deletes or modifies no stored transaction. | Must | Only inclusion in the surfaces in HIDE-02 to HIDE-05 and Search visibility (HIDE-14) is defined; stored data is untouched. |
| HIDE-14 | Leave Search and Transaction Info unaffected: transactions from hidden years still appear in Search results and remain openable in Transaction Info. | Must | Search per D07 / F04-S02. |
| HIDE-15 | A hidden year is not a selectable period: its "Hidden years" row supports only Show/Unhide, and hidden years never appear as period options. | Must | Consistent with HIDE-04/HIDE-05: no period view exists for a hidden year. |

## 10.2 Behaviour rules

- A calendar year is visible unless it is in the stored hidden-year set. Only years with stored transactions appear as year rows (TREE-02); visible years are the stored years that are not hidden.
- The All total equals the aggregation of the visible years only, using the existing rules: Expense outflow only (D01), income rows excluded from totals, refunds contributing nothing (D55).
- A month total equals the aggregation of its calendar month's transactions, a year total equals the aggregation of its months, and the All total equals the aggregation across all included (visible) years (§3.2 hierarchy rules).
- Hiding and unhiding change only the inclusion of a year in the surfaces listed in HIDE-02 to HIDE-05 and HIDE-07. Copy/Excel/PDF exports still describe the list from which they are invoked (D36); transaction data, reconciliation (D64/D68) and the hidden JSON/backup transaction contents are unaffected, except that the hidden-year set is preserved by backup/restore as required by HIDE-10.
- Hidden years' month rows are not shown while hidden.
- Hidden-year state is independent of transaction content: importing, editing, reclassifying, replacing or deleting rows never changes the hidden-year set (HIDE-11).
- Hiding a year when only one visible year remains is refused at the action (HIDE-08).

## 10.3 Acceptance criteria mapping

The acceptance scenarios continue the §7.2 series (AC-13 to AC-20):

| **AC** | **Scenario** | **Requirement IDs** |
|--------|--------------|---------------------|
| AC-13 | Per-year Hide action; no "Hidden years" section while no year is hidden. | HIDE-01, HIDE-06 |
| AC-14 | Hiding a year with at least two visible years removes it from the tree, chart, totals, All list and dropdown, while Search still returns it. | HIDE-02, HIDE-03, HIDE-04, HIDE-05, HIDE-13, HIDE-14 |
| AC-15 | "Hidden years" section lists hidden years greyed out with Show/Unhide; unhiding restores every surface. | HIDE-06, HIDE-07 |
| AC-16 | Hiding the only visible year is blocked with a clear message and the year stays visible. | HIDE-08 |
| AC-17 | Current year hidden: Home opens with newest visible year expanded, other visible years collapsed. | HIDE-09 |
| AC-18 | Hide/Unhide state survives restart and backup/restore; older saved data defaults to all years visible. | HIDE-10 |
| AC-19 | Import/edit/reclassify in a hidden year does not unhide it; after unhiding the change is reflected in totals and chart. | HIDE-11, HIDE-12 |
| AC-20 | Hiding deletes or alters no transaction; Search and Transaction Info still work. | HIDE-13, HIDE-14 |

## 10.4 Scope boundaries

**In scope:** per-year Hide on the Home tree; exclusion of hidden years from the Home year rows, Trends yearly bar chart, All row total, Categories totals/donut, All Transactions "All" list and period dropdown; a "Hidden years" section with Show/Unhide; the last-visible-year guard; the amended default expansion when the current year is hidden; persistence, backup/restore and the older-data default; hidden years staying hidden across imports, edits and reclassifications.

**Out of scope:** deleting transactions or removing years from storage; hiding months, individual transactions, categories or arbitrary date ranges; changing CSV/XLSX exports or JSON backup contents beyond preserving the hidden-year set; the separate generated governance dashboard.

**Unchanged surfaces:** Search, Transaction Info, exports (D36/D42), statement reconciliation (D64/D68), the transaction data itself, and the historical/SMS/bulk import rules (D46/D50/D51/D61).

## 10.5 Resolved questions (approved by the Human Tech Lead, 2026-12-19)

The Human Tech Lead approved every recommendation (option (a)) on 2026-12-19; the approved answers are binding scope for implementation and tests. D129 records the core hidden-years decision, and the approved answers below fill the remaining gaps.

| **#** | **Question** | **Options** | **Approved answer (Human Tech Lead, 2026-12-19)** |
|-------|--------------|-------------|-----------------------------------|
| Q1 | Categories tab: is the "Hidden years" section shown there too, does the Categories year/month scope selector list hidden years, and what happens to the Categories scope if the selected year is hidden? | (a) Hidden years management stays on the Trends tree only; Categories scope selector lists visible years/months only, and hiding the currently selected Categories year falls back to All time. (b) Hidden years section shown on both tabs; scope falls back to the nearest visible year. (c) Categories keeps listing hidden years and shows their totals zeroed. | (a) — keeps one place to manage visibility and matches the visible-years-only rule for period options (HIDE-05). |
| Q2 | Trends bar chart shows "up to the last twelve years" (D45). When a recent year is hidden, does an older visible year move into the chart, or does the twelve-slot window stay calendar-based with one fewer bar? | (a) Twelve newest **visible** years; hiding a year lets the next older visible year appear. (b) Twelve newest stored years regardless of hidden state, with a hidden year's slot empty. | (a) — the chart should summarise visible history, not leave gaps. |
| Q3 | Where is the hidden-year set stored, and which backup/restore paths must round-trip it (HIDE-10, AC-18)? D60's linked Drive file is a data-only ten-column `.xlsx`, D62's hidden JSON restore says "data only", Auto Backup covers snapshot + preferences. | (a) Optional field in the versioned JSON snapshot (missing = empty set), so Auto Backup, JSON export/import and the hidden JSON restore carry it; Drive `.xlsx` stays data-only. (b) A `SharedPreferences` key: Auto Backup covers it, but JSON export/import does not. (c) Store in both. | (a) — the snapshot is the versioned data record and the guaranteed restore path (D10/D28/D62). D62's "data only" wording should be clarified to mean the snapshot's stored hidden-year set travels with it. Confirm whether AC-18's "backup/restore round trip" means Auto Backup + JSON snapshot (recommended) or also the Drive `.xlsx` (which would require a D60 change and is outside the stated scope). |
| Q4 | How is the per-year Hide control invoked? The requirement says "a per-year menu/toggle on the Home tree". | (a) Trailing overflow/menu button on each visible year row with a "Hide year" item; hidden rows in the section show a "Show" button. (b) Trailing eye toggle on the row. (c) Long-press menu. | (a) — does not conflict with the row tap/chevron (D19), and a menu item is labelled in text (accessibility). No confirmation dialog is needed because hiding is reversible and leaves data intact. |
| Q5 | Where does the "Hidden years" section sit, is it collapsed, and can its hidden year rows be tapped for navigation? | (a) Below the visible year list, expanded whenever non-empty; hidden year rows are greyed and only their Show action is tappable. (b) Same placement but collapsed by default. (c) Above the All row. | (a) — hidden years are immediately visible and one tap from being unhidden; HIDE-15 already fixes that hidden rows are not period selectable. |
| Q6 | If the year that is currently expanded is hidden during the same session (not on a fresh open of Home), does another visible year auto-expand? | (a) Collapse the hidden year only; the amended opening rule applies next time Home is opened. (b) Immediately expand the newest visible year (or current year, if visible) applying the D19 rule at the moment of hiding. | (a) — simplest, and AC-17 only defines the state when Home opens. Confirm this matches the Tech Lead's expectation. |
| Q7 | A hidden year can later have no transactions (last row deleted, historic replacement, restore). Should the stored hidden entry stay, and should the "Hidden years" section show an empty hidden year? | (a) Keep the stored hidden entry so a later import into that year stays hidden; list in "Hidden years" only hidden years that currently have stored transactions. (b) Keep the entry and list it even with no transactions (zero amount). (c) Prune hidden entries with no transactions. | (a) — keeps future imports hidden (HIDE-11) without showing a year that would not appear as a row when visible (TREE-02). |
| Q8 | All Transactions under "All" with an active filter (D35) or a category drill-down from Categories (D30): are hidden-year rows always excluded from the All-scope list regardless of filters? | (a) Yes — the All-scope list is built from visible years only, then filters narrow it; Search is the only way to reach hidden-year rows. (b) A date-range filter can surface hidden years. | (a) — "All" is defined as visible years (HIDE-04) and Search is explicitly the unaffected path (HIDE-14). |
| Q9 | The last-visible-year guard (HIDE-08) applies when the user hides a year. Later data changes can leave zero visible year rows — for example all rows in the last visible year are deleted or replaced by a historic import, or a restore supplies no rows for it, while older years stay hidden. Should the app auto-unhide a year, or keep the hidden set as stored and let a year row reappear when a transaction exists in an unhidden year? | (a) Keep the hidden set unchanged; the guard only refuses a Hide action. A year with no transactions has no row (TREE-02), the tree/totals are empty, and a later import into an unhidden year makes that year visible again. (b) Auto-unhide the newest hidden year when no visible year remains. | (a) — auto-unhiding would reverse an explicit user choice without the user asking; an empty Home state already has existing empty-state handling. |

# 11. Backup link safety and existing-file protection

Added 22 December 2026 after a data-loss defect reported on v0.17.17 (defect `F09-B01`, Jira `LAB-125`, raised 2026-12-22). The app supports an optional linked Google Drive `.xlsx` backup that is written automatically after every import, edit and delete (D28, D60); a first-run **Google Drive backup** prompt reappears after a reinstall because its prompt flag is excluded from Auto Backup (D49, F09-S06; `docs/progress.md` 0.3.0). On v0.17.17 (versionCode 54), after uninstalling, reinstalling, granting SMS access (which populated local data from the inbox) and choosing the already-existing non-empty `.xlsx` from that prompt, the older file content was completely overwritten with the local SMS-imported rows.

This section records the safety expectations that follow from the reported defect. The choice flow, default action and file-preservation mechanism are recorded in `docs/decisions.md` as **D137** (2026-12-22); §11.4 keeps the resolved questions as history.

**Resolved.** D137 (recorded 2026-12-22) approves the explicit-choice link flow (restore as default, keep local to a new file, explicit overwrite only after a second confirmation) and shipped in the **v0.17.18** hotfix (commit `084c58d`, tag `expense-manager-v0.17.18`, 2026-12-25); `F09-B01` / `LAB-125` is Done.

In the v0.17.17 build the observed prompt path is: first-run **Google Drive backup** dialog → **Link an existing Excel file** → system picker → **Use this Excel file?** dialog ("Its current contents will be replaced with the transactions on this phone. To restore from it instead, cancel and use Import Transactions first.") → **Link and overwrite** / **Cancel**. The overwrite is therefore warned about, but it is the only non-cancel option: there is no restore-from-this-file choice, no keep-local/save-as-new-file choice, and no check that the chosen file or the local data is non-empty. Note also the documentation mismatch recorded in Q-BKP5 (resolved by D137): `docs/install.md` (lines 63–66) still tells users to choose **Use an existing backup** once to restore and re-link after reinstall, while D60 says the linked `.xlsx` is backup-only and restore uses Import Transactions or Bulk.

## 11.1 Functional requirements

| **ID** | **Requirement** | **Priority** | **Notes / rule** |
|--------|-----------------|--------------|------------------|
| BKP-01 | An existing non-empty linked backup file must never be overwritten when the app links it, including after a reinstall when local data is already present (for example from SMS import). | Must | Defect `F09-B01` / `LAB-125`; reported expectation. Scope of local-data sources is Q-BKP4 (§11.4). |
| BKP-02 | When the user links an existing non-empty backup file while local data is non-empty, the app must present an explicit choice before any write to the file. | Must | Available actions and default are Q-BKP1/Q-BKP2 (§11.4); no option is approved yet. |
| BKP-03 | The app must not modify the chosen existing backup file before the user's explicit choice; checking read-only whether the file is empty or has rows is allowed. | Must | Protects the existing data during the decision. |
| BKP-04 | If the approved flow includes restoring from an existing backup file during linking, restoring replaces local data with the file's rows, and the linked file must not be overwritten with the pre-restore local rows. | Must | Conditional on Q-BKP5; prevents the live mirror write (D28, D60) from undoing the restore. |
| BKP-05 | Choosing to keep local data must leave the existing non-empty file's content intact and save local data through the approved preservation path (for example a new file or a pre-overwrite copy). | Must | Exact mechanism is Q-BKP3 (§11.4). |
| BKP-06 | Creating a new backup file and linking an existing backup file must be distinguishable actions in the UI, so an existing `.xlsx` is never treated as a new empty backup target. | Must | Labels/copy pending the app decision; current dialog offers **Create Excel file** and **Link an existing Excel file**. |
| BKP-07 | Creating a new backup file from non-empty local data still writes all non-deleted rows and keeps the existing write-after-import/edit/delete mirror behaviour. | Must | Unchanged normal path (D28, D60); guards against blocking new-file linking. |

## 11.2 Behaviour rules (approved by D137, 2026-12-22)

- BKP-01 and BKP-03 hold regardless of which entry point triggered the link (first-run prompt or menu **Google Drive backup**).
- The live mirror write (D28, D60) must not run against an existing non-empty file while a link choice is unresolved or after the user cancelled.
- The linked `.xlsx` remains a data-only ten-column mirror (D60, D129); restore semantics from an existing `.xlsx` follow the resolved questions in §11.4, D137 and D60/D62.

## 11.3 Acceptance criteria mapping

The acceptance scenarios continue the §7.2 series (AC-21 to AC-25):

| **AC** | **Scenario** | **Requirement IDs** |
|--------|--------------|---------------------|
| AC-21 | Existing non-empty backup file + non-empty local data after reinstall and SMS import: linking the existing file does not overwrite the file before the user makes an explicit choice, and the prior file contents remain intact. | BKP-01, BKP-03 |
| AC-22 | Same setup: the app presents an explicit choice before any write; creating a new backup file and linking an existing file are distinct actions, and each action performs the behaviour defined by the approved decision. | BKP-02, BKP-06 |
| AC-23 | If restore is the approved choice: restoring replaces local data with the file's rows and does not subsequently overwrite the linked file with the pre-restore local rows. | BKP-04, BKP-06 |
| AC-24 | Choosing to keep local data leaves the existing non-empty file's prior content intact and saves local data through the approved preservation path. | BKP-05 |
| AC-25 | Creating a new backup file from non-empty local data writes all non-deleted rows to the new file and keeps the write-after-import/edit/delete mirror behaviour. | BKP-06, BKP-07 |

## 11.4 Resolved questions (approved by D137, 2026-12-22)

D137 (recorded 2026-12-22) approved option (a) for Q-BKP1–Q-BKP4 and option (c) for Q-BKP5; the hotfix shipped in v0.17.18 (2026-12-25; commit `084c58d`, tag `expense-manager-v0.17.18`). The questions and recommendations are kept as history.

| **#** | **Question** | **Options** | **Product Owner recommendation (historical; resolved by D137, 2026-12-22)** |
|-------|--------------|-------------|---------------------------------------------------|
| Q-BKP1 | When linking an existing non-empty `.xlsx` while local data is non-empty, what should happen? | (a) Show an explicit choice: **Restore existing backup (replace local)**, **Keep local and save to a new file** (existing file untouched), or **Overwrite existing file** only after a second confirmation. (b) Never allow overwriting an existing non-empty file: it may only be restored from, and local data is saved to a new file. (c) Automatically restore the existing backup before linking. (d) Automatically save local data to a new file and leave the existing file untouched. | (a) — explicit choice preserves both datasets and matches the reported expectation; no option writes before the user chooses. |
| Q-BKP2 | Which action is the default/pre-selected choice, and does the Drive prompt still appear after SMS import on first run? | (a) Restore existing backup is the default (older backup likely contains curated/manual data; SMS rows can be re-imported); prompt stays after SMS disclosure but shows the choice. (b) Keep local / save-as-new is the default. (c) Move the Drive prompt before SMS import so restoring can happen before local rows exist. | (a) as the default choice; consider (c) as a separate ordering improvement, to be confirmed by the HTL. |
| Q-BKP3 | How should the existing file be preserved when the user chooses to keep local data? | (a) Never overwrite: keeping local saves to a new file; existing file untouched. (b) Explicit overwrite only after confirmation plus a timestamped/safety copy of the old file. (c) Explicit overwrite after confirmation with no copy. | (a) — simplest and avoids SAF/Drive copy limitations; (b) only if the HTL wants an in-app overwrite path. |
| Q-BKP4 | Does the rule apply to every source of non-empty local data and to every link entry point? | (a) Yes — any link to an existing non-empty file when local has any non-deleted transaction (SMS import, manual add or Auto Backup restore), from the first-run prompt or the menu **Google Drive backup** dialog. (b) Only after a reinstall/first-run prompt. | (a) — one consistent rule; the same danger exists from any non-empty local state. |
| Q-BKP5 | What should the menu's existing-backup path do, and how should `docs/install.md` be corrected? D60 says the linked `.xlsx` is backup-only and restore uses Import Transactions or Bulk; `docs/install.md` lines 63–66 still document **Use an existing backup** (restore + re-link); v0.17.17 shows **Link an existing Excel file**. | (a) Keep restore-and-link with the explicit Q-BKP1 choice. (b) Link only; restore via Import Transactions (D60), never writing local rows over the file before a choice. (c) Three separate actions: Link existing (no write until chosen), Restore from existing, Save local as new. | (c) — the intents are distinct and it matches D60's backup-only statement; update `docs/install.md` wording once decided. |

## 11.5 Scope boundaries

**In scope:** linking an existing Google Drive/SAF `.xlsx` backup file when the local dataset or the file is non-empty; the first-run **Google Drive backup** prompt and the menu **Google Drive backup** path; preventing overwrite of an existing non-empty file and defining the explicit choice; acceptance criteria AC-21–AC-25.

**Out of scope:** changing the ten-column `.xlsx` format or its data-only contents (D60, D129); Android Auto Backup mechanics (D28); hidden JSON restore (D62); historic/bulk import rules (D46, D61); SMS parsing/import rules (D51, D57); migrating existing linked files; Drive API/OAuth integration (D28).

# 12. External platform references

The following current official guidance informed the SMS-permission notes in this document. Product/legal review should re-check the policies at implementation and release time because platform requirements can change.

**Google Play – Use of SMS or Call Log permission groups:** [<u>Permitted uses and exceptions</u>](https://support.google.com/googleplay/android-developer/answer/17225965?hl=en)

**Google Play – Permissions and APIs that access sensitive information:** [<u>SMS and call log restrictions</u>](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en)

**Android Developers – Minimize permission requests:** [<u>SMS Retriever and User Consent guidance</u>](https://developer.android.com/privacy-and-security/minimize-permission-requests)

**Google for Developers – Choose an SMS verification API:** [<u>SMS Retriever vs SMS User Consent</u>](https://developers.google.com/identity/sms-retriever/choose-an-api)

# Appendix A – Screen references supplied

The following images are the UI references used to derive the screen-level requirements. They are reproduced here for traceability.

## A1. Login screen

![Login screen](../mockups/1-login.png)

## A2. Expense Manager screen

![Expense Manager screen](../mockups/2-expense-manager.png)

## A3. All Transactions screen

![All Transactions screen](../mockups/3-all-transactions.png)

## A4. Transaction Info screen

![Transaction Info screen](../mockups/4-transaction-info.png)

**End of document**
