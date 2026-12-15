# Local signed release

Step 7 is a slim local release step, not a hosted CD pipeline. The app is not published
publicly or through a store (D11), so there is no distribution, no Jenkins release job and no
Play upload. The output is the final local APK: a signed, R8-minified build verified by
`apksigner` and smoke-tested by Maestro before it is recorded.

## One-time signing setup

Signing material never enters the repository. `app/key.properties` and `*.jks` are ignored by
the root `.gitignore` and denied to OpenCode's read/edit tools.

Generate a release keystore outside the repository (for example under
`%USERPROFILE%\.android\`), using the JBR's `keytool`:

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v `
  -keystore "$env:USERPROFILE\.android\expense-manager-release.jks" `
  -storetype PKCS12 -alias expense-manager -keyalg RSA -keysize 4096 -validity 10000
```

Create `OpenCode/Expense Manager/app/key.properties` next to the Gradle root:

```properties
storeFile=C:/Users/<you>/.android/expense-manager-release.jks
storePassword=<keystore password>
keyAlias=expense-manager
keyPassword=<key password>
```

Keep the keystore file and its passwords backed up offline. Every future release APK must be
signed with this key so it can install over the previous sideloaded build; losing the key
means users have to uninstall and reinstall. Never paste the passwords into chat or commit
them.

For a one-off run without `key.properties`, the Gradle script also accepts the same four
values in environment variables: `EM_RELEASE_STORE_FILE`, `EM_RELEASE_STORE_PASSWORD`,
`EM_RELEASE_KEY_ALIAS` and `EM_RELEASE_KEY_PASSWORD`.

## Running a release

Run after the `Release vX.Y.Z` commit (and its push to `origin/main`) so the tag points at
the release commit. The working tree must be clean.

```powershell
.\tools\release.ps1
```

The script:

1. reads `versionName` and `versionCode` from `app/app/build.gradle.kts`;
2. checks the signing key is configured, then runs `:app:assembleRelease`
   (R8 minify and resource shrink are active);
3. verifies the APK signature with `apksigner` and records the signer certificate SHA-256;
4. installs the release APK on the emulator and runs `maestro/smoke.yaml` against it
   (`-SkipSmoke` skips this; `-Serial` picks a device);
5. copies the APK, `mapping.txt` and `release.json` into
   `build-artifacts/releases/v<version>/`, and refreshes
   `build-artifacts/expense-manager-release.apk`;
6. creates and pushes the annotated tag `expense-manager-v<version>`
   (`-SkipTag` skips tag creation; `-SkipTagPush` keeps it local).

The release smoke flow is `smoke.yaml` only: the seeded flows need the debug-only fixture
seam (`src/debug`), which is absent from release builds by design (D118).

## Output and history

```text
build-artifacts/
  expense-manager-release.apk            latest signed release, ready to sideload
  expense-manager-debug.apk              development build (see install.md)
  dashboard.html                         generated governance dashboard, local only (D103, D126)
  releases/vX.Y.Z/
    expense-manager-vX.Y.Z.apk           immutable copy for this version
    mapping.txt                          R8 mapping for deobfuscating stack traces
    release.json                         versionCode, commit, tag, SHA-256, signer, smoke result
    maestro-report.xml                   release smoke JUnit
    maestro/smoke.xml
    maestro/smoke-debug/<timestamp>/     commands.json, maestro.log, logcat
```

The dashboard Step 7 card reads every `releases/v*/release.json` and links the APK, mapping,
smoke report and release folder. `release.json` is local (inside the git-ignored
`build-artifacts/`); the committed history remains the git tag and the decision/progress
records.

## Install the final APK

```powershell
adb install -r "C:\AI-Lab\OpenCode\Expense Manager\build-artifacts\expense-manager-release.apk"
```

If a debug-signed build is already installed, Android rejects the update with a signature
mismatch; uninstall the old package first (app data backed up by Auto Backup or the Drive /
manual backup export is restored on the next launch). Installing a later signed release over
an earlier one works in place.

## Not included

- No GitHub Releases, no Play Store upload, no Jenkins release job and no external testers.
- No backend/API deployment; S11 and S12 remain deferred.
- A full CD pipeline is out of scope for this local-only app until a distribution or Play
  Store path is approved (F15, D11, D125).
