# API Contract — v1

Status: **draft, contractual for the Android client**.
Derived from [architecture-target.md](architecture-target.md) §9 and [requirements.md](requirements.md) §3–§5.
Decisions referenced as `Dnn` are in [decisions.md](decisions.md).

In v1 there is **no server** (D10). This contract is implemented twice:

1. **Now** — by `TransactionRepository` on device, returning these exact shapes from the
   versioned JSON snapshot (D10; no Room in this build). A fake implementation backs tests.
2. **Stage C** — by the ASP.NET Core backend, at which point the HTTP implementation
   replaces the local one behind the same interface.

Writing the shapes once, here, is why the two never drift. Any change to this file is a
change to both implementations.

---

## 1. Conventions

| Concern | Rule |
|---|---|
| Base path | `/api/v1` |
| Transport | HTTPS only. `http://10.0.2.2:5000` for the emulator against a dev server |
| Auth | `Authorization: Bearer <accessToken>` on everything except the two OTP endpoints |
| Content type | `application/json; charset=utf-8` |
| Money | `{"amountMinor": 49900, "currency": "INR"}` — integer minor units (paise). Never a float (D16) |
| Time | ISO-8601 with offset, e.g. `2026-06-30T11:02:00+05:30`. Server also returns `occurredAtUtc` epoch millis for sorting |
| IDs | Opaque strings. The client never parses them |
| Paging | `?page=0&size=50`, `size` max 200. Responses carry `items`, `page`, `size`, `total` |
| Nullability | A field that could not be parsed is `null`, never `""` and never a guess (§7.1) |
| Unknown fields | Clients must ignore unknown properties (forward compatibility) |

## 2. Enums

```text
Direction     EXPENSE | NON_EXPENSE
ParseStatus   PARSED | NEEDS_REVIEW | FAILED
Instrument    DEBIT_CARD | CREDIT_CARD | UPI | NETBANKING | WALLET | UNKNOWN
Scope         ALL | YEAR | MONTH
```

`Direction` drives totals: only `EXPENSE` counts. `NON_EXPENSE` covers income,
transfers and refunds; a `Refund` category never contributes to any total (D55).

## 3. Resources

### 3.1 Transaction

```json
{
  "id": "txn_01J8Z3K4",
  "merchant": "Kims Hospital B",
  "description": "Medicine",
  "amountMinor": 49900,
  "currency": "INR",
  "direction": "EXPENSE",
  "instrument": "DEBIT_CARD",
  "category": { "id": "cat_health", "name": "Health" },
  "institution": { "id": "inst_icici", "name": "ICICI", "accountSuffix": "870" },
  "occurredAt": "2026-06-30T11:02:00+05:30",
  "occurredAtUtc": 1782787920000,
  "notes": "Medicine",
  "parseStatus": "PARSED",
  "sourceSms": {
    "sender": "ICICIB",
    "receivedAt": "2026-06-30T11:02:14+05:30",
    "body": "ICICI Bank Debit Card XX870 spent INR 499 at Kims Hospital B on 30-Jun 11:02 AM.",
    "messageId": "sms_88213",
    "reference": "123456789012",
    "fingerprint": "9f2c..."
  },
  "userEdited": false,
  "createdAt": "2026-06-30T11:02:20+05:30",
  "updatedAt": "2026-06-30T11:02:20+05:30",
  "deletedAt": null
}
```

Notes:

- `merchant` is required in the response. When parsing finds nothing, use the literal
  `"Unknown merchant"` rather than `null`, so the row never renders blank (§3.3).
- `accountSuffix` is **masked only** (last 3–4 digits). Never a full number (§8).
- `sourceSms` is absent for manually-created transactions and read-only when present.
- For SMS-imported rows, `sourceSms.reference` (normalised bank/UPI reference) is the
  dedup identity when present; otherwise `sourceSms.fingerprint` (SHA-256 of sender,
  receipt instant and body) is. At least one is present for imported rows, and neither
  is accepted in a PATCH (§4.6).
- `userEdited = true` means a human changed a field; auto-classification must not
  overwrite it (D03).

### 3.2 Summary (tree)

```json
{
  "scope": "ALL",
  "total": { "amountMinor": 89214500, "currency": "INR" },
  "years": [
    {
      "year": 2026,
      "total": { "amountMinor": 49132000, "currency": "INR" },
      "months": [
        { "month": 6, "total": { "amountMinor": 13196300, "currency": "INR" } },
        { "month": 5, "total": { "amountMinor": 8245000, "currency": "INR" } }
      ]
    }
  ]
}
```

Contract requirements, directly from PRD §3.2:

- `total` at every level uses the same inclusion rule (D01/D02).
- A year total equals the sum of its months; the root equals the sum of years.
- Only periods that contain transactions are returned.
- Ordering: years descending, months descending.
- An empty dataset returns `total.amountMinor = 0` and `years: []` — never `null`.

**Fixture check** (usable as a test): Jun–Jan 2026 must total `49132000` paise,
2025 must total `40082500`, and the root must be `89214500`.

### 3.3 Category / Institution

```json
{ "id": "cat_health", "name": "Health", "icon": "health", "isActive": true }
{ "id": "inst_icici", "name": "ICICI", "type": "BANK", "isActive": true }
```

`icon` is a stable key resolved by the client to a local drawable; never a URL.

## 4. Endpoints

### 4.1 `POST /auth/otp/request`

