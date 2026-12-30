# Changelog

## [1.7.4] - 2026-12-29
### Added
- Bilingual English & Bengali Privacy Policy (`PRIVACY_POLICY.md` and standalone HTML at `docs/privacy-policy.html`) and step-by-step Google Play release guide (`docs/PLAY_STORE_RELEASE_GUIDE_BN.md`).
- Onboarding **Welcome to RentLedger** 3-step quick-start card on Home for brand-new empty portfolios, plus `< Year >` navigation arrows in Annual mode.
- Centralized `ErrorMessageFormatter` translating domain, repository, backup/restore, and export validation errors into natural Bengali while honoring user numeral settings and formatting money values in BDT (`৳`) instead of raw poisha.
- Automatic audit log retention pruning (`SystemRepositoryImpl` / `SystemDao`): retains up to **7 days or 100 entries** (whichever limit is reached first), with an empty-state view in the Audit Log dialog.
- Explicit unrecoverable-PIN warning in the Set PIN dialog, dialer/SMS app availability checks with user feedback, and **Open Settings** fallback when notification permission is permanently denied.

### Changed
- **Removed all demo/sample data flows** (`DemoDataSeeder` and `SettingsDataStore` demo seed flag); the app now launches with a clean empty ledger and system chart of accounts (`DatabaseSeeder`).
- Updated Gradle configuration to `versionCode = 174`, `versionName = "1.7.4"`, and aligned developer contact email to `tufaful.inbox@gmail.com`.
- Removed the app version row from the Settings **About** dialog per owner preference while retaining **Tufaful Ambia** credit, GitHub link, and email.
- Upgraded `Snackbar` feedback across screens to use `Scaffold` `snackbarHost` / floating bottom overlays so page layouts do not shift, added `verticalScroll` to `AppLockScreen` and all form dialogs, and moved remaining hardcoded voucher modal labels to `strings.xml` / `values-bn/strings.xml`.
- Updated `DiscountWaiverDialog` to start with an empty adjustment field paired with a **Full balance** quick-fill button to prevent accidental full waivers, capped `ReportsScreen` navigation at the current month, and clarified Ledger "All months" filter text.

## [1.1.0] - 2026-12-22
### Added
- Two additional color themes alongside **Editorial Burgundy**: **Emerald Ledger** and skeuomorphic glossy **Classic iOS** (iOS 6 style with pinstriped backdrop, wet-glass top bar, carbon-glass bottom bar/rail, beveled cards, steel-blue hero card, aqua-blue buttons/FAB, and squircle icon badges), supporting both **Light** and **Dark** modes.
- Developer credit (**Tufaful Ambia**) with clickable GitHub repository link (`github.com/tufaful/RentLedger`) and contact email in both the **Settings About** card and **About** dialog (English & Bengali).
- Dashboard `< Month >` navigation bar, interactive 6-month collection vs. due bar chart tooltip, and circular `+` Speed-Dial FAB (`Collect`, `Expense`, `Bills`, `Deposits`, `Reports`) with backdrop scrim and `BackHandler` dismissal.
- Live inline tenant search list in Receive Payment, search/month filters in General Ledger & Cash Book, and localized friendly journal source labels paired with compact account codes.
- Current PIN verification dialog and failed-attempt lockout timer before changing or disabling App Lock PIN, plus an explicit unrecoverable-password warning on `.rledger` backup export.
- Centralized `AppSpacing` compact layout tokens (`12.dp` horizontal margins, `10.dp` section gaps, `12.dp`/`10.dp` card padding) and `LocalDatePattern` propagation across all screens and vouchers.
- CSV formula-injection neutralization in `ReportExportEngine` and bounded backup file size, zip entry count, and extraction size limits in `BackupManager`.

### Changed
- Reordered **General Ledger** to be the first and default report in **Financial Reports**.
- Aligned `applicationId` to `com.tufaful.rentledger`.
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
