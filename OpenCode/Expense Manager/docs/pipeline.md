# Engineering pipeline

The tool integration plan, adopted one step at a time. Each step is a working change to
this repo before the next one starts, and every step ends with the documented build
green (460 unit tests, `lintDebug` clean, APK refreshed).

Goal is **learning the tooling**, not fixing a product gap — the app is local-only and
ships as a sideloaded debug APK, so most of this is infrastructure practice. The two
steps that do unblock real work are the release pipeline (there is no signing
configuration at all yet) and the accuracy gates below.

## Status

| # | Step | State | Notes |
| --- | --- | --- | --- |
| ① | Git/GitHub MCP | not started | Read-only on a branch; then the release-guard blind-spot experiment |
| ② | Local build, lint and test harness | **done (D101, D102)** | `lintDebug` + baseline + ktlint in `/verify` |
| ③ | Static analysis / quality gate | not started | SonarQube Cloud + its MCP server (both free on a public repo) |
| ④ | CI/CD on GitHub Actions | **verify workflow written, first GitHub run blocked** | D104 - `act` validated it; account billing lock blocks the runner |
| ⑤ | Automated UI and device testing | not started | Maestro locally first; needs a debug fixture seam |

## ② Local harness

**Done (D101, D102).**

- `:app:lintDebug` is part of `/verify` and of the `AGENTS.md` build command.
- Errors fail the build; warnings are reported and never block.
- `app/app/lint-baseline.xml` freezes the 22 findings the project already had, so the
  gate is adoptable: 19 `UseKtx` style suggestions and 3 `TrustAllX509TrustManager`
  warnings inside PdfBox's bundled BouncyCastle jars.
- Four findings were fixed instead of frozen: the `READ_SMS` telephony error, the
  `<monochrome>` icon layer that v0.17.15 shipped but never referenced, the redundant
  `mipmap-anydpi-v26` folder, and PdfBox's inline coordinate.
- Dependency-update checks are disabled — a bot owns that job (step ④).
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

## ④ CI on GitHub Actions

**Workflow written and locally validated; the first real run is blocked on the account.**

`.github/workflows/verify.yml` runs the same four tasks as `/verify` on `ubuntu-latest`:
push and pull request (filtered to `OpenCode/Expense Manager/**`), plus `workflow_dispatch`.
`permissions: contents: read`, one superseded run cancelled per ref, `gradle/actions`
caching (read-only on PRs), reports and APK uploaded even on failure, and
`tools/verify-summary.py` writing the local dashboard's table into the job summary.

Status of the first attempts:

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

## How to read a failure

The quickest route to all of it at once is the dashboard (D103):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File "tools\dashboard.ps1" -Open
```

It renders the four gates, the five pipeline steps from the table above, the Jira board and
the recent commits into `build-artifacts/dashboard.html`. It reads the reports below rather
than duplicating them, so it is only as fresh as the last build.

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
