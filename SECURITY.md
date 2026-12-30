# Security Policy

## Offline Data & Threat Model
- RentLedger stores all data locally in Android private storage (`rentledger.db`, `rentledger_settings` DataStore, internal `attachments/` and `receipts/` folders).
- Backups (`.rledger`) are encrypted using **AES-256-GCM** with `PBKDF2WithHmacSHA256` (120,000 iterations) key derivation from the user-chosen backup password and verified with SHA-256 checksums. Restores enforce canonical path confinement, maximum file size (128 MB), entry count (2,000), and extracted size (256 MB) limits.
- User-selected images are copied via Android's zero-permission Photo Picker into app-private storage with extension validation and a 10 MB size limit.
- Exported CSV reports neutralize spreadsheet formula prefixes (`=`, `+`, `-`, `@`, tab, CR) on non-numeric cell values.
- App Lock PIN hashes are salted with `PBKDF2WithHmacSHA256` (100,000 iterations) and wrapped with Android Keystore AES-GCM protection where available.

## Device Loss & Backup Responsibility
Because RentLedger operates 100% offline with no cloud sync, **device loss or uninstallation without an exported `.rledger` backup will permanently lose local records**. Landlords are advised to periodically export encrypted `.rledger` backups to external or cloud drive storage via the Storage Access Framework.

## Reporting Vulnerabilities
Please report security vulnerabilities responsibly via GitHub Security Advisories in `tufaful/RentLedger` or email **tufaful.inbox@gmail.com** before public disclosure.
