---
description: Run the unit tests and debug build, then report pass/fail
---

Run the project verification build exactly as documented in `AGENTS.md`:

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Then report:

- test count and failures from the test report
- whether `assembleDebug` succeeded
- the first real compile or test error if anything failed

Set `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` first if Gradle
cannot find a JDK. Do not fix anything unless I ask — this command only reports.
