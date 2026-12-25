# Expense Manager — project instructions

Native Android app (Kotlin + Jetpack Compose) for personal expense tracking in India.
Data is local-only: no backend, no login, no Room. `docs/architecture.md` is the
as-built v1 architecture; the ASP.NET Core backend described in
`docs/architecture-target.md` is the long-term target (S11/S12) and is **deferred** —
do not build it.

## Read first

| File | Why |
| --- | --- |
| `docs/requirements.md` | Screen-by-screen behaviour; section IDs such as `TREE-06`, `INFO-04`, `AC-10` |
| `docs/decisions.md` | **Authoritative** answers (D01–D73). If a question is not answered there, ask — never invent a decision in code |
| `docs/progress.md` | Session status, toolchain baseline, release notes, known gaps |
| `docs/install.md` | Sideloading the debug APK |
| `docs/release.md` | Local signed release setup, artifacts and smoke check (Step 7, D125) |
| `docs/agents.md` | Agent roles, authority matrix and handoff contract (Lead, Product Owner, Developer, Tester; D128) |
| `docs/jira-map.md` | Jira key → requirement ID traceability |

## Layout

The git root is the **AI-Lab** umbrella directory; this project is one folder inside
it, so repository paths carry an `OpenCode/Expense Manager/` prefix.

```text
C:\AI-Lab                            git root, private repo `AI-Lab`
  OpenCode/Expense Manager/          this project — run every command from here
    AGENTS.md                        project rules (this file)
    opencode.jsonc                   OpenCode settings for this project
    .opencode/                       OpenCode commands, plugins and skills
    app/                             Gradle root (settings.gradle.kts, gradlew.bat)
    app/app/                         Android application module
    app/app/src/main/java/com/rajpachori/expensemanager/
      data/                          SMS parsing, imports, reconcile, accounts, backup, export
      ui/                            screens: tree, transactions, detail, reconcile, accounts
      ui/theme/                      colour, type and spacing tokens
    app/app/src/test/java/...        JUnit 4 unit tests
    docs/                            requirements, decisions, progress, install, release
    Jenkinsfile                      the four gates on the local Jenkins controller (D105)
    build-artifacts/                 sideload APKs and release history (git-ignored)
```

Open an OpenCode session in `C:\AI-Lab\OpenCode\Expense Manager`, not in `C:\AI-Lab`,
so this file and the project `.opencode/` directory are discovered.

## Build and verify

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:ktlintCheck :app:lintDebug :app:assembleDebug --console=plain
```

- Every unit test must pass (460 tests, 0 failures at v0.17.16).
- `:app:ktlintCheck` is the formatting gate: `android_studio` style, composables exempt from
  the lowercase-function rule, line length off. Fix with `:app:ktlintFormat`, never by hand.
- `:app:lintDebug` gates **errors only**; warnings are reported but never block. Debt that
  predates the gate is frozen in `app/app/lint-baseline.xml`, so only a new finding fails.
  The baseline is reviewed when it changes — never regenerate it to silence a real error.
- Build output is redirected outside the repo by
  `~/.gradle/init.d/local-build-dir.gradle` to
  `%LOCALAPPDATA%\Temp\opencode\em-build`. Never commit `build/`, `.gradle/`,
  `.kotlin/`, `build-artifacts/` or `demo/`.
- Refresh the sideload copy:

```powershell
Copy-Item "$env:LOCALAPPDATA\Temp\opencode\em-build\app\outputs\apk\debug\app-debug.apk" `
  "build-artifacts\expense-manager-debug.apk" -Force
```

- If Gradle cannot find a JDK:
  `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`.
- The same four tasks also run on the local Jenkins controller: job
  `expense-manager-verify` from `Jenkinsfile`, on `http://127.0.0.1:8080`, with a JUnit
  trend and the dashboard CI card (D105). The controller is LTS **2.580.3** and its MCP
  endpoint is wired into `opencode.jsonc` as `mcp.servers.jenkins`, which reads its
  credential from `JENKINS_MCP_AUTH` in the environment - never commit that value (D106).
  The agent authenticates as the restricted `jenkinsadmin` user (Overall/Read, Job/Read,
  Job/Build only; D108), not `admin`. Setup, upgrade steps and traps are in `docs/pipeline.md`.
