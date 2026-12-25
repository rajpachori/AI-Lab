# Installing the v1 APK

The final local artifact is the signed release APK built by `tools/release.ps1` at
`build-artifacts/expense-manager-release.apk`; see `docs/release.md` for the one-time key
setup and the release outputs. This page covers the debug-signed development APK. This is
**not** a Play Store release; `READ_SMS` makes Play distribution a separate, policy-gated
track (D11).

## Artefact

`build-artifacts/expense-manager-debug.apk` (git-ignored; kept in the project
folder so it is easy to copy to a phone).

Rebuild it with:

```powershell
cd app
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
```

The APK lands in the redirected build directory; copy it to `build-artifacts/` to
refresh the copy kept in the project folder.

## Install over USB

1. On the phone, open **Settings → About phone** and tap **HyperOS version** seven
   times to enable Developer options.
2. **Settings → Additional settings → Developer options**: enable **USB debugging**
   and, if present, **Install via USB**. HyperOS may require a Xiaomi account and a
   SIM for that switch.
3. Connect USB, accept the debugging prompt, then:

```powershell
adb devices
adb install -r "C:\AI-Lab\OpenCode\Expense Manager\build-artifacts\expense-manager-debug.apk"
```

If `adb install` is blocked, copy the APK to the phone and open it from Files,
allowing **Install unknown apps** for that file manager.

## First run

1. Enter any valid Indian mobile number (10 digits, starting 6–9).
2. OTP is fixed to **123456** in this debug build.
3. The disclosure dialog appears immediately after login. Tap **Allow SMS access**,
   then **Allow** the system SMS permission.
4. Every supported bank/payment message dated 2024 or later is imported, replacing
   the seeded sample data on the first successful import.

## What to expect

- Only senders from the eight supported institutions are read: ICICI, HDFC, SBI,
  Axis, Kotak, Amazon Pay, PhonePe and Google Pay. Everything else is ignored.
- If SMS access is denied, the tree keeps the sample data and shows an **SMS access
  is off** banner with an **Enable** action.
- New messages are picked up whenever the tree screen resumes (launch, returning
  from another app or another screen); duplicates are ignored.
- Rows, edits, notes, categories, deletions and the signed-in session persist across
  app restarts.
- **Backups:** Android Auto Backup is enabled, so a reinstall on the same Google
  account may restore the data automatically.
- **Automatic Drive backup:** tree menu → **Google Drive backup** → **Create new Excel
  file**, then choose a Drive folder. Every import, edit and delete is written to that
  file about a second later. After an uninstall/reinstall, link an existing backup once:
  **Link an existing Excel file** checks the file read-only and, if it already has rows,
  offers **Restore existing backup (replace local)** (default), **Keep local and save to
  a new file** (the old file stays untouched), or **Overwrite existing file** only after
  a second confirmation. **Restore from existing Excel file** restores without writing
  local rows over the file before you choose.
- **Manual copy:** the same menu has **Export backup** / **Import backup** if you want
  a one-off file. Auto Backup is best-effort; the linked or exported file is
  deterministic.
