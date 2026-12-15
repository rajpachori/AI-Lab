# Expense Manager — Android

Personal expense tracking for India: transactions are extracted from bank SMS, classified,
and presented as an expense tree (All → year → month), a transaction list, and a detail view.

Four screens, India-only (`en-IN`, INR), single user, offline-first.

## Repository layout

```
docs/        Requirements, architecture, decision log, API contract, pipeline, release,
             progress, install notes
mockups/     The four reference screens the UI is measured against
app/         Android client (Kotlin + Jetpack Compose)
maestro/     Maestro UI flows (smoke, tree, add-cash-expense, transaction-info)
tools/       Local scripts: Maestro runner, release step, dashboard, helpers
Jenkinsfile  The four gates and the Maestro stage on the local Jenkins controller
.opencode/   OpenCode commands, plugins and skills
opencode.jsonc  Project settings for OpenCode
```

The ASP.NET Core backend described in `docs/architecture-target.md` (S11/S12) is deferred
and is not present in this repository.

## Start here

| Document | What it answers |
|---|---|
| [docs/requirements.md](docs/requirements.md) | What the product must do, screen by screen, with IDs (`TREE-06`, `INFO-04`) |
| [docs/architecture.md](docs/architecture.md) | As-built v1 architecture: device-only app, layers, persistence, flows |
| [docs/architecture-target.md](docs/architecture-target.md) | Deferred target (S11/S12): ASP.NET Core backend, REST API, relational database |
| [docs/decisions.md](docs/decisions.md) | **Answers to every open question.** Read before writing code |
| [docs/api-contract.md](docs/api-contract.md) | Data shapes shared by the local repository and the future backend |
| [docs/pipeline.md](docs/pipeline.md) | The seven pipeline steps: test gates, ktlint, lint, Jenkins CI, Maestro UI tests, signed release |
| [docs/install.md](docs/install.md) | Sideloading the APK (debug build) |
| [docs/release.md](docs/release.md) | Local signed release: one-time key setup, output layout, smoke check |
| [docs/progress.md](docs/progress.md) | Where the build is, and what "done" means for the current session |

## Status

**v0.17.16**, VersionCode 53. 461 unit tests and four Maestro UI flows pass locally and in
Jenkins; ktlint and Android lint (errors only, with a baseline ledger) are clean. See
`docs/progress.md` for the session log and known limitations.

Deliberate v1 choices, recorded as decisions:

- **Device-only.** A versioned, atomic JSON snapshot in the app's files directory backs the
  repository — no backend, no Room, no SMS content leaves the device (`D10`, `D115`).
- **India only** (`en-IN`, INR Indian digit grouping, `+91` input); direction is exactly
  Expense and Non Expense, with `Income` as a category; refunds contribute nothing to a total.
- **Corpus-driven SMS.** Parsers are real and tested against sample messages; the
  `READ_SMS` source is added last, because Play approval is a release gate, not a build gate.
- **Money as integer paise** (`D16`), formatted to INR at the UI edge.
- **Local signed release.** The final APK is built, signed, verified and smoke-tested by
  `tools/release.ps1`; there is no public distribution or Play upload (`D11`, `D125`).

## Engineering governance dashboard

The project ships a generated single-page **Governance Dashboard - Expense Manager**
(`tools/dashboard.ps1`, `D103`) with three tabs: **Delivery Pipeline** (the seven pipeline
steps with their state, the four local gates, the signed release evidence, the Jira board,
the Jenkins CI card and recent commits), plus **FinOps** and **Compliance**.

Every figure is read from a file that already exists — test XML, ktlint and lint reports, APK
metadata, `git`, `docs/pipeline.md`, Maestro reports, release history and the Jira board or its
dated snapshot — so the page cannot disagree with the build it describes.

Regenerate and open it with:

```powershell
cd "C:\AI-Lab\OpenCode\Expense Manager"
.\tools\dashboard.ps1 -Open
```

or run `/dashboard` in an OpenCode session. The page lands at
`build-artifacts/dashboard.html`, alongside the sideload APKs and the release history folder.
It is a local, git-ignored artifact, separate from the app itself: it is not part of the APK
and is not committed. See `docs/pipeline.md` for what each card reads and how to refresh the
snapshot fallbacks.

## Building

Requires Android Studio (bundled JDK 21), Android SDK 35/36, and an emulator or device.

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:ktlintCheck :app:lintDebug :app:assembleDebug --console=plain
```

## Working with an AI agent

- One session per row in `docs/progress.md`; one screen or one concern per session.
- Point the agent at file paths and requirement IDs — don't paste whole documents.
- Ask for a plan, approve it, then let it code; finish every session with a build.
- Pin dependency versions in `gradle/libs.versions.toml`; never let the model guess them.
- If something is undecided, it goes in `docs/decisions.md`, not into the code.
