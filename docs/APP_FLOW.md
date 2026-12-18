# RentLedger — Application Flow Specification

## 1. Startup & Security Gate
1. `MainActivity` launches -> checks `AppLockManager` (PIN enabled in DataStore / Keystore).
2. If PIN lock is enabled and session is locked -> presents `AppLockScreen` (PIN keypad + optional BiometricPrompt).
3. Upon unlock (or if lock disabled) -> navigates into `MainShell` with 5 primary tabs:
   - `Home` (Dashboard)
   - `Properties`
   - `Tenants`
   - `Ledger`
   - `More`

## 2. Primary Navigation & Task Flows
- **Home -> Collect CTA**: Opens `ReceivePaymentScreen` (task flow, back button, no bottom nav).
- **Home -> Notification Bell**: Opens `RemindersScreen` (local WorkManager reminders & upcoming expirations).
- **Properties -> Property Card**: Opens `PropertyDetailScreen` (property KPIs, units list, add/edit unit, archive property, property report).
- **Property Detail -> Vacant Unit -> Assign Tenant**: Opens `CreateTenancyScreen` (select tenant, start date, rent term, due day, deposit requirement).
- **Tenants -> Tenant Card**: Opens `TenantDetailScreen` (statement, historical tenancies, edit/archive, collect payment).
- **Ledger -> Sub-tabs**: Switches between `Journal Entries`, `Chart of Accounts`, `Cash & Bank Book`, and `Trial Balance`, with direct PDF/CSV/XLSX export.
- **More -> Operations & Settings**:
  - `Monthly Rent & Utility Billing` -> meter reading entry & idempotent batch generation
  - `Security Deposit Liability` -> receive, add, apply to due, refund
  - `Property Expenses` -> draft/post/reverse expenses
  - `Financial Reports` -> 15 report views + PDF/CSV/XLSX export
  - `Encrypted Backup (.rledger)` -> SAF export/restore with password & checksum verification
  - `Settings` -> Owner Profile, PIN & Biometric Lock, Language (EN/BN), Theme (Light/Dark/System), Formatting, About & Licenses.
