# Engineering pipeline

The tool integration plan, adopted one step at a time. Each step is a working change to
this repo before the next one starts, and every step ends with the documented build
green (460 unit tests, `lintDebug` clean, APK refreshed).

Goal is **learning the tooling**, not fixing a product gap — the app is local-only and
ships as a sideloaded APK, so most of this is infrastructure practice. The step that
closes a real gap is the local signed release (Step ⑦; there was no signing configuration
before D125), alongside the accuracy gates below. There is no hosted CD pipeline or
distribution because the app is not published publicly or through a store (D11, D125).

## Status

| # | Step | State | Notes |
| --- | --- | --- | --- |
| ① | JIRA - work intake & status (MCP) | **done (D73, D74, D75)** | Space `LAB`, product label `expense-manager`, Epics → Stories/Bugs; `/ticket` ingests into the PRD; dashboard card is live with `JIRA_*` credentials, otherwise the dated snapshot |
| ② | Architecture & design | **done** | `docs/architecture.md` (v1 as built, D115), `docs/architecture-target.md` (deferred S11/S12), `docs/requirements.md`, `docs/api-contract.md` and the decision log (D01–D117); UI/UX tokens and palette in `ui/theme` |
| ③ | Git/GitHub (MCP) | **read-only done (D109)** | GitHub remote MCP server, 22 read tools; release-guard blind-spot experiment not run |
| ④ | Local build, lint & test harness | **done (D101, D102)** | `lintDebug` + baseline + ktlint in `/verify` |
| ⑤ | CI - pipeline & quality gate (MCP) | **done (D110, D111, D127)** | Jenkins runs the four gates plus SonarQube Cloud analysis; gate GREEN (0 violations, 461 tests, 42.4% coverage); LAB-118 fixed the 12 findings; Actions workflow removed (D127) after the account billing lock |
| ⑥ | CI - automated UI & device testing (MCP) | **done (D118, D119, D120, D121, D123)** | Maestro CLI 2.14.0; `tools/run-maestro.ps1`; Jenkins build #18 green with 4/4 flows; merged JUnit, per-flow JUnit and debug bundles archived and linked from the dashboard |
| ⑦ | Release - signed local APK | **done (D125)** | `tools/release.ps1`: signed R8 release APK, `apksigner` verify, Maestro smoke flow, `build-artifacts/releases/vX.Y.Z/`, tag `expense-manager-vX.Y.Z`; local only, no distribution |

Numbering changed at D113 (2026-12-15): Jira intake (①) and architecture/design (②) were added
in front, so the old ①–⑤ are now ③–⑦. The D112 CI grouping is unchanged; D104 and D105 remain
the decisions behind the CI carriers.

## ① JIRA - work intake & status (MCP)

**Done (D73, D74, D75).** Jira Cloud is the source of work; the PRD is the source of
requirements. The official Atlassian MCP server (`mcp.atlassian.com/v2/mcp`, OAuth) is
registered in `opencode.jsonc`; sign in with `/mcps` and the tools appear as
`tools.atlassian.*`.

- **Container model (D74):** one space per team, not per product. Space `LAB`
  ("AI-Lab Team"); the product is the label `expense-manager`; features are Epics with
  Stories/Bugs underneath. There is no `Feature` work type.
- **Intake:** `/ticket <KEY>` pulls the issue into `docs/requirements.md` and records the key
  in `docs/jira-map.md`; `docs/jira-backlog.md` holds the local-ID (`F07-S03`) to `LAB-nn`
  crosswalk. Releases are labels `vX.X.X` (D75).
- **Governance rule:** `docs/decisions.md` outranks Jira. A ticket that contradicts a `Dxx`
  row stops the ingest and needs a decision - never a silent code change.
- **Permissions:** reading and commenting are allowed; transitioning, closing or editing
  needs an explicit instruction.
- **Dashboard card:** live when `JIRA_SITE`, `JIRA_EMAIL` and `JIRA_API_TOKEN` are set;
  otherwise `docs/jira-snapshot.json` is shown with its age.
- **Design tracking:** UI/UX design rides under the feature Epic as Stories/Tasks, not as one
  Epic per screen; a single cross-cutting design-system Epic is used only when a change spans
  releases.

## ② Architecture & design

