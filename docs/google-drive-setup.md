# Google Drive backup setup

Expense Manager will store its automatic backup in the user’s **Drive app-data
folder** (`drive.appdata`). That folder is private to this app, invisible in the
Drive UI, survives uninstalling the app, and is restored after signing into the same
Google account on a new install.

This requires a Google Cloud project with an **Android OAuth client** that matches the
installed app’s package name and signing certificate. The app does not embed a client
secret.

## Values for this debug build

| Field | Value |
|---|---|
| Package name | `com.rajpachori.expensemanager` |
| Debug SHA-1 | `42:6C:CE:3F:B1:C8:EF:B4:A9:FE:E9:AC:8F:1A:2A:8F:3B:83:36:F1` |
| Scope | `https://www.googleapis.com/auth/drive.appdata` |

The debug SHA-1 belongs to the Android debug keystore on the build machine. A release
build signed with another keystore needs its own OAuth client and SHA-1.

## One-time console setup

1. Open <https://console.cloud.google.com/> and create a project, e.g.
   **Expense Manager**.
2. **APIs & Services → Library** → enable **Google Drive API**.
3. **APIs & Services → OAuth consent screen**:
   - User type: **External**.
   - App name: **Expense Manager**; add your support and developer email.
   - Add the scope `.../auth/drive.appdata`.
   - While the app is in **Testing**, add the Google account on the phone under
     **Test users**. Testing-mode refresh tokens can expire after 7 days, so the
     account may be asked to reconnect periodically.
4. **APIs & Services → Credentials → Create credentials → OAuth client ID**:
   - Application type: **Android**.
   - Package name: `com.rajpachori.expensemanager`.
   - SHA-1: the fingerprint in the table above.
5. No client ID or secret needs to be pasted into this repository.

## How the app will use it

- The user signs in with Google once, separately from the mobile/OTP flow, and grants
  only `drive.appdata`.
- A single versioned JSON backup holds transactions, edits, tombstones for deletions
  and dedup keys. Tombstones are essential so a deleted transaction is not recreated
  by the next SMS import.
- The app uploads after imports, edits and deletes (debounced), and on backgrounding.
- On a fresh install, after OTP and Google sign-in, the app downloads the backup and
  restores it if the local database is empty. If both sides hold data, transactions
  are merged by id with the newer edit winning and deletions preserved.
- Signing out will clear the local database once a successful backup exists; signing
  back in restores it.

Until the OAuth client exists, the app can still use the local Room database and
session persistence; only the Drive step will be unavailable.
