# RentLedger — Architecture

## Clean Architecture + MVVM Layers
Package root: `com.example` (with `applicationId = "com.tufaful.rentledger"`).

1. **`core/`**:
   - `core/common`: `MoneyFormatter` (`Long` poisha formatting & validation), `DateUtil` (ISO-8601 `YYYY-MM-DD` / `YYYY-MM` helpers), `LocalizationHelper`, `Result` wrappers, `LocaleManager`.
   - `core/designsystem`: `RentLedgerTheme`, `AppSpacing`, `LocalDatePattern`, `Color.kt`, `Type.kt`, `Shapes.kt`, `Components.kt` (TopAppBar, KPI cards, MoneyText, StatusTag, EmptyState, ConfirmationDialog), `SharedModals.kt`, `TransactionVoucherModal.kt`.
   - `core/database`: `RentLedgerDatabase` (`rentledger.db`), 26 Room entities, DAOs, `Migrations.kt`, `DatabaseSeeder.kt`, `DemoDataSeeder.kt`.
   - `core/datastore`: `SettingsDataStore` (language, theme, date/number format, PIN lock metadata, failed-attempt lockout state, biometric toggle).
   - `core/security`: `PinSecurityManager` (PBKDF2 + Keystore), `BiometricAuthHelper`.
   - `core/backup`: `BackupManager` (AES-256-GCM `.rledger` export/restore, SHA-256 checksum, pre-restore snapshot, rollback safety).
   - `core/notifications`: `ReminderScheduler`, `ReminderWorker`.
   - `core/export`: `ReportExportEngine` (PDF, CSV, XLSX, receipt voucher PDF generators).

2. **`domain/`** (Pure Kotlin — zero Android UI or Room dependencies):
   - `domain/model`: Business domain models, enums, `MoneyPoisha`, report models.
   - `domain/repository`: Repository interfaces.
   - `domain/accounting`: `AccountingEngine` (double-entry journal builder, debit==credit invariant validator, trial balance builder, account balance reconstructor, reversal builder).
   - `domain/usecase`: Use cases for properties, units, tenants, tenancies, billing, payments, deposits, expenses, reports.

3. **`data/`**:
   - `data/mapper`: Entity <-> Domain mappers.
   - `data/repository`: Transactional Room-backed repository implementations (`withTransaction`).

4. **`di/`**:
   - `RentLedgerContainer` & `ViewModelFactory` providing constructor-injected repositories and use cases.

5. **`feature/`**:
   - `dashboard`, `properties`, `tenants`, `tenancies`, `billing`, `payments`, `deposits`, `ledger`, `expenses`, `reports`, `reminders`, `backup`, `settings`, `security`, `more`.