- GitHub is read-only through the official remote MCP server (`mcp.servers.github`, D109):
  `X-MCP-Readonly` is enforced server-side and `GITHUB_MCP_AUTH` (the `gh` CLI token) lives
  in the user environment. No write tool is exposed.
- SonarQube Cloud analysis (D110, D111) runs as the Jenkins `SonarQube analysis` stage through
  the System-global Secret text credential `sonar-token`; locally `gradlew.bat sonar` reads
  `SONAR_TOKEN` from the environment. The `sonarqube` MCP server is OAuth-only and read-only.
  The quality gate is GREEN and enforced (`sonar.qualitygate.wait=true`); dependency locks and
  `app/gradle/verification-metadata.xml` are committed, and `sonar.scm.disabled=true` avoids a
  flaky local JGit blame failure.

## Non-negotiable product rules

- **India only:** `en-IN`, INR with Indian digit grouping, +91 phone input.
- **No login gate** in this build; the app opens on the Tree.
- **Direction is exactly two values:** Expense and Non Expense. `Income` is a
  **category**, not a direction.
- **Refunds** contribute nothing to any total.
- **Palette:** canvas `#DBEAFE`, header gradient `#60A5FA → #3B82F6`, controls and the
  total ring `#1D4ED8`, selected rows `#3B82F6` (D100 supersedes D99's control green),
  Manrope font.
- **Account identity:** every bank/card row must resolve to
  `bank | SAVINGS or CREDIT_CARD | last4`. Unresolved rows **block** reconciliation.
  Cash and wallet rows are outside reconciliation entirely.
- **Statement completeness hard-blocks** the mismatch Excel: savings needs a valid
  running-balance chain, cards need every `date|time` line parsed.
- **Historic import** replaces the file range through the chosen month only; later
  months are untouched.
- **Bulk transactions** append; no month prompt or replacement. Warn and offer
  skip/add when rows already exist.
- Historic duplicate rows are intentional — do not dedupe (D52).
- Mismatch Excel: ten columns, `CATEGORY = Uncategorized`, probable matches included
  with a note, card payments and own-account transfers marked Non Expense.

## Release ritual

1. Bump `versionCode` (+1) and `versionName` in `app/app/build.gradle.kts`.
2. `docs/decisions.md`: add a decisions-table row
   (`| Dxx | question | decision | rationale |`) and a timeline row
   (`| YYYY-MM-DD | summary. |`). Update "Last updated".
3. `docs/progress.md`: update the **Current session** line and append
   `- **X.Y.Z:** … VersionCode is N.` to the Feature round list. Add a Known
   limitations row when the change has a caveat.
4. Run the build and tests above; fix until green.
5. Refresh `build-artifacts/expense-manager-debug.apk`.
6. Commit: `Release vX.Y.Z: <one-line summary>`. The release guard
   (`.opencode/plugins/release-guard.ts`) blocks this commit unless `versionName`
   matches the message and both docs files contain the new entries above.
7. **Push immediately:** `git push origin main`. Every release commit must be on
   `origin` — never left local.
8. Verify `git status -sb` shows `## main...origin/main` with no divergence.
9. Run `.\tools\release.ps1` from the project root: builds and signs the R8 release APK
   (signing from git-ignored `app/key.properties`), verifies the signature with
   `apksigner`, runs `maestro/smoke.yaml` against the release build, copies the APK,
   `mapping.txt`, `release.json` and smoke evidence to `build-artifacts/releases/vX.Y.Z/`,
   refreshes `build-artifacts/expense-manager-release.apk`, and creates and pushes the
   annotated tag `expense-manager-vX.Y.Z` (D125). One-time key setup is in
   `docs/release.md`; never commit or print signing material.

When the Lead Agent executes steps 6-9 on the Human Tech Lead's behalf, it does so only
after a Tester PASS and explicit Human Tech Lead approval for each action (D132).

## Code conventions

- Compose + Material 3; use tokens from `ui/theme`; no hard-coded colours or sizes.
- Keep parsing/matching logic pure and in `data/` so it stays unit-testable; UI state
  lives in ViewModels or composable state.
- Persistence is kotlinx.serialization JSON. No Room/SQLite in this build.
- Excel is written by `data/export/XlsxWriter.kt` (no POI); PDFs are read with
  PdfBox-Android.
- Match existing naming and style. Add or update unit tests for any parsing, matching,
  account or date rule you touch.

## Traps

- Do **not** apply the `kotlin-android` plugin; AGP 9 has built-in Kotlin support.
- Do **not** change a statement parser without a real sample PDF: savings must keep a
  valid balance chain, cards must parse every transaction line.
- Do **not** add deduplication to the historic importer, and do **not** add a month
  prompt to Bulk transactions.
- Do **not** let cash or wallet rows into reconciliation.
- Timestamps always include the year.
- A missing `last4` cannot be derived from an SMS; it must come from the bank.

## Git

- Remote: `origin` → `https://github.com/rajpachori/Agentic-Enterprise-EM` (private umbrella repo).
  Branch: `main`. The project is the `OpenCode/Expense Manager/` folder inside it.
- `gh` CLI is installed and authenticated (keyring), so pushes work without prompts.
- `git push --force` is blocked by policy in `opencode.jsonc` — never force-push.
  `git reset --hard` and `git clean` require explicit approval.

## OpenCode tooling

| Path | Purpose |
| --- | --- |
| `opencode.jsonc` | Watcher ignores for build/APK artefacts, signing-material denies, git-safety rules, `experimental.todo` |
| `.opencode/plugins/release-guard.ts` | Blocks a `Release vX.Y.Z` commit that skips the ritual |
| `.opencode/commands/state.md` | `/state` — version, last commit, remote sync, dirty files |
| `.opencode/commands/verify.md` | `/verify` — tests, ktlint, lint and debug build, report only |
| `.opencode/commands/dashboard.md` | `/dashboard` — regenerate the pipeline dashboard and open it (D103) |
| `tools/dashboard.ps1` | Generates `build-artifacts/dashboard.html` from the reports, git and Jira |
| `.opencode/commands/apk.md` | `/apk` — rebuild and refresh the sideload copy |
| `tools/release.ps1` | Step 7 local release: signed R8 APK, signature verify, smoke flow, history, tag (D125) |
| `docs/release.md` | One-time signing setup and release outputs |
| `.opencode/commands/ticket.md` | `/ticket <KEY>` — ingest a Jira issue into the PRD |
| `.opencode/skills/` | `release`, `statement-profile`, `sms-fixture`, `reconcile-debug`, `jira-requirements` |

Signing material (`*.jks`, `*.keystore`, `key.properties`) is denied to both `read`
and `edit`, matching the `.gitignore` rule that it never enters the repo.

## Jira

Requirements can arrive from Jira Cloud through the official Atlassian MCP server
(`mcp.atlassian.com/v2/mcp`, OAuth, configured in `opencode.jsonc`). Sign in once with
`/mcps`; tools appear as `tools.atlassian.*` in Code Mode.

- `/ticket <KEY>` pulls an issue into `docs/requirements.md` and records the key in
  `docs/jira-map.md`. The skill behind it is `jira-requirements`.
- **`docs/decisions.md` outranks Jira.** A ticket that contradicts a `Dxx` row stops
  the ingest and needs a decision — never let an issue silently reverse a decision.
- Reading, commenting and creating approved Epics/Stories through the Product Owner
  agent (when the Lead requests it, D130) are allowed. Transitioning, closing or editing
  a Jira issue needs explicit Human Tech Lead instruction, and deleting one is blocked
  by policy.
- Never invent issue content when the server is not signed in.

**Container model (D74):** one space per **team**, not per product — `LAB`
("AI-Lab Team"). The product is the label `expense-manager`; features are Epics with
stories underneath; the product board is `project = LAB AND labels = expense-manager`.
Issue numbers therefore stay continuous across products. Space LAB has work types
Epic, Story, Bug, Task, Subtask — there is no `Feature` type.

`docs/jira-backlog.md` holds the local-ID (`F07-S03`) to `LAB-nn` crosswalk and is the
place to record new backlog items before they are created in Jira.
