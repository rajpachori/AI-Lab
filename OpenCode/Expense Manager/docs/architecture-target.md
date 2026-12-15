**SOLUTION ARCHITECTURE - TARGET (DEFERRED)**

**Expense Manager Android App**

Service-Based Architecture Proposal

| DOCUMENT VERSION<br>1.0 | ARCHITECTURE STYLE<br>Service-Based / Layered | BACKEND DEPLOYMENT<br>Single application |
|---|---|---|

> **Status: target architecture, deferred to S11/S12 (D115).**
> This is the original architecture proposal, kept verbatim as the design target for
> the ASP.NET Core backend, REST API and relational database. It is **not what v1
> runs today**: v1 is device-only per D10 and has no login per D34. The as-built
> architecture is [architecture.md](architecture.md). Where this document and
> [decisions.md](decisions.md) disagree, the decision log wins.

# 1. Executive Recommendation

Adopt a modular, service-based architecture implemented as a single ASP.NET Core backend application. Organize the application into distinct business services and layers, but deploy and operate the backend as one application initially. This gives the Expense Manager clear separation of responsibilities without introducing the deployment, networking and operational overhead of Microservices.

> Architecture decision
>
> One Android app + one ASP.NET Core backend + one relational database. Business services are logical modules within the backend, not independently deployed services.


The application will collect relevant transaction SMS messages with user consent, extract transaction details, identify the financial institution, classify the transaction as income or expense, assign a category, and make the resulting records available through the four-screen user journey.

# 2. Architecture Overview

> ANDROID APPLICATION
>
> Kotlin UI \| SMS permission and ingestion \| Local preferences / secure storage \| REST API client


**↓ HTTPS / REST + JWT**

> ASP.NET CORE API / PRESENTATION LAYER
>
> Controllers \| DTO validation \| Authentication / authorization \| API versioning


**↓**

| SMS Processing<br>Filter, parse and normalize transaction messages | Institution Identification<br>Resolve bank / card / wallet / UPI provider |
|---|---|
| Transaction Management<br>Create, update, deduplicate and retrieve records | Categorization<br>Assign merchant and expense category |
| Income / Expense Classification<br>Determine debit, credit, refund or transfer | Expense Aggregation & Reporting<br>Calculate All / year / month totals |


**↓**

> DATA ACCESS LAYER
>
> Repositories \| Entity Framework Core \| Unit of Work / database transactions \| Query projections


**↓**

> SHARED RELATIONAL DATABASE
>
> Users \| Institutions \| Transactions \| Categories \| Merchant mappings \| Processing metadata


*Cross-cutting: logging · monitoring · configuration · encryption · audit trail*

# 3. Application Components and Responsibilities

| **Component**                             | **Primary responsibility**                                                                                                                                   |
|-------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Android application                       | Login / OTP experience, screen navigation, SMS permission and ingestion, local preferences, secure token storage, API communication.                         |
| API / presentation layer                  | Expose REST endpoints, validate requests, enforce authentication/authorization, map requests to business services, return consistent responses.              |
| SMS Processing Service                    | Identify candidate transaction messages, parse fields, normalize dates and amounts, detect message format and parsing confidence.                            |
| Institution Identification Service        | Identify the bank, card issuer, wallet, UPI provider or other financial institution using sender identifiers, message patterns and known account references. |
| Transaction Management Service            | Create, retrieve, update and delete/soft-delete transactions; prevent duplicates; support user corrections and transaction detail retrieval.                 |
| Categorization Service                    | Assign a category such as Health, Shopping, Groceries, Utilities or Travel using merchant mappings, keywords and user corrections.                           |
| Income / Expense Classification Service   | Determine debit, credit, refund or transfer using message semantics and transaction context. Flag uncertain cases for user review.                           |
| Expense Aggregation and Reporting Service | Calculate the All, year and month totals used by the Expense Manager tree view and transaction summary screen.                                               |
| Data access layer                         | Encapsulate database access through repositories and Entity Framework Core; manage transactions, queries and persistence.                                    |
| Relational database                       | Store users, institution definitions, transactions, categories, merchant mappings, processing status and audit metadata.                                     |

