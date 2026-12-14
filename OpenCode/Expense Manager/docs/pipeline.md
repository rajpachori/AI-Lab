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
| ② | Local build, lint and test harness | **lint done; ktlint pending** | D101 |
| ③ | Static analysis / quality gate | not started | SonarQube Cloud + its MCP server (both free on a public repo) |
| ④ | CI/CD on GitHub Actions | not started | Verify workflow first; signing comes with F15 |
| ⑤ | Automated UI and device testing | not started | Maestro locally first; needs a debug fixture seam |

## ② Local harness

**Done (D101).**

- `:app:lintDebug` is part of `/verify` and of the `AGENTS.md` build command.
- Errors fail the build; warnings are reported and never block.
- `app/app/lint-baseline.xml` freezes the 22 findings the project already had, so the
  gate is adoptable: 19 `UseKtx` style suggestions and 3 `TrustAllX509TrustManager`
  warnings inside PdfBox's bundled BouncyCastle jars.
- Four findings were fixed instead of frozen: the `READ_SMS` telephony error, the
  `<monochrome>` icon layer that v0.17.15 shipped but never referenced, the redundant
  `mipmap-anydpi-v26` folder, and PdfBox's inline coordinate.
- Dependency-update checks are disabled — a bot owns that job (step ④).

**Pending: ktlint.** Deliberately its own session, because the first run is one
formatting commit touching most files. `max_line_length` off to begin with.

## How to read a failure

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

| Output | Where |
| --- | --- |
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
