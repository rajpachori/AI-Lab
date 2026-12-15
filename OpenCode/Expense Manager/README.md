# Expense Manager — Android

Personal expense tracking for India: transactions are extracted from bank SMS, classified,
and presented as an expense tree (All → year → month), a transaction list, and a detail view.

Four screens, India-only (`en-IN`, INR), single user, offline-first.

## Repository layout

```
docs/        Source PRD, solution architecture, decision log, API contract, progress
mockups/     The four reference screens the UI is measured against
app/         Android client (Kotlin + Jetpack Compose) — created in S2
server/      ASP.NET Core backend — Stage C only (S11), not present yet
```

## Start here

| Document | What it answers |
|---|---|
| [docs/requirements.md](docs/requirements.md) | What the product must do, screen by screen, with IDs (`TREE-06`, `INFO-04`) |
| [docs/architecture.md](docs/architecture.md) | As-built v1 architecture: device-only app, layers, persistence, flows |
| [docs/architecture-target.md](docs/architecture-target.md) | Deferred target (S11/S12): ASP.NET Core backend, REST API, relational database |
| [docs/decisions.md](docs/decisions.md) | **Answers to every open question.** Read before writing code |
| [docs/api-contract.md](docs/api-contract.md) | Data shapes shared by the local repository and the future backend |
| [docs/progress.md](docs/progress.md) | Where the build is, and what "done" means for the current session |

## Status

Design complete, implementation starting at **S2**. See `docs/progress.md`.

Deliberate v1 choices, recorded as decisions:

- **Device-only.** Room on the phone, no backend, no SMS content leaves the device (`D10`).
- **Corpus-driven SMS.** Parsers are real and tested against sample messages; the
  `READ_SMS` source is added last (`S9`), because Play approval is a release gate, not a
  build gate.
- **Money as integer paise** (`D16`), formatted to INR at the UI edge.

## Building

Requires Android Studio (bundled JDK 21), Android SDK 35/36, and an emulator or device.
The Gradle wrapper arrives with the project in S2:

```powershell
./gradlew assembleDebug
./gradlew installDebug
```

## Working with an AI agent

- One session per row in `docs/progress.md`; one screen or one concern per session.
- Point the agent at file paths and requirement IDs — don't paste whole documents.
- Ask for a plan, approve it, then let it code; finish every session with a build.
- Pin dependency versions in `gradle/libs.versions.toml`; never let the model guess them.
- If something is undecided, it goes in `docs/decisions.md`, not into the code.