# 4. Key End-to-End Processing Flow

1.  User signs in using the mobile number and OTP. The backend verifies the OTP and issues an authenticated session/token.

2.  The Android app requests the relevant SMS permission and explains why transaction messages are needed. SMS access must be limited to the agreed scope and consent.

3.  The app identifies candidate financial transaction messages and submits the required message content or extracted fields to the backend over HTTPS.

4.  The SMS Processing Service parses the sender, amount, currency, transaction date/time, merchant/description, account or card suffix, reference and available balance when present.

5.  The Institution Identification Service resolves the issuing bank or financial institution. Unrecognized senders are retained as unknown rather than assigned an unreliable institution.

6.  The Income / Expense Classification Service determines the transaction direction. Refunds, reversals and transfers should be represented distinctly where the source message supports it.

7.  The Categorization Service assigns a category using known merchant rules, message keywords and user-defined mappings. Low-confidence results are marked for review.

8.  The Transaction Management Service checks for duplicates and persists the transaction. A user can correct the institution, category, direction or other editable fields.

9.  The Expense Aggregation and Reporting Service calculates totals for All, year and month nodes. The UI reads these values through the API.

10. The All Transactions screen lists transactions for the selected period. Selecting a row opens Transaction Info, including the original SMS information where available.

# 5. Proposed Data Entities

| **Entity**           | **Representative fields**                                                                                                                                                                               |
|----------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| User                 | UserId, MobileNumber, VerificationStatus, CreatedAt, LastLoginAt                                                                                                                                        |
| FinancialInstitution | InstitutionId, Name, InstitutionType, SenderPatterns, IsActive                                                                                                                                          |
| Transaction          | TransactionId, UserId, InstitutionId, Amount, Currency, Direction, TransactionType, Merchant, CategoryId, TransactionDateTime, AccountSuffix, ReferenceNumber, Notes, SourceMessageId, ProcessingStatus |
| Category             | CategoryId, Name, ParentCategoryId, IsActive                                                                                                                                                            |
| MerchantMapping      | MappingId, MerchantPattern, NormalizedMerchant, CategoryId, InstitutionId (optional), Confidence / Priority                                                                                             |
| SmsProcessingRecord  | RecordId, UserId, MessageFingerprint, Sender, ReceivedAt, ParseStatus, ParseVersion, ErrorCode                                                                                                          |
| UserCategoryRule     | RuleId, UserId, MatchPattern, CategoryId, Priority, IsActive                                                                                                                                            |

*This is a logical starting model, not a finalized physical database schema. Data types, indexes, retention, relationships and normalization should be confirmed during detailed design.*

# 6. Recommended Technology Stack

| **Area**          | **Recommendation**                                                                       |
|-------------------|------------------------------------------------------------------------------------------|
| Android client    | Kotlin; Android platform APIs; Jetpack libraries as appropriate                          |
| Backend           | ASP.NET Core Web API on a supported .NET LTS release                                     |
| Architecture      | Layered solution with internal business-service modules                                  |
| Database          | SQL Server or PostgreSQL (select one for the first release)                              |
| ORM / data access | Entity Framework Core                                                                    |
| API style         | REST over HTTPS; versioned endpoints; JSON payloads                                      |
| Authentication    | Mobile OTP verification followed by short-lived access tokens and refresh-token strategy |
| Hosting           | Azure App Service or equivalent managed application hosting                              |

# 7. Deployment and Runtime Model

- Android application: distributed through the selected Android application channel.

- Backend: one ASP.NET Core application deployment containing controllers, business services and data access code.

- Database: one managed relational database instance/schema for the application, with backups and access restrictions.

- Background work: begin with hosted background processing in the backend application. Do not introduce a separate queueing platform unless measured volume or processing latency requires it.

- Environments: maintain separate Development, Test/UAT and Production configurations, credentials and data stores.

