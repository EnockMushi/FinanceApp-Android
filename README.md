# FinanceApp Android

A fully offline, native Android version of the FinanceApp web project. It mirrors
the earnings, expenses, budgets, recurring entries, debts, reports, categories and
currency settings in a single Kotlin + Jetpack Compose app.

**Built by Enock Mushi.**

- **No internet permission.** Nothing leaves the phone.
- **Local app lock.** A password protects this phone's data; it is stored only as a salted PBKDF2 hash.
- **Phone tools:** camera/gallery receipts and calendar reminders.
- **Min Android:** 8.0 (API 26) · target API 37.

## Install the APK

Download the latest signed APK from the GitHub Releases page:

```
https://github.com/EnockMushi/FinanceApp-Android/releases/latest
```

Or use the local build in this folder:

```
C:\wamp64\www\FinanceApp Android\FinanceApp-Android.apk
```

1. Copy `FinanceApp-Android.apk` to the phone (USB, Bluetooth, email to yourself,
   or any file transfer method).
2. On the phone, open the file from Files/Downloads.
3. If Android asks, allow **Install unknown apps** for the Files/Downloads app.
4. Tap **Install**, then open **FinanceApp**.

The release APK is signed with the local debug key so it can be sideloaded for
testing. It is not a Play Store build. To publish, create a real keystore and
replace `signingConfig` in `app/build.gradle.kts`.

## First run

- The database and default categories are created automatically.
- On first launch you create a **local account**: enter your name (optional) and a
  password of at least 4 characters. This is not a cloud account, and there is no
  server. The password is stored only as a salted PBKDF2-HMAC-SHA256 hash on the
  device, and is required every time the app starts or after a minute in the background.
- There is no password reset. Forgetting the password means reinstalling the app,
  which erases the local data — keep a JSON backup if that matters to you.
- Add a transaction with the **+** buttons on Home/Ledger.
- Set monthly limits under **Budgets**.
- Add loans under **More → Debts** and record repayments.
- Set up automatic entries under **More → Recurring**. Due entries post when the
  app opens, or immediately via **Post anything due now**.
- Configure currency, theme, privacy mode, savings goal and backups under
  **More → Settings**. Change the app password or lock the app immediately from
  the **App lock** section there.

## Security and privacy

- FinanceApp never requests the `INTERNET` permission, so it cannot send data anywhere.
- The local password is never stored in plain text. Only a random salt and a PBKDF2
  hash (150,000 iterations, SHA-256) are kept in the app's private DataStore.
- The app locks on cold start and after 60 seconds in the background. Use
  **Settings → App lock → Lock now** to lock it immediately.
- JSON backups are **not** encrypted. Store them somewhere you trust.

## Backups

**More → Settings → Backup** writes a JSON file through Android's document picker.
**Restore** reads it back. Receipt photos are not included in the JSON backup;
they stay in the app's private storage.

**Share ledger as CSV** exports the full transaction list to any app that accepts
a CSV file.

## Build from source

Requirements: JDK 17+, Android SDK with compileSdk 37.

```bat
cd "C:\wamp64\www\FinanceApp Android"
gradlew.bat assembleDebug
gradlew.bat assembleRelease
```

Outputs:

```
app\build\outputs\apk\debug\app-debug.apk
app\build\outputs\apk\release\app-release.apk
```

## Project layout

```
app/src/main/java/com/financeapp/android/
├── MainActivity.kt            entry activity
├── FinanceApp.kt              application container (repository + settings + auth)
├── data/                      models, SQLite, analytics, money, auth store
├── ui/
│   ├── RootScreen.kt          splash, app lock gate, bottom navigation, routing
│   ├── AuthScreen.kt          local account setup and unlock screens
│   ├── AppViewModel.kt        UI state and actions
│   ├── components/            shared Compose widgets and date picker
│   ├── screens/               dashboard, ledger, editor, budgets, reports,
│   │                          debts, categories, recurring, settings, more
│   └── theme/                 Material 3 light/dark color schemes
└── util/                      receipt, CSV and calendar helpers
```

## Notes and limitations

- Recurring entries are posted on app launch, not by a background service. This
  keeps the app completely offline and battery-friendly.
- Receipts are down-sampled for display; the original photo stays in app storage.
- Deleting a category is blocked while transactions or recurring entries use it.
- Release builds intentionally use the debug signing key for test sideloading.
