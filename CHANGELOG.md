# Changelog

## [1.0.0] - 2026-12-17
### Added
- Initial production release of RentLedger (`com.tufaful.rentledger`).
- 26-table Room SQLite schema (`rentledger.db`) with foreign keys, composite unique keys, and exported schemas.
- Double-entry accounting engine in integer poisha with Chart of Accounts, General Ledger, Trial Balance, and reversal entries.
- Multi-property, multi-unit, tenant, tenancy, effective-dated rent terms, monthly rent & utility billing, multi-charge payment allocation, advance balances, security deposits, and expenses.
- Offline PDF, CSV, and XLSX financial report exports.
- AES-256-GCM encrypted `.rledger` backup and pre-restore-protected restore.
- PIN & Biometric App Lock, WorkManager local due reminders, Material 3 Light/Dark themes, and English/Bengali localization.
