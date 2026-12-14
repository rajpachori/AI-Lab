---
description: Run the unit tests, lint gate and debug build, then report pass/fail
---

Run the project verification build exactly as documented in `AGENTS.md`:

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

Then report:

- test count and failures from the test report
- lint verdict — `Lint found no new issues` (plus how many the baseline filtered) or the
  first new error with its file, line and issue id
- whether `assembleDebug` succeeded
- the first real compile, test or lint error if anything failed

Useful paths after a run (the build directory is redirected out of the repo):

- lint HTML: `%LOCALAPPDATA%\Temp\opencode\em-build\app\reports\lint-results-debug.html`
- lint text: `%LOCALAPPDATA%\Temp\opencode\em-build\app\intermediates\lint_intermediate_text_report\debug\lintReportDebug\lint-results-debug.txt`
- tests: `%LOCALAPPDATA%\Temp\opencode\em-build\app\reports\tests\testDebugUnitTest\index.html`

The lint gate blocks errors only. Whatever is already listed in
`app/app/lint-baseline.xml` is frozen debt and does not fail a run; a *new* finding does.
To accept a deliberate new warning into the baseline, run
`.\gradlew.bat :app:updateLintBaseline` and review the diff before committing it.

Set `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` first if Gradle
cannot find a JDK. Do not fix anything unless I ask — this command only reports.
