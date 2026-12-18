# RentLedger — Technical Requirements

- **Platform**: Native Android (Min SDK 24, Target SDK 36, Kotlin + Jetpack Compose + Material 3).
- **Persistence**: Room (`rentledger.db`, `exportSchema = true`, explicit migrations, WAL mode, foreign keys enabled).
- **Preferences**: Jetpack DataStore Preferences (`settings_prefs`).
- **Background Work**: WorkManager (`ReminderWorker`) for daily local due/rent/expiry checks.
- **Security**:
  - Android Keystore (`AES/GCM/NoPadding`) + PBKDF2WithHmacSHA256 for PIN verification & `.rledger` backup encryption.
  - Zero-permission Android Photo Picker (`PickVisualMedia`) and Storage Access Framework (`CreateDocument` / `OpenDocument`).
- **Exports**:
  - Native Android `PdfDocument` for crisp tabular PDFs.
  - RFC 4180 compliant CSV writer.
  - Standard OpenXML `.xlsx` archive generator (`ZipOutputStream` with `[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml`, `xl/worksheets/sheet1.xml`, `xl/sharedStrings.xml`, `xl/styles.xml`) — 100% offline with zero heavyweight external POI dependencies.
