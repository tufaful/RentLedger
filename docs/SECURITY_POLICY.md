# RentLedger — Security Policy

- All data resides in Android private app storage (`context.filesDir` and Room SQLite database).
- No network permissions (`INTERNET` is intentionally omitted from `AndroidManifest.xml`).
- App Lock uses PBKDF2WithHmacSHA256 salted hashes stored in DataStore, plus optional `BiometricPrompt`.
- Repeated failed PIN attempts trigger an escalating lockout cooldown timer on both `AppLockScreen` and PIN verification prompts. Changing or disabling App Lock PIN requires verifying the current PIN first.
- `.rledger` backup bundles use `PBKDF2WithHmacSHA256` (120,000 iterations) + `AES/GCM/NoPadding` (256-bit key, 96-bit random IV, 128-bit auth tag) + SHA-256 payload checksum inside a versioned envelope, with an explicit warning that lost backup passwords cannot be recovered.
- Restoring a `.rledger` file validates format version, password/GCM tag, SHA-256 checksum, and SQLite integrity, creates a pre-restore safety backup first, and rolls back automatically if any validation step fails.
