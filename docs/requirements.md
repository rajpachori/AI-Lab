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
| TREE-01 | Display a root-level All row with the aggregate amount for all available transactions.           | Must         | Aggregation definition is subject to the decision in Section 8.                  |
| TREE-02 | Display transaction years beneath All, with one aggregate amount per year.                       | Must         | Show only years with transactions unless the product owner requests empty years. |
| TREE-03 | Allow the user to expand/collapse each year to show/hide its months.                             | Must         | Use a visible chevron or equivalent affordance.                                  |
| TREE-04 | Display months under each year with an aggregate amount for that month.                          | Must         | Months must be grouped under the correct year.                                   |
| TREE-05 | Allow the user to select All, a year or a month.                                                 | Must         | The selected row must have a clear visual state.                                 |
| TREE-06 | On selection, navigate to All Transactions with the selected period applied.                     | Must         | All = all-time; year = that year; month = that month.                            |
| TREE-07 | Display years in descending order and months from January to December or latest-to-oldest.       | Should       | Recommended default: newest year first and newest month first.                   |
| TREE-08 | Recalculate and refresh displayed totals when a transaction is imported, edited or reclassified. | Must         | Totals must remain consistent with the transaction query.                        |
| TREE-09 | Provide search and filter entry points in the toolbar.                                           | Should       | Detailed behaviour and filter dimensions are to be defined.                      |
| TREE-10 | Support scrolling when the number of years/months exceeds the visible screen area.               | Must         | Keep the toolbar available or use standard Android scrolling behaviour.          |

### Hierarchy and calculation rules

- All is the root node. Year nodes are children of All. Month nodes are children of their corresponding year.

- A month total must equal the aggregation of transactions assigned to that calendar month. A year total must equal the aggregation of its months. The All total must equal the aggregation across all included years.

- The same currency and direction-inclusion rule must be used consistently at All, year and month levels.

- If no transactions exist for a period, show a zero or an empty-state label consistently; do not show a misleading blank amount.

- A newly imported transaction must appear in the correct year/month after parsing and classification are complete.

## 3.3 Screen 3 – All Transactions

Reference: “3. All_transactions_screen”. The screen contains a back action, All Transactions title, selected month dropdown, three toolbar icons, a circular period-total visual and a scrollable transaction list. Each row contains an icon, merchant/counterparty name, category or description, amount, direction marker and transaction date.

### Functional requirements

| **ID** | **Requirement**                                                                                    | **Priority** | **Notes / rule**                                                              |
|--------|----------------------------------------------------------------------------------------------------|--------------|-------------------------------------------------------------------------------|
| TXN-01 | Display the All Transactions title and the currently selected period.                              | Must         | The period is inherited from the tree selection.                              |
| TXN-02 | Provide a period selector/dropdown to change the displayed month/period.                           | Must         | Changing the period refreshes both summary and list.                          |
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

# 10. External platform references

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
