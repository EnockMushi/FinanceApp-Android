## FinanceApp Android 1.1.0

Security and signature update for the fully offline, native Android FinanceApp.

### What's new

- **Local account and app lock.** On first launch you create an account with a
  password of at least 4 characters. FinanceApp now asks for that password on every
  start, and automatically after 60 seconds in the background.
- **Secure password storage.** The password is never stored in plain text. Only a
  random salt and a PBKDF2-HMAC-SHA256 hash (150,000 iterations) are kept in the
  app's private DataStore. No server, no cloud account, no internet permission.
- **App lock controls.** Settings now has an **App lock** card with **Lock now** and
  **Change password** (the current password is required to set a new one).
- **Developer signature.** A signature-style **Enock Mushi** credit now appears on
  the splash screen, the More tab and Settings, plus the new account screens.

### Good to know

- There is no password reset. If the password is forgotten, reinstalling the app is
  the only way back in, and that erases local data. Keep a JSON backup.
- JSON backups are not encrypted; store them somewhere you trust.
- Everything else from 1.0.0 remains: dashboard, ledger, budgets, reports, debts,
  recurring entries, categories, currencies, receipts, calendar reminders, backups
  and CSV export.

### Install

1. Download `FinanceApp-Android.apk` below.
2. Open it on the phone and allow install from unknown sources if prompted.
3. Install, open FinanceApp, and create your local account.

> This build is signed with the local debug key for sideload testing. It is not a Play Store build.

**SHA-256:** `B04E82AB2FB849DF444F3C9C3EC55DA8694CE9E9DE3DB69B81D9A7B568050A7E`