```json
{ "mobile": "9876543210", "countryCode": "+91" }
```

`202 Accepted`

```json
{ "expiresInSeconds": 300, "resendAfterSeconds": 30, "attemptsRemaining": 3 }
```

`400` `INVALID_MOBILE` · `429` `RESEND_COOLDOWN` (includes `retryAfterSeconds`) ·
`503` `SERVICE_UNAVAILABLE`

### 4.2 `POST /auth/otp/verify`

```json
{ "mobile": "9876543210", "otp": "123456" }
```

`200 OK`

```json
{
  "accessToken": "eyJ...",
  "refreshToken": "def...",
  "expiresInSeconds": 900,
  "user": { "id": "usr_01J8", "mobile": "+919876543210" }
}
```

`400` `OTP_INVALID` · `410` `OTP_EXPIRED` · `429` `OTP_ATTEMPTS_EXCEEDED` ·
`401` `UNAUTHENTICATED`

Client rule (PRD §3.1): a repeated tap must not issue two requests — the ViewModel
guards on in-flight state, not the button's enabled flag alone.

### 4.3 `POST /sms/transactions/import`

Idempotent. Re-submitting the same messages must not create duplicates (SMS-09, AC-10).

```json
{
  "messages": [
    {
      "messageId": "sms_88213",
      "sender": "ICICIB",
      "body": "ICICI Bank Debit Card XX870 spent INR 499 at ...",
      "receivedAt": "2026-06-30T11:02:14+05:30"
    }
  ]
}
```

`200 OK`

```json
{
  "accepted": 1,
  "duplicates": 0,
  "rejected": 0,
  "transactions": [ { "...": "Transaction resource" } ]
}
```

A message that cannot be parsed confidently is stored as `parseStatus: NEEDS_REVIEW`
with `category: {"id":"cat_uncategorized","name":"Uncategorized"}` — never a guessed
category (AC-11).

### 4.4 `GET /transactions`

Query: `scope` (`ALL|YEAR|MONTH`, default `ALL`), `year`, `month` (1–12), `from`, `to`,
`categoryId`, `direction`, `q` (merchant/notes substring), `page`, `size`.

```json
{
  "items": [ { "...": "Transaction" } ],
  "page": 0, "size": 50, "total": 137,
  "summary": { "amountMinor": 13196300, "currency": "INR" }
}
```

Sort: `occurredAt` descending, then `id` descending for determinism (TXN-08).

### 4.5 `GET /transactions/{id}`

`200` Transaction · `404` `NOT_FOUND` · `403` `FORBIDDEN` (wrong owner — never 404-leak
another user's id in production).

### 4.6 `PATCH /transactions/{id}`

Partial update; only these fields are editable (D03, D04, D06):

```json
{ "categoryId": "cat_health", "direction": "EXPENSE", "notes": "Medicine", "merchant": "Kims Hospital" }
```

`200` updated Transaction with `userEdited: true`. `409` `SOURCE_IMMUTABLE` if a client
attempts to change `amountMinor`, `currency` or `sourceSms`. Totals are recomputed
server-side (TREE-08) — the client must not patch its own aggregates.

### 4.7 `GET /expenses/summary`

Query: `scope=ALL` · `scope=YEAR&year=2026` · `scope=MONTH&year=2026&month=6`.

Returns the §3.2 shape. `scope=MONTH` still returns the enclosing year list so the tree
can stay expanded without a second call.

### 4.8 `GET /reference/categories`

```json
{ "items": [ { "...": "Category" } ] }
```

Seeded with the 12 categories in D15. Cached on device; refresh on app start.

### 4.9 `GET /reference/institutions`

```json
{ "items": [ { "...": "Institution" } ] }
```

## 5. Errors

Every non-2xx response:

```json
{
  "error": {
    "code": "OTP_INVALID",
    "message": "That code is not correct. Try again.",
    "details": { "attemptsRemaining": 2 },
    "traceId": "0HM..."
  }
}
```

`message` is safe to show to a user verbatim. `details` is machine-readable and may be
absent. Never include SMS bodies, tokens, or full card/account numbers in errors or logs
(§8, AC-12).

| HTTP | Code | Meaning |
|---|---|---|
| 400 | `INVALID_MOBILE` | Not a 10-digit Indian mobile |
| 400 | `VALIDATION_FAILED` | Generic field validation |
| 400 | `OTP_INVALID` | Wrong code, attempts remain |
| 401 | `UNAUTHENTICATED` | Missing/expired token |
| 403 | `FORBIDDEN` | Authenticated, not the owner |
| 404 | `NOT_FOUND` | No such resource |
| 409 | `SOURCE_IMMUTABLE` | Attempt to edit a read-only parsed field |
| 410 | `OTP_EXPIRED` | Code aged out |
| 429 | `OTP_ATTEMPTS_EXCEEDED` | Too many wrong codes |
| 429 | `RESEND_COOLDOWN` | Resend requested too early |
| 503 | `SERVICE_UNAVAILABLE` | Downstream provider failure |

## 6. Auth token handling

- Access token ~15 min; refresh token ~30 days, rotated on use.
- Store both in `EncryptedSharedPreferences`, never in `SharedPreferences` or logs.
- A `401` triggers one refresh-and-retry; a second `401` clears the session and returns
  to Login without a partial screen.

## 7. Versioning

The path carries the major version. Additive fields are non-breaking; removing or
renaming a field requires `/api/v2`. Clients tolerate unknown fields (§1).
