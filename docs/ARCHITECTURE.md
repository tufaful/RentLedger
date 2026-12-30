# RentLedger — Architecture

## Clean Architecture + MVVM Layers
Package root: `com.example` (with `applicationId = "com.tufaful.rentledger"`).

1. **`core/`**:
   - `core/common`: `MoneyFormatter` (`Long` poisha formatting & validation), `DateUtil` (ISO-8601 `YYYY-MM-DD` / `YYYY-MM` helpers), `LocalizationHelper`, `ErrorMessageFormatter` (localized EN/BN validation, backup, and export error formatting).
   - `core/designsystem`: `RentLedgerTheme`, `AppTheme` (`BURGUNDY`, `EMERALD`, `CLASSIC_IOS`), `ThemeMode`, `LedgerThemeStyle`, `AppSpacing`, `LocalDatePattern`, `Color.kt`, `Type.kt`, `Components.kt`, `SharedModals.kt`, `TransactionVoucherModal.kt`.
   - `core/database`: `RentLedgerDatabase` (`rentledger.db`), 26 Room entities, 6 DAOs, `DatabaseMigrations.kt`, `DatabaseSeeder.kt` (chart of accounts, payment methods, utility types, and expense categories only—zero demo records).
   - `core/datastore`: `SettingsDataStore` (`rentledger_settings`: language, theme mode, color theme, date/number format, PIN lock metadata, failed-attempt lockout state, biometric toggle).
   - `core/security`: `PinSecurityManager` (`PBKDF2WithHmacSHA256` + Android Keystore wrapping).
   - `core/storage`: `AttachmentStorage` (internal `attachments/` & `receipts/` persistence with extension & 10 MB limits and canonical path checks).
   - `core/backup`: `BackupManager` (AES-256-GCM `.rledger` export/restore, SHA-256 checksum, bounded zip extraction, pre-restore snapshot, rollback safety).
   - `core/notifications`: `ReminderScheduler`, `ReminderWorker`.
   - `core/export`: `ReportExportEngine` (PDF, CSV with formula protection, OpenXML XLSX, receipt voucher PDF generators).

2. **`domain/`** (Pure Kotlin — zero Android UI or Room dependencies):
   - `domain/model`: Business domain models, dashboard models, exceptions, voucher models.
   - `domain/repository`: Repository interfaces.
   - `domain/accounting`: `AccountingEngine` (double-entry journal builder, debit==credit invariant validator, trial balance builder, account balance reconstructor, reversal builder).

3. **`data/`**:
   - `data/mapper`: Entity <-> Domain mappers.
   - `data/repository`: Transactional Room-backed repository implementations (`withTransaction`, including 7-day / 100-entry audit log retention pruning) plus `JournalPersistenceHelper`.
   - `data/voucher`: `TransactionVoucherResolver` (resolves itemized vouchers across payments, charges, deposits, expenses, and journal entries).

4. **`di/`**:
   - `RentLedgerContainer` & `RentLedgerViewModelFactory` providing constructor-injected repositories and services.

5. **`feature/`**:
   - `dashboard`, `properties`, `tenants`, `billing`, `payments`, `deposits`, `ledger`, `expenses`, `reports`, `reminders`, `backup`, `settings`, `security`, `more`, `navigation`.