> Keep the service boundaries logical
>
> For example, SMS Processing Service and Categorization Service should have separate classes/interfaces and tests, but they do not need separate APIs, databases, containers or deployment pipelines in the initial design.


# 8. Security, Privacy and Operational Requirements

| **Concern**             | **Requirement / guidance**                                                                                                                                                      |
|-------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| SMS consent and scope   | Explain the purpose before requesting permission. Process only messages relevant to the supported financial transaction use case; do not access or upload the entire inbox.     |
| Platform policy gate    | Validate Android SMS permission availability and current Google Play policy eligibility before selecting the distribution approach. Store listing approval must not be assumed. |
| Data minimization       | Transmit only fields needed to create a transaction. Decide explicitly whether raw SMS text is required; if retained, define purpose, access controls and retention period.     |
| Transport and storage   | Use HTTPS/TLS for API traffic. Protect tokens and sensitive data at rest; never store OTPs or credentials in application logs.                                                  |
| Authorization           | Scope every transaction query and mutation to the authenticated user. Enforce ownership in the backend, not only in the Android UI.                                             |
| Audit and observability | Log processing outcomes, parser version, error codes and important user corrections without logging unnecessary sensitive SMS content.                                          |
| Duplicate prevention    | Use a message fingerprint and transaction attributes to reduce duplicate records when messages are re-read or synchronized more than once.                                      |
| Failure handling        | Support retries for transient API/network failures, idempotent submission, and a visible review state for messages that cannot be parsed confidently.                           |

# 9. API Surface - Initial Candidate

| **Method** | **Endpoint**                    | **Purpose**                                                                             |
|------------|---------------------------------|-----------------------------------------------------------------------------------------|
| POST       | /api/v1/auth/otp/request        | Request an OTP for the mobile number.                                                   |
| POST       | /api/v1/auth/otp/verify         | Verify OTP and establish an authenticated session.                                      |
| POST       | /api/v1/sms/transactions/import | Submit candidate transaction SMS content or extracted transaction data.                 |
| GET        | /api/v1/transactions            | Retrieve transactions with date, year, month, category and paging filters.              |
| GET        | /api/v1/transactions/{id}       | Retrieve the transaction details, including SMS information permitted for display.      |
| PATCH      | /api/v1/transactions/{id}       | Update editable transaction details, such as category, institution, direction or notes. |
| GET        | /api/v1/expenses/summary        | Retrieve All, year and month expense totals for the tree view.                          |
| GET        | /api/v1/reference/categories    | Retrieve available categories.                                                          |
| GET        | /api/v1/reference/institutions  | Retrieve supported financial institutions.                                              |

*Endpoint names are illustrative and should be finalized with the API contract and authentication model.*

# 10. Implementation Phases

| **Phase**                                | **Scope**                                                                                                                               |
|------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|
| Phase 1 - Foundation                     | Create Android shell, OTP flow, backend project structure, database schema, authentication and CI/CD for the single backend deployment. |
| Phase 2 - Transaction ingestion          | Implement SMS permission/consent flow, candidate message selection, parsing, institution identification and duplicate protection.       |
| Phase 3 - Classification and maintenance | Implement income/expense classification, categories, merchant mappings, manual correction and transaction detail APIs.                  |
| Phase 4 - Screens and aggregation        | Implement All/year/month totals, All Transactions list, filters and Transaction Info with SMS display.                                  |
| Phase 5 - Hardening and release          | Complete security/privacy review, SMS policy validation, performance testing, monitoring, backups and staged rollout.                   |

# 11. Decisions to Confirm Before Detailed Design

- Confirm the distribution channel (private/internal or Google Play) and validate SMS permission and policy eligibility before finalizing the ingestion design.

- Choose on-device, backend or hybrid SMS parsing. A hybrid approach can filter candidate messages locally and submit only relevant content for parsing.

- Confirm the first-release financial institutions, sender IDs and SMS formats to be supported.

- Define the treatment of refunds, reversals and transfers between a user's own accounts in expense totals.

- Confirm first-release support for multiple currencies / devices, SMS retention requirements and the database choice (SQL Server or PostgreSQL).
