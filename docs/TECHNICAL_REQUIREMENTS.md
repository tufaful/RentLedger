# RentLedger — Technical Requirements

- **Platform**: Native Android (`applicationId = "com.tufaful.rentledger"`, `versionCode = 174`, `versionName = "1.7.4"`, Min SDK 24, Compile/Target SDK 36, Kotlin + Jetpack Compose + Material 3).
- **Persistence**: Room (`rentledger.db`, 26 entities, `exportSchema = true`, explicit migrations, WAL mode, foreign keys enabled). Local `audit_logs` retention automatically prunes entries older than **7 days** and caps history at **100 entries**.
- **Preferences**: Jetpack DataStore Preferences (`rentledger_settings` — language, `ThemeMode`, `AppTheme`, numerals, date pattern, PIN/biometric lock metadata).
- **Localization & Feedback**: Complete EN/BN resource parity (`values/` & `values-bn/`) plus centralized `ErrorMessageFormatter` translating domain, validation, backup, and export errors into natural Bengali while honoring numeral preferences.
- **Background Work**: WorkManager (`ReminderWorker`) for daily local due/rent/expiry checks.
- **Security**:
  - Android Keystore (`AES/GCM/NoPadding`) + `PBKDF2WithHmacSHA256` for PIN verification & `.rledger` backup encryption.
  - Zero-permission Android Photo Picker (`PickVisualMedia`) copied into app-private storage (`AttachmentStorage`, 10 MB limit, allowed image extensions) and Storage Access Framework (`CreateDocument` / `OpenDocument`).
  - Bounded `.rledger` restore validation (128 MB max file, 2,000 max entries, 256 MB max extracted payload, canonical path confinement).
- **Exports**:
  - Native PDF writer (`ReportExportEngine`) for tabular reports and itemized receipt vouchers.
  - RFC 4180 UTF-8 (with BOM) CSV writer with spreadsheet formula-injection neutralization.
  - Standard OpenXML `.xlsx` archive generator (`ZipOutputStream` with `[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml`, `xl/_rels/workbook.xml.rels`, `xl/worksheets/sheet1.xml`, `xl/sharedStrings.xml`) — 100% offline with zero heavyweight external POI dependencies.
  - **15 Financial Reports** with **General Ledger** (`ReportType.GENERAL_LEDGER`) ordered first and selected by default, with month selection capped at the current month.
