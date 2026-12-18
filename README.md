# RentLedger 🏢📊

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024%2B)-green.svg)]()
[![Tech Stack](https://img.shields.io/badge/Tech-Kotlin%20%7C%20Jetpack%20Compose%20%7C%20Room-orange.svg)]()
[![Language](https://img.shields.io/badge/Docs-English%20%7C%20%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE-teal.svg)](README_BN.md)

**RentLedger** is a robust, 100% offline-first native Android rental property management and double-entry accounting application built for landlords, property managers, and real estate portfolio owners. Developed by **Tufaful Ambia**.

> 🌐 **বাংলায় পড়ুন:** [README_BN.md](README_BN.md)

---

## 🌟 Key Features & Highlights

- **🔐 100% Offline & Private**: Powered by a 26-table Room SQLite database (`rentledger.db`) with foreign keys, composite unique constraints, and exported schemas—zero cloud dependencies, external telemetry, or subscriptions.
- **⚖️ Double-Entry Accounting Engine**: Strict double-entry bookkeeping in integer minor currency units (poisha for BDT `৳`). Every posted transaction enforces `Debit == Credit` with immutable journal entries, Chart of Accounts, and reversal-only corrections.
- **🧾 Universal Interactive Transaction Vouchers**: Tap any transaction across **Home**, **Payments**, **Expenses**, **Security Deposits**, **Monthly Billing**, or **General Ledger** to inspect an itemized voucher with verified `Dr / Cr` journal lines, **Share Text**, **Share PDF**, **Save PDF** (Storage Access Framework), and **Copy Summary**.
- **🏘️ Complete Portfolio & Tenancy Lifecycle**: Multi-property and multi-unit management, vacant/occupied status tracking, tenant directory, historical tenancy records, and effective-dated rent terms.
- **💡 Monthly Billing, Utilities & Payment Allocation**: Idempotent monthly rent runs, metered & fixed utility billing, multi-charge payment allocation, automatic tenant advance balance handling, security deposit liability tracking/refunds/deductions, and draft/posted property expenses.
- **📈 15 Professional Financial Reports**: Monthly & Annual Rent, Property/Tenant/Unit-wise statements, Collection, Outstanding receivables, Advance balances, Security Deposit liability, Utility, Expense, Cash Book, General Ledger, Trial Balance, and Income & Expense Statement—exportable to **PDF**, **CSV**, and **XLSX**.
- **🔒 Encrypted Backups, Audit Log & App Lock**:
  - **AES-256-GCM** password-encrypted `.rledger` backup bundles with PBKDF2 key derivation, SHA-256 integrity checks, and automatic pre-restore safety snapshots.
  - **PIN & Biometric App Lock** backed by Android Keystore & AndroidX Biometric.
  - **Immutable Audit Log** recording portfolio, billing, security, and backup events.
- **🔔 Local Reminders & Demo Sandbox**: Offline WorkManager rent due and lease expiry alerts, plus an authentic double-entry demo portfolio seeder with one-tap demo reset or clean slate wipe in Settings.
- **🌐 Bilingual & Customizable UI**: Full **English** and **Bengali (`বাংলা`)** localization, optional **Bengali numerals (`০১২৩৪৫৬৭৮৯`)**, Light / Dark / System Material 3 themes, and custom typography (`Libre Franklin`, `Outfit`, `JetBrains Mono`).

---

## 🏗️ Architecture & Tech Stack

- **Architecture**: Clean Architecture + MVVM (`core/`, `domain/`, `data/`, `di/`, `feature/`) with constructor injection (`RentLedgerContainer` & `RentLedgerViewModelFactory`).
- **UI & Design System**: Jetpack Compose + Material Design 3 + Type-safe Navigation Compose (`@Serializable` routes) + Edge-to-Edge layout.
- **Persistence & Preferences**: Room SQLite (`2.7.0` with KSP) + Jetpack DataStore Preferences.
- **Concurrency & Background**: Kotlin Coroutines & `StateFlow` + WorkManager (`ReminderWorker`).
- **Security & Export**: Android Keystore, AndroidX Biometric, custom PDF (`PdfDocument`), CSV, and XLSX (`ZipOutputStream`) export engine.
- **SDK Targets**: `minSdk = 24`, `compileSdk / targetSdk = 36`, Java 11.

---

## 📂 Repository Structure

```text
├── app/src/main/java/com/example/
│   ├── core/       # BackupManager, ReportExportEngine, PinSecurityManager, ReminderWorker,
│   │               # Room Database (26 entities, 6 DAOs), DataStore, Design System & Voucher Modal
│   ├── domain/     # Pure Kotlin AccountingEngine, Domain Models, Exceptions & Repository interfaces
│   ├── data/       # Repository implementations, Entity Mappers, DemoDataSeeder & TransactionVoucherResolver
│   ├── di/         # Manual DI container (RentLedgerContainer) & ViewModelFactory
│   └── feature/    # Compose screens & ViewModels (Dashboard, Properties, Tenants, Billing,
│                   # Payments, Deposits, Expenses, Ledger, Reports, Reminders, Backup, Settings, AppLock)
├── app/src/test/   # JVM unit & Robolectric audit tests (Accounting, DB/Backup, Demo flows, UI)
└── docs/           # PRD, Architecture, Accounting Rules, Database Schema, Security & UI Specs
```

---

## 🛠️ Build & Test

Ensure Android SDK (API 36) and JDK 17+ are configured, then run:

```bash
# Build debug APK
./gradlew assembleDebug

# Run local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest
```

---

## 📚 Documentation & Policies

- [Changelog](CHANGELOG.md)
- [Product Requirements (PRD)](docs/PRD.md)
- [Architecture Overview](docs/ARCHITECTURE.md)
- [Accounting Rules](docs/ACCOUNTING_RULES.md)
- [Database Schema](docs/DATABASE_SCHEMA.md)
- [Security Policy](SECURITY.md) & [App Security Design](docs/SECURITY_POLICY.md)
- [Contributing](CONTRIBUTING.md) & [Code of Conduct](CODE_OF_CONDUCT.md)

---

## 📜 License

Distributed under the **Apache License 2.0**. See [LICENSE](LICENSE) for more information.

Developed with ❤️ by **Tufaful Ambia**.
