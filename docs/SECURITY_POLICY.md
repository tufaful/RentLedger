# RentLedger — Security Policy

- All data resides in Android private app storage (`context.filesDir` and Room SQLite database `rentledger.db`).
- No network permissions (`INTERNET` is intentionally omitted from `AndroidManifest.xml`).
- `android:allowBackup="false"` prevents silent cloud backup of sensitive financial records.
- App Lock uses `PBKDF2WithHmacSHA256` (100,000 iterations) salted hashes stored in DataStore (`rentledger_settings`), wrapped with Android Keystore `AES/GCM/NoPadding` where available, plus optional `BiometricPrompt`.
- Repeated failed PIN attempts trigger an escalating lockout cooldown timer (30s to 300s) on both `AppLockScreen` and PIN verification prompts. Changing or disabling App Lock PIN requires verifying the current PIN first.
- `.rledger` backup bundles use `PBKDF2WithHmacSHA256` (120,000 iterations) + `AES/GCM/NoPadding` (256-bit key, 96-bit random IV, 128-bit auth tag) + SHA-256 payload checksum inside a versioned envelope, with an explicit warning that lost backup passwords cannot be recovered.
- Restoring a `.rledger` file validates format/schema version, password/GCM tag, SHA-256 checksum, canonical zip paths (zip-slip protection), archive size (128 MB max), zip entry count (2,000 max), extracted size (256 MB max), and SQLite `PRAGMA integrity_check`; creates a pre-restore safety backup first; and rolls back automatically if any step fails.
- Attached images (`AttachmentStorage`) are restricted to allowed image extensions, capped at 10 MB, and confined inside `filesDir/attachments` or `filesDir/receipts` via canonical path checks.
- CSV report exports neutralize leading formula characters (`=`, `+`, `-`, `@`, `\t`, `\r`) on non-numeric values to prevent spreadsheet formula injection.
- `FileProvider` is non-exported and exposes only `cache/exports/`, `files/attachments/`, and `files/receipts/`.