**Done.** `docs/architecture.md` records the as-built v1 shape - one device-only Kotlin
app with no backend, no login and no Room (D10, D34), its layers, persistence and flows.
`docs/architecture-target.md` preserves the deferred target - one Android app + one ASP.NET
Core backend + one relational database, with service-based modules in a single deployment.
`docs/requirements.md` holds the screen-by-screen behaviour and `docs/api-contract.md` fixes
the backend seam. The target backend is deferred to S11/S12 by decision, not missing.

- **Design gate:** if a question is not answered in `docs/decisions.md`, it is not invented in
  code - it is added to *Open questions* and asked. 117 decisions (D01–D117) are the answer
  sheet.
- **UI/UX design:** tokens in `ui/theme` (`Color.kt`, `Type.kt`, `Dimens.kt`), Manrope, fixed
  palette (D12, D100), Indian digit grouping through `formatInr`. No hard-coded colours or
  sizes; states such as the selected-row colour are decisions, not styling accidents.
- **Automation:** only `.opencode/plugins/release-guard.ts` checks documents (a
  `Release vX.X.X` commit needs the decision-log and progress entries). Everything else in
  this step is manual review, which is why it is a *stage*, not a tool.

## ③ Git/GitHub (MCP)

**Read-only (D109).** The official GitHub remote MCP server is registered in
`opencode.jsonc` as `mcp.servers.github`: `https://api.githubcopilot.com/mcp/`,
`oauth: false`, `protocol: legacy` (the server speaks MCP 2025-06-18), with headers:

```jsonc
"headers": {
  "Authorization": "Bearer {env:GITHUB_MCP_AUTH}",
  "X-MCP-Readonly": "true",
  "X-MCP-Toolsets": "repos,issues,pull_requests",
}
```

`GITHUB_MCP_AUTH` holds the existing `gh` CLI OAuth token at user scope - the value is
never printed or committed. Read-only is enforced **server-side** by `X-MCP-Readonly`, so
the catalog is 22 read tools and contains no create/update/delete/push/merge tool. Verified
through OpenCode: `list_branches` returned `main`, `get_file_contents` read `AGENTS.md`,
and `list_commits` returned the latest commits on `main`. A dedicated fine-grained
read-only PAT would narrow the token itself and is only an env swap.

**Release-guard blind spot (not probed).** `.opencode/plugins/release-guard.ts` hooks only
the local `shell` tool (`permission.hook("evaluate")` plus `tool.execute.before`). A
commit created through a GitHub MCP write tool would run server-side and never pass that
hook. That is a code-inspection finding; the scratch-branch experiment with a temporary
write credential was not run. The real control for that is branch protection or a
ruleset on `main`, not a client-side plugin.

## ④ Local harness

**Done (D101, D102).**

- `:app:lintDebug` is part of `/verify` and of the `AGENTS.md` build command.
- Errors fail the build; warnings are reported and never block.
- `app/app/lint-baseline.xml` freezes the 22 findings the project already had, so the
  gate is adoptable: 19 `UseKtx` style suggestions and 3 `TrustAllX509TrustManager`
  warnings inside PdfBox's bundled BouncyCastle jars.
- Four findings were fixed instead of frozen: the `READ_SMS` telephony error, the
  `<monochrome>` icon layer that v0.17.15 shipped but never referenced, the redundant
  `mipmap-anydpi-v26` folder, and PdfBox's inline coordinate.
- Dependency-update checks are disabled — a bot owns that job (step ⑤).
- `:app:ktlintCheck` is the formatting gate: ktlint 1.8.0, `android_studio` style,
  `max_line_length` off, composables exempt from the lowercase rule. Fix with
  `:app:ktlintFormat`; the settings live in `app/.editorconfig`.

**What a formatting pass teaches.** ktlint auto-fixes layout but *cannot* fix names, so
the first run left 106 main-source violations that had to be edited by hand: 82 were
composables falsely flagged (fixed by config, not code), 16 `const val` properties
became `SCREAMING_SNAKE_CASE`, four files were renamed after their single class, and one
dangling KDoc became a line comment. The 460 tests caught the only real breakage — a
case-insensitive `-replace` used for the constant rename also rewrote the call sites of a
lowercase route *builder*, which the compiler rejected.

**One trade-off recorded.** The style is `android_studio` and line length is off, so the
gate enforces layout but not width. Raising `max_line_length` later is a deliberate
commit, not an accident of adopting the tool.

