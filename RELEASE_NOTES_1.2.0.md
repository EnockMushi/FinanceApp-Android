## FinanceApp Android 1.2.0

Offline password recovery for the fully offline, native Android FinanceApp.

### What's new

- **Security questions at signup.** Creating an account now takes two steps:
  choose a password, then pick two questions and answer them. Answers are trimmed,
  lowercased, and stored only as salted PBKDF2-HMAC-SHA256 hashes.
- **One-time recovery code.** After signup, FinanceApp shows a random code such as
  `ABCD-EFGH-JKLM` exactly once. Only its hash is stored. Write it down or copy it —
  it can reset a forgotten password if the security answers are forgotten too.
- **Forgot password flow.** The unlock screen now has **Forgot password?**. Reset the
  password by answering both questions or by entering the recovery code.
- **Attempt throttling.** After five wrong answers or codes, reset is paused for
  30 seconds to slow guessing.
- **Erase as the honest last resort.** If recovery is impossible, the app offers
  **Erase all data and start over** with a typed `ERASE` confirmation. A JSON backup
  can be restored afterwards because backups do not contain credentials.
- **Recovery management in Settings.** Existing 1.1.0 accounts can open
  **Settings → Recovery** to add or update questions and generate a fresh code.
  Updating recovery replaces the old code.

### Why there is no email reset

An email stored on the phone is not a secret, and checking typed text against it
proves nothing. Real email verification needs a server, internet access, and an
`INTERNET` permission. FinanceApp stays fully offline, so recovery is local:
security questions, a recovery code, or erasing local data.

### Install

1. Download `FinanceApp-Android.apk` below.
2. Open it on the phone and allow install from unknown sources if prompted.
3. Install and open FinanceApp. Existing accounts keep their password; new accounts
   set up recovery questions during signup.

> This build is signed with the local debug key for sideload testing. It is not a Play Store build.

### Checksum

```
SHA-256 (FinanceApp-Android.apk)
20464BCAA2B817FA9D0A5B515360B8DDA1DDE841E69B5B9C0A5A9409F9F9777D
```

Size: 13,244,565 bytes
