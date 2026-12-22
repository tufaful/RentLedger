# Changelog

## [Unreleased] - 2026-12-22
### Added
- Two additional color themes alongside **Editorial Burgundy**: **Emerald Ledger** and skeuomorphic glossy **Classic iOS** (iOS 6 style with pinstriped backdrop, wet-glass top bar, carbon-glass bottom bar/rail, beveled cards, steel-blue hero card, aqua-blue buttons/FAB, and squircle icon badges), supporting both **Light** and **Dark** modes.
- Developer credit (**Tufaful Ambia**) with clickable GitHub repository link (`github.com/tufaful/RentLedger`) and contact email (`ambia.inbox@gmail.com`) in both the **Settings About** card and **About** dialog (English & Bengali).
- Dashboard `< Month >` navigation bar, interactive 6-month collection vs. due bar chart tooltip, and circular `+` Speed-Dial FAB (`Collect`, `Expense`, `Bills`, `Deposits`, `Reports`) with backdrop scrim and `BackHandler` dismissal.
- Live inline tenant search list in Receive Payment, search/month filters in General Ledger & Cash Book, and localized friendly journal source labels paired with compact account codes.
- Current PIN verification dialog and failed-attempt lockout timer before changing or disabling App Lock PIN, plus an explicit unrecoverable-password warning on `.rledger` backup export.
- Centralized `AppSpacing` compact layout tokens (`12.dp` horizontal margins, `10.dp` section gaps, `12.dp`/`10.dp` card padding) and `LocalDatePattern` propagation across all screens and vouchers.
- CSV formula-injection neutralization in `ReportExportEngine` and bounded backup file size, zip entry count, and extraction size limits in `BackupManager`.

### Changed
- Reordered **General Ledger** to be the first and default report in **Financial Reports**.
- Aligned `applicationId` to `com.tufaful.rentledger` and `versionName` to `1.0.0` in Gradle configuration.
- Redesigned Dashboard and all primary/secondary screens for balanced compact density while preserving `48.dp` minimum touch targets and Material 3 Light/Dark contrast.
- Updated `EmptyStateView` across filtered lists with clear-search / reset-filter actions and unified localized number/date formatting.
- Updated project documentation (`README`, `README_BN`, `SECURITY`, and `docs/*`) to reflect actual architecture, themes, security safeguards, and report defaults.

### Fixed
- Marked `about_body` with `formatted="false"` in EN/BN string resources to resolve Android Lint `StringFormatCount`, and removed redundant `android:label` from `MainActivity`.
- Cleared deprecated Material icon warnings by migrating `MenuBook` and `ReceiptLong` references to `Icons.AutoMirrored`.
- Fixed and updated Robolectric UI tests (`RentLedgerUiTest`, `DemoAndTransactionAuditTest`, `ClassicIosThemeTest`, `DatabaseAndBackupTest`) for dialog-dismiss timing, Classic iOS styling, and CSV formula protection.

## [1.0.0] - 2026-12-17
### Added
- Initial production release of RentLedger (`com.tufaful.rentledger`).
- 26-table Room SQLite schema (`rentledger.db`) with foreign keys, composite unique keys, and exported schemas.
- Double-entry accounting engine in integer poisha with Chart of Accounts, General Ledger, Trial Balance, and reversal entries.
- Multi-property, multi-unit, tenant, tenancy, effective-dated rent terms, monthly rent & utility billing, multi-charge payment allocation, advance balances, security deposits, and expenses.
- Offline PDF, CSV, and XLSX financial report exports.
- AES-256-GCM encrypted `.rledger` backup and pre-restore-protected restore.
- PIN & Biometric App Lock, WorkManager local due reminders, Material 3 Light/Dark themes, and English/Bengali localization.
