---
description: Run the unit tests, format and lint gates, and debug build, then report pass/fail
---

Run the project verification build exactly as documented in `AGENTS.md`:

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:ktlintCheck :app:lintDebug :app:assembleDebug --console=plain
```

Then report:

- test count and failures from the test report
- ktlint verdict — clean, or the first file, line and rule id
- lint verdict — `Lint found no new issues` (plus how many the baseline filtered) or the
  first new error with its file, line and issue id
- whether `assembleDebug` succeeded
- the first real compile, test or lint error if anything failed

Useful paths after a run (the build directory is redirected out of the repo):

- ktlint text: `%LOCALAPPDATA%\Temp\opencode\em-build\app\reports\ktlint\<task>\<task>.txt`
- lint HTML: `%LOCALAPPDATA%\Temp\opencode\em-build\app\reports\lint-results-debug.html`
- lint text: `%LOCALAPPDATA%\Temp\opencode\em-build\app\intermediates\lint_intermediate_text_report\debug\lintReportDebug\lint-results-debug.txt`
- tests: `%LOCALAPPDATA%\Temp\opencode\em-build\app\reports\tests\testDebugUnitTest\index.html`

Both gates are blocking. To fix formatting, run `.\gradlew.bat :app:ktlintFormat` and review
the diff — do not hand-edit layout. For lint, fix the finding; only add it to
`app/app/lint-baseline.xml` (via `:app:updateLintBaseline`) when it is deliberate or belongs
to a dependency, and read that diff before committing.

Set `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` first if Gradle
cannot find a JDK. Do not fix anything unless I ask — this command only reports.