## ⑤ CI - pipeline & quality gate (MCP)

The CI umbrella: the gates and the carriers that run them. Step ④ is the same commands executed
locally, and step ⑥ joins this group as its own row once built so its state stays visible.

### SonarQube Cloud (D110, D111)

**Done.** Static analysis runs on SonarQube Cloud, project key `rajpachori_AI-Lab`,
organization `rajpachori` (Free plan, public repository). The MCP server is the official
**hosted** one at `https://api.sonarcloud.io/mcp`, registered in `opencode.jsonc` under
`mcp.servers.sonarqube` with OAuth only (OpenCode is an approved CIMD client) and
`SONARQUBE_READ_ONLY: true`. No token or org header goes into the config; the organization
key is passed on each tool call (`list_organizations` -> `rajpachori`). Sign-in is via
`/mcps`.

**Analysis.** Automatic analysis cannot be used: it does not support a Gradle build in a
subdirectory (`OpenCode/Expense Manager/app`) and does not import coverage. Instead
SonarScanner for Gradle **7.6.0.18749** (first line supporting AGP 9 and Gradle 9) is
applied to the Gradle root. The debug build type enables `enableUnitTestCoverage = true`
(AGP's built-in JaCoCo); `sonar` depends on `:app:createDebugUnitTestCoverageReport`, and
the JUnit + JaCoCo XML report paths are configured on the **`:app` subproject**, not the
root - a root-level path found the report but matched none of the 120 files. `SONAR_TOKEN`
is read from the environment, never from the repository.

```powershell
cd "OpenCode\Expense Manager\app"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:SONAR_TOKEN = [Environment]::GetEnvironmentVariable('SONAR_TOKEN','User')
.\gradlew.bat sonar --console=plain
```

**Jenkins.** The `SonarQube analysis` stage runs after `Debug APK`:
`withCredentials([string(credentialsId: 'sonar-token', variable: 'SONAR_TOKEN')])` then
`gradlew.bat sonar`. The credential is a System-global **Secret text** entry with ID
`sonar-token`, created as `admin` because the restricted `jenkinsadmin` user cannot manage
credentials (403). Build **#12** (commit `7a06f69`, 298 s) is green and its analysis landed
on the same revision. `sonar.qualitygate.wait=true` makes a red gate fail the stage.

**Result and gate.** 16,248 ncloc, **coverage 42.4%**, 0 code smells, **461 tests** at 100%
success, **0 open issues** (0 bugs, 0 vulnerabilities, 0 code smells). The Sonar way quality
gate is **GREEN** and the Jenkins stage enforces it. The 12 findings from build #10 were
resolved under **LAB-118 (D111)**:

- 6 regex-precedence bugs (`kotlin:S5850`): the end-of-string alternatives in the six
  `SmsParser` patterns are wrapped as `(?:\s*$)`, with a trailing-merchant test covering all
  six.
- `xml:S5332`: `android:usesCleartextTraffic="false"` on `<application>`.
- `kotlin:S7204`: release builds use `isMinifyEnabled = true` and `isShrinkResources = true`;
  `proguard-rules.pro` adds `-dontwarn com.gemalto.jp2.JP2Decoder` for pdfbox-android's
  optional JP2 decoder.
- `text:S8569` + `kotlin:S6474`: Gradle dependency locking (`app/app/gradle.lockfile`,
  `settings-gradle.lockfile`) and SHA-256 `app/gradle/verification-metadata.xml` committed.
- `kotlin:S5332`: the two SAX feature URIs in `TableReader.kt` are parser identifiers, not
  network endpoints; marked `// NOSONAR` with that rationale.

**Release evidence is per commit (D114).** The CI card shows the build revision and flags it
when it differs from `HEAD`; `docs/ci-snapshot.json` records `lastBuild.revision`. A version
name is not an identifier because documentation-only commits keep the same `versionName`.
Per-release history is deferred.

**Traps.**
- The scanner warns `No input file found for ...\lint-baseline.xml` because the Android Lint
  report only holds the `LintBaseline` hint on the baseline file; harmless.
- `Architecture analysis of kotlin did not run: no UDG was found` is an advanced Kotlin
  analysis feature not required for this gate.
- Local scans intermittently failed in JGit SCM blame (`MissingObjectException`);
  `sonar.scm.disabled=true` skips SCM blame (optional metadata) and keeps the analysis
  deterministic.
- OAuth requests reject the `SONARQUBE_ORG` header; pass `organization: "rajpachori"` on
  each tool call (omitting it fails with `Organization is required`).
- To refresh dependency verification after an upgrade, rerun
  `.\gradlew.bat --write-verification-metadata sha256 <tasks>`; after a deliberate dependency
  change, rerun `.\gradlew.bat :app:dependencies --write-locks`.

### Carriers

Jenkins on this machine is the live carrier for the four gates (D105). The GitHub Actions
workflow `verify.yml` was removed from the repository (D127): the account remained
billing-locked, so every push touching `OpenCode/Expense Manager/**` produced a red X on
the commit instead of a build. The history below is kept for reference only.

| Carrier | State | Notes |
| --- | --- | --- |
| **Jenkins** | **done, green (D105)** | Job `expense-manager-verify`, builds in ~7m 43s cold |
| **GitHub Actions** | removed (D104, D127) | The *account* is billing-locked, not the repository |

#### GitHub Actions (D104, removed by D127)

The former `.github/workflows/verify.yml` ran the same four tasks as `/verify` on
`ubuntu-latest`: push and pull request (filtered to `OpenCode/Expense Manager/**`), plus
`workflow_dispatch`. `permissions: contents: read`, one superseded run cancelled per ref,
`gradle/actions` caching (read-only on PRs), reports and APK uploaded even on failure, and
`tools/verify-summary.py` writing the local dashboard's table into the job summary.

Status of the first attempts before removal:

| Attempt | Outcome | Lesson |
| --- | --- | --- |
| `gh run watch` | `The job was not started because your account is locked due to a billing issue.` | Actions is gated on the *account*, not the repo; public repos are unmetered but not exempt. Resolve at `github.com/settings/billing`, then `gh workflow run Verify`. |
| `actionlint 1.7.12` | 0 findings | YAML, expression contexts and step inputs are valid. |
| `act` run 1 | `./gradlew: Permission denied` (exit 126) | The repo tracked `gradlew` as mode 100644. Fixed in the index; the workflow also `chmod +x` because `act` copies a Windows tree where no POSIX bit exists. |
| `act` run 2 | **build green**: 460 tests, 0 violations, lint clean, APK 22.7 MB. Failed only at `upload-artifact` | `actions/upload-artifact` needs `ACTIONS_RUNTIME_TOKEN`, which `act` cannot provide. Expected, and not a workflow defect. |

`platforms;android-37.2` and `build-tools;36.0.0` were confirmed published in Google's SDK
repository before the run, so the pinned `sdkmanager` packages are valid names.

Running it locally (needs Docker Desktop, `winget install nektos.act`):

```powershell
act workflow_dispatch -j verify -P ubuntu-latest=catthehacker/ubuntu:act-latest
```

`workflow_dispatch` is used rather than `push` so the `paths` filter does not skip the job.
Expect a large container (the SDK is downloaded inside it, and is lost between runs unless
`--reuse` keeps the container), and expect the artifact upload step to fail; everything
before it is the signal.

#### Jenkins (D105, D106)

The controller was already installed on this machine (then 2.452.2, now **LTS 2.580.3** -
see "Upgrade and MCP" below), `JENKINS_HOME` at `C:\ProgramData\Jenkins\.jenkins`, Windows
service running as `LocalSystem`. It only needed a job, so this is the cheapest carrier
available: no account, no container, no quota.

`OpenCode/Expense Manager/Jenkinsfile` is the source of truth. The job is
`expense-manager-verify` - Pipeline from SCM, `https://github.com/rajpachori/Agentic-Enterprise-EM.git`,
branch `*/main`, script path `OpenCode/Expense Manager/Jenkinsfile`, **`lightweight=true`**.

Stages: `Checkout`, `Preconditions`, `Unit tests`, `Formatting (ktlint)`, `Android Lint`,
`Debug APK`. `post { always { ... } }` publishes the JUnit XML and archives the APK, the
lint HTML and the three ktlint reports - the same artefacts the dashboard reads, and present
even when a gate fails.

Three values are set in the pipeline rather than inherited, because the service is
`LocalSystem` and its profile is `C:\Windows\system32\config\systemprofile`:

| Variable | Value | Why |
| --- | --- | --- |
| `JAVA_HOME` | `C:/Program Files/Android/Android Studio/jbr` | The build wants JDK 25, the JBR that Studio ships. The controller itself runs on JDK 21. |
| `ANDROID_HOME` | `C:/Users/rajpa/AppData/Local/Android/Sdk` | `local.properties` is gitignored, so a fresh checkout has no `sdk.dir`. |
| `GRADLE_USER_HOME` | `C:/ProgramData/Jenkins/gradle-home` | Keeps the cache and the wrapper distribution out of the SYSTEM profile, where nobody can seed or inspect it. Seeded once from `~/.gradle` (`wrapper/dists`, `caches/modules-2`), so the Gradle distribution is reused instead of re-downloaded. |

`Preconditions` asserts all of the above exists and fails fast with a readable message; it is
what turns a silent 8-minute Gradle failure into a five-second one.

**The Windows trap worth remembering.** The first build died at checkout with
`Filename too long`. Jenkins reads the Jenkinsfile from a hidden
`…\expense-manager-verify@script\<64-char-commit-hash>\` directory; the longest test path is
127 characters, and that prefix pushed it to **264** - four over `MAX_PATH`. The OS has
`LongPathsEnabled = 1` but git's `core.longpaths` is unset, so git honours the old limit
anyway. `lightweight=true` plus an explicit `checkout scm` moves the tree to the 192-character
workspace path. That leaves about 68 characters of headroom: if a path gets deeper, set
`git config --system core.longpaths true` rather than renaming the test.

Running it, from the UI or from a shell:

```powershell
$env:JENKINS_URL = 'http://127.0.0.1:8080'
$env:JENKINS_USER = 'admin'
$env:JENKINS_API_TOKEN = '<user config -> API Token>'
curl.exe -u "$($env:JENKINS_USER):$($env:JENKINS_API_TOKEN)" `
  -X POST "$env:JENKINS_URL/job/expense-manager-verify/build"
```

`curl` needs `-g` when a URL contains `[`, which Jenkins API `tree=` queries do.

The same three variables switch the dashboard's CI card from the snapshot to a live query:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "tools\dashboard.ps1" -Open
```

Without them the card falls back to `docs/ci-snapshot.json`, so the page renders with Jenkins
switched off. The token is never written to the repository.

**Bound to loopback.** The service definition is `C:\Program Files\Jenkins\jenkins.xml`; the
build added `--httpListenAddress=127.0.0.1` to its `<arguments>`. The pre-change copy is
`jenkins.xml.bak-20261214-201427` next to it - remove the argument and restart the service to
go back. Before the change Jenkins was reachable from the LAN on `:::8080` while running an
unpatched LTS with `FullControlOnceLoggedIn` authorization.

**Changelog: fixed by the upgrade.** Builds used to log `Unable to retrieve changeset` because
`git 2.55` removed `git whatchanged` while plugin 5.2.2 still called it. Git plugin 5.11.1 no
longer does, so build #6 and later carry a real changeset. Builds #1-#5 predate the fix.

## Upgrade and MCP

**The jump.** 2.452.2 to LTS 2.580.3, by replacing `C:\Program Files\Jenkins\Jenkins.war` -
deliberately **not** with the MSI installer, which can rewrite `jenkins.xml` and silently drop
the loopback bind. The war was verified against `get.jenkins.io/war-stable/2.580.3/jenkins.war.sha256`
before it was copied. Java 21.0.3 already met the 2.555.1+ requirement (21 or 25), so the JDK
did not change. The same edit raised `-Xmx256m` to `-Xmx1g`, which 97 plugins and an MCP server
want. All 97 plugins stayed active across the jump.

**Plugins.** The remaining 47 outstanding updates then went in as one batch - the CLI takes
several sources at once - followed by a single `safe-restart`. The controller now reports
**99 plugins, 0 inactive, 0 updates outstanding**, and build #7 is green on the refreshed
`workflow-cps`, `pipeline-model-definition` and `junit`. Because plugin payloads are static
while the controller is idle, `C:\ProgramData\Jenkins\pre-plugins-update-20261214-212730`
(2045 files, 412 MB) is a usable rollback for this step without stopping the service.

**Rollback.** `C:\ProgramData\Jenkins\.jenkins.bak-20261214-211019` - 5711 files, 581.6 MB,
taken with the service stopped, plus `Jenkins.war.2.452.2` and `jenkins.xml.before-upgrade`
next to the install. 2.452.2 is also re-downloadable from `get.jenkins.io`, so the old core
never depends on that copy.

**MCP.** The official `mcp-server` plugin (0.239) turns the controller into an MCP server.
It needs core >= 2.541.3, which is what finally forced the upgrade, and it pulls `git` 5.11.1,
`jackson3-api` and `commons-lang3-api` 3.21.0. Endpoint: `http://localhost:8080/mcp-server/mcp`
(Streamable HTTP; `/sse` and `/mcp-server/stateless` also exist). Auth is HTTP Basic with a
Jenkins API token, so **the agent can do whatever that user can** - which is why it runs as
the restricted `jenkinsadmin` user (D108, below) rather than `admin`. Only loopback can reach
it, which is part of why the bind matters.

It is registered in `opencode.jsonc` under `mcp.servers.jenkins`:

```jsonc
"jenkins": {
  "type": "remote",
  "url": "http://localhost:8080/mcp-server/mcp",
  "oauth": false,
  "protocol": "legacy",
  "headers": { "Authorization": "Basic {env:JENKINS_MCP_AUTH}" },
}
```

`oauth: false` because the server takes a header credential, and `protocol: legacy` because the
plugin speaks MCP 2025-06-18 rather than 2026-07-28. The credential is the base64 of
`user:api-token`, held in the user environment so it never enters this repository:

```powershell
setx JENKINS_MCP_AUTH ([Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes('jenkinsadmin:<api-token>')))
```

**Least privilege (D108).** The controller started on `FullControlOnceLoggedInAuthorizationStrategy`
- every logged-in user had full control - so a second account alone would have been another
admin. It was switched to `GlobalMatrixAuthorizationStrategy` (matrix-auth 3.3): `admin` and
`rajpachori` keep all 52 permissions; `jenkinsadmin` has exactly `hudson.model.Hudson.Read`,
`hudson.model.Item.Read` and `hudson.model.Item.Build`. That is enough for the dashboard card
and the MCP read tools plus `triggerBuild`; `pluginManager`, the script console and `/manage`
return 403, and anonymous still gets 403. The pre-switch `config.xml` copy is
`%TEMP%\jenkins-upgrade\config.before-jenkinsadmin.xml`. The `admin` token stays available for
administrative work from the UI; the agent uses the `jenkinsadmin` token (`mcp-agent`), which
is also what `JENKINS_USER` / `JENKINS_API_TOKEN` / `JENKINS_MCP_AUTH` carry.

**Account lifecycle trap.** Deleting `jenkinsadmin` in the UI does not lose the grants - the
matrix stores permissions by username, so recreating an account with the same name inherits
the same three permissions - but it does invalidate its API tokens, `mcp-agent` included.
The agent then gets 401 (the namespace may drop from the OpenCode catalog) and the dashboard
falls back to `docs/ci-snapshot.json`. The account is also token-only unless a password is
set: the creation script generated a random password and wrote only the token to
`%TEMP%\jenkins-upgrade\new-agent-cred.json`, never printing it. Recovery: signed in as
`admin` or `rajpachori`, open `http://localhost:8080/script` - the Jenkins **Script Console**,
not PowerShell; pasting Groovy into a terminal fails on `def` and `{}` - and run a Groovy
snippet that calls `realm.createAccount('jenkinsadmin', pw)` and
`generateNewToken('mcp-agent')`, writing the plain value to that temp JSON instead of
printing it. Then `setx JENKINS_USER jenkinsadmin`, `setx JENKINS_API_TOKEN` and
`setx JENKINS_MCP_AUTH` (base64 of `jenkinsadmin:<token>`), delete the temp file, restart the
OpenCode background service from a fresh terminal, and verify `tools.jenkins.whoAmI` returns
`jenkinsadmin`. The UI password is set or reset separately as an admin at
`/manage/securityRealm/`; changing the password does not affect the token.

A running OpenCode picks the variables up only after the **background service** restarts, not
the window: a process cannot gain environment it was started without, and the desktop app is a
client of `opencode-cli.exe`. Restart it from a terminal opened *after* the `setx` calls, or
refresh that terminal's environment first - restarting from an old terminal hands the service
its stale environment. Verify with `tools.jenkins.whoAmI` in-session. Note the CLI origin check: `jenkins-cli.jar` against
`http://127.0.0.1:8080` fails with `Unexpected request origin` because the controller's own URL
is `http://localhost:8080` - use the same host the controller is configured with.

## ⑥ CI - automated UI & device testing (MCP)

**Done (D118, D119, D120, D121).** Maestro CLI 2.14.0 runs locally on the Android
emulator and in Jenkins. Four flows pass locally and in Jenkins build #18: `smoke.yaml`
(fresh install), `tree.yaml` (seeded totals and period rows), `add-cash-expense.yaml`
(manual Cash Expense through save to the December list) and `transaction-info.yaml` (open a
seeded row and return to the list). `tools/run-maestro.ps1` reads each flow's
fixture-scenario header, seeds it through the debug-only seam (`src/debug/FixtureActivity`,
scenarios `default` and `empty`), builds/installs the debug APK, and merges JUnit into
`build-artifacts/maestro-report.xml`.

The Jenkins `UI tests (Maestro)` stage runs after `SonarQube analysis` with
`-SkipBuild -Headless -Avd Medium_Phone_API_37.0`. Because the service is `LocalSystem`,
the stage sets `ANDROID_AVD_HOME` and `ANDROID_USER_HOME` to `C:/Users/rajpa/.android`; the
runner reuses an online emulator or boots a headless one, reinstalls cleanly when Jenkins'
debug keystore differs from a local install, and the post block publishes the merged JUnit
report alongside the unit tests. `src/debug` is excluded from Sonar analysis (D120). OpenCode
also connects to the local Maestro MCP server for interactive flow authoring (D122); Jenkins
still invokes the CLI through the runner. It belongs to the CI group at ⑤ but keeps its own
row because its state is independent of the Sonar gate.

**Artifacts and evidence (D123).** Every run leaves its evidence under `build-artifacts/` and
the Step 6 card on the dashboard links straight to it:

| Artifact | Local path | Jenkins | Contents |
| --- | --- | --- | --- |
| Merged JUnit | `build-artifacts/maestro-report.xml` | `testReport/` plus `artifact/OpenCode/Expense%20Manager/build-artifacts/maestro-report.xml` | one `testcase` per flow: check name, result, time |
| Per-flow JUnit | `build-artifacts/maestro/<flow>.xml` | archived under `artifact/.../build-artifacts/maestro/` | the same report for one flow |
| Debug bundle | `build-artifacts/maestro/<flow>-debug/<timestamp>/` | archived under `artifact/.../build-artifacts/maestro/` | `commands.json`, `manifest.json`, `maestro.log`, `device-logcat.txt`, screenshots on failure |
| Flow definitions | `maestro/<flow>.yaml` | repository | steps and the `# Requires fixture scenario:` header |

The Jenkins post block publishes the merged report with the unit tests as JUnit (so the job
page keeps one trend: 461 unit tests plus 4 UI flows = 465 in build #18) and archives
`build-artifacts/maestro/**` so failure screenshots, command traces and logcat survive the
workspace wipe. The dashboard CI card splits the merged count (`461 unit tests ·
4 UI flows`); live mode classifies Maestro's `Test Suite` suite, while
`docs/ci-snapshot.json` carries explicit `tests.unit` and `tests.ui` values.

```powershell
.\tools\run-maestro.ps1
.\tools\run-maestro.ps1 -SkipBuild -SkipInstall
```

## ⑦ Release - signed local APK (D125)

**Done (D125), local only.** Step 7 is a slim local release step, not a hosted CD pipeline:
there is no distribution, no Jenkins release job, no GitHub Release and no Play upload. The
app is local-only and is not published publicly or through a store (D11), so full continuous
delivery has no consumer environment to deliver to. What the step does close is the signing
and R8 gap: `release` had minify/shrink enabled but had never been built or signed.

`tools/release.ps1` builds the final local APK for the current `versionName`:

- signing comes from git-ignored `app/key.properties` (or the `EM_RELEASE_*` environment
  variables), configured in `app/app/build.gradle.kts`; the one-time key setup is in
  `docs/release.md`;
- `:app:assembleRelease` runs with R8 minify and resource shrink enabled;
- `apksigner verify --print-certs` confirms the signature and records the signer
  certificate SHA-256;
- `maestro/smoke.yaml` runs against the signed release APK (the seeded flows need the
  debug-only fixture seam, which is absent from release builds, D118);
- the APK, `mapping.txt`, `release.json` and smoke evidence are copied to
  `build-artifacts/releases/vX.Y.Z/`, and `build-artifacts/expense-manager-release.apk` is
  refreshed as the latest sideload copy;
- the annotated tag `expense-manager-vX.Y.Z` is created and pushed `origin`.

The dashboard Step 7 card reads `build-artifacts/releases/v*/release.json` and links the
latest APK, mapping, smoke report, tag and release folder, plus recent release history. The
release is triggered by hand or by the `release` skill after `Release vX.Y.Z` is committed
and pushed. Rollback means shipping a new version; tags and artifact folders are immutable
history.

| Artifact | Local path | Contents |
| --- | --- | --- |
| Latest signed APK | `build-artifacts/expense-manager-release.apk` | final sideload copy |
| Versioned APK | `build-artifacts/releases/vX.Y.Z/expense-manager-vX.Y.Z.apk` | immutable copy for this version |
| R8 mapping | `build-artifacts/releases/vX.Y.Z/mapping.txt` | stack-trace deobfuscation, keep local |
| Release metadata | `build-artifacts/releases/vX.Y.Z/release.json` | versionCode, commit, tag, SHA-256, signer, smoke result |
| Release smoke | `build-artifacts/releases/vX.Y.Z/maestro-report.xml` and `maestro/smoke-debug/` | JUnit plus commands/logcat evidence |

```powershell
.\tools\release.ps1
```

**Not included:** publishing, distribution, Play Store, Jenkins release job, backend
deployment. Full CD stays deferred with F15 (Play Store readiness).

## How to read a failure

The quickest route to all of it at once is the dashboard (D103):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "tools\dashboard.ps1" -Open
```

It renders the four gates, the seven pipeline steps from the table above, the CI card, the Jira
board and the recent commits into `build-artifacts/dashboard.html`. It reads the reports below
rather than duplicating them, so it is only as fresh as the last build.

The gates and the CI card are **two different runs** and are labelled as such: the gates come
from your local build in `em-build`, the CI card from Jenkins' clean checkout of `origin/main`.
They usually agree, and the page says which is which when they do not.

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:ktlintCheck :app:lintDebug :app:assembleDebug --console=plain
```

| Output | Where |
| --- | --- |
| ktlint | `%LOCALAPPDATA%\Temp\opencode\em-build\app\reports\ktlint\<task>\<task>.txt` |
| lint, browsable | `%LOCALAPPDATA%\Temp\opencode\em-build\app\reports\lint-results-debug.html` |
| lint, plain text | `%LOCALAPPDATA%\Temp\opencode\em-build\app\intermediates\lint_intermediate_text_report\debug\lintReportDebug\lint-results-debug.txt` |
| lint, for tools | `...\app\reports\lint-results-debug.sarif` |
| tests | `...\app\reports\tests\testDebugUnitTest\index.html` |
| latest signed release | `build-artifacts\expense-manager-release.apk` |
| release history | `build-artifacts\releases\vX.Y.Z\release.json`, APK, mapping and smoke evidence |
| governance dashboard | `build-artifacts\dashboard.html` (generated by `tools\dashboard.ps1`, git-ignored) |

`Lint found no new issues (and N warnings filtered by baseline)` is a pass. Any line
beginning with a file path and `Error:` is a failure; the issue id in square brackets is
what to search for.

## Adding a finding to the baseline

Only when the finding is deliberate or not this project's to fix:

```powershell
cd app
.\gradlew.bat :app:updateLintBaseline --console=plain
```

Then read `git diff app/app/lint-baseline.xml` before committing. The baseline is a debt
ledger, not a mute button — regenerating it to silence a real error defeats the gate.

## Gates that fit this product (not yet built)

Generic checks protect nothing in particular. These would:

- A statement profile cannot ship without a real sample PDF — turn the `AGENTS.md` rule
  into a test that each profile has a fixture.
- Mismatch Excel golden file: ten columns, `CATEGORY = Uncategorized`, refunds excluded —
  byte-compare it so a refactor cannot quietly change a column.
- Persistence round-trip per stored model, since kotlinx.serialization JSON is the only
  store and a dropped field loses user data.
- Dependabot monthly, so `targetSdk 37` stays inside Play's twelve-month window.
