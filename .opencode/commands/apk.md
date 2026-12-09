---
description: Rebuild the debug APK and refresh the sideload copy
---

Rebuild and refresh the sideload APK:

```powershell
cd app
.\gradlew.bat :app:assembleDebug --console=plain
Copy-Item "$env:LOCALAPPDATA\Temp\opencode\em-build\app\outputs\apk\debug\app-debug.apk" `
  "..\build-artifacts\expense-manager-debug.apk" -Force
```

Then report the APK path, its size in MB, and its last-write time, plus the
`versionName` it was built from.

Do not bump the version and do not commit — this only refreshes the installable
file. If the build fails, report the error and leave the old APK in place.
