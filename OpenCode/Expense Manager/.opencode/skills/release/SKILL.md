---
name: Release
description: Cut a new Expense Manager version end to end — version bump, decision log, progress notes, tests, APK refresh, commit and mandatory push to origin
---

# Release Expense Manager

Load this when the user asks for a release, says "build it", or a feature round is
complete. Follow the steps in order; do not skip the push.

## 0. Preconditions

- `git status --porcelain` shows only intended changes.
- The feature is implemented and covered by tests; if a rule is undocumented, add it
  to `docs/decisions.md` in this release.

## 1. Bump the version

Edit `app/app/build.gradle.kts`:

- `versionCode` = previous + 1
- `versionName` = next `X.Y.Z` (patch for fixes, minor for feature rounds)

## 2. Decision log

`docs/decisions.md`:

- Add a row in the decisions table, after the last `Dxx`:

  ```md
  | Dxx | <question in a few words> | <decision, including the rule and any caveat> | <why / request date> |
  ```

- Add a timeline row at the end of the timeline table:

  ```md
  | YYYY-MM-DD | Dxx: <one-line summary>. |
  ```

- Update `Last updated:` near the top.

## 3. Progress

`docs/progress.md`:

- Update the current-session line:
  `Current session: **post-S10.5 feature rounds — vX.Y.Z** (S11 backend remains deferred)`
- Append a bullet to the Feature round list (before `## Acceptance tests per session`):

  ```md
  - **X.Y.Z:** <user-visible change, one or two sentences>. VersionCode is N.
  ```

- If the change has a caveat, add a row to **Known gaps / debt**.

## 4. Build and test

```powershell
cd app
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Count results — failures must be zero:

```powershell
$dir = "$env:LOCALAPPDATA\Temp\opencode\em-build\app\test-results\testDebugUnitTest"
Get-ChildItem $dir -Filter *.xml | ForEach-Object {
  ([xml](Get-Content $_.FullName)).testsuite
} | Measure-Object tests, failures -Sum
```

## 5. Refresh the debug APK

```powershell
Copy-Item "$env:LOCALAPPDATA\Temp\opencode\em-build\app\outputs\apk\debug\app-debug.apk" `
  "build-artifacts\expense-manager-debug.apk" -Force
```

## 6. Commit, push, verify (mandatory)

When the Lead Agent performs this step, it requires a Tester PASS and explicit Human Tech
Lead approval for the commit, push, tag and release actions (D132). Stage only the
verified release files, never unrelated work or signing material.

```powershell
git add -A
git commit -m "Release vX.Y.Z: <one-line summary>"
git push origin main
```

Then verify:

```powershell
git status -sb            # ## main...origin/main, no divergence
git log --oneline -1
git ls-remote origin -h refs/heads/main   # must equal local HEAD
```

If the push fails, stop and report - do not leave a release commit only on this
machine.

## 7. Signed local release and tag

Run the slim local release step (D125) from the project root. The working tree must be
clean. It needs the one-time signing setup in `docs/release.md` (`app/key.properties` is
git-ignored and denied to tools); if the script says signing is not configured, stop and
ask the user to set up the key - never create, read or print signing material yourself.

```powershell
.\tools\release.ps1
```

It builds the signed R8 release APK, verifies the signature with `apksigner`, runs
`maestro/smoke.yaml` against the release APK, records the APK, `mapping.txt`,
`release.json` and smoke evidence under `build-artifacts/releases/vX.Y.Z/`, refreshes
`build-artifacts/expense-manager-release.apk`, and creates and pushes the annotated tag
`expense-manager-vX.Y.Z`. Do not skip the smoke run or tag unless the user explicitly
asks. Report the APK path, SHA-256, smoke result, tag and `release.json` path.

## Checklist

- [ ] `versionCode` +1, `versionName` bumped
- [ ] decisions row + timeline row + `Last updated`
- [ ] progress current-session line + release bullet
- [ ] tests: 0 failures
- [ ] debug APK copied to `build-artifacts/expense-manager-debug.apk`
- [ ] committed as `Release vX.Y.Z: …`
- [ ] pushed to `origin/main`, remote HEAD matches local HEAD
- [ ] `.\tools\release.ps1` built, signed and smoke-tested the release APK and refreshed
      `build-artifacts/releases/vX.Y.Z/` plus `build-artifacts/expense-manager-release.apk`
- [ ] annotated tag `expense-manager-vX.Y.Z` pushed to `origin`
