# Security Policy

## Offline Data & Threat Model
- RentLedger stores all data locally in Android private storage (`rentledger.db`, DataStore, internal attachments).
- Backups (`.rledger`) are encrypted using **AES-256-GCM** with PBKDF2WithHmacSHA256 key derivation from the user-chosen backup password and verified with SHA-256 checksums.
- App Lock PIN hashes are salted with PBKDF2 and Android Keystore protection.

## Device Loss & Backup Responsibility
Because RentLedger operates 100% offline with no cloud sync, **device loss or uninstallation without an exported `.rledger` backup will permanently lose local records**. Landlords are advised to periodically export encrypted `.rledger` backups to external or cloud drive storage via the Storage Access Framework.

## Reporting Vulnerabilities
Please report security vulnerabilities responsibly via GitHub Security Advisories in `tufaful/RentLedger` before public disclosure.
