# RentLedger — Application Flow Specification

## 1. Startup & Security Gate
1. `MainActivity` launches -> checks `AppLockManager` (PIN enabled in DataStore / Keystore).
2. If PIN lock is enabled and session is locked -> presents `AppLockScreen` (PIN keypad with failed-attempt lockout timer + optional BiometricPrompt).
3. Upon unlock (or if lock disabled) -> navigates into `MainShell` with 5 primary tabs:
   - `Home` (Dashboard)
   - `Properties`
   - `Tenants`
   - `Ledger`
   - `More`

## 2. Primary Navigation & Task Flows
- **Home -> Welcome Quick-Start Card (Empty Portfolio)**: Displays a 3-step setup guide (`Add Property`, `Create Units`, `Add Tenants & Start Billing`) when the portfolio has no properties yet.
- **Home -> Shared TopBar**: Direct shortcuts for `Notifications/Reminders`, `Add Expense`, and `+ Collect`.
- **Home -> Circular `+` Speed-Dial FAB**: Expands a quick-action menu (`Collect`, `Expense`, `Bills`, `Deposits`, `Reports`) with backdrop dismissal.
- **Home -> Month/Period Filter & Chart**: Switch `< Month >` / `< Year >` or `Monthly / Annual` mode, filter by property, and tap any 6-month chart bar for collected vs. due details.
- **Home / Lists -> Tap Any Transaction**: Opens `TransactionVoucherModal` for itemized breakdown, double-entry lines, Share Text, Share PDF, Save PDF, or Copy Summary.
- **Receive Payment (`Collect`)**: Live inline tenant search list (or direct CTA to `Tenants` when none exist) -> auto/manual allocation across open charges, advance application, and instant receipt sharing.
- **Properties -> Property Card**: Opens `PropertyDetailScreen` (property KPIs, units list, add/edit unit, archive property, property report, contextual Add Expense).
- **Property Detail -> Vacant Unit -> Assign Tenant**: Opens the **Assign Tenant** modal dialog (select tenant, start date, end date, rent, deposit requirement, due day, agreement ref & notes).
- **Tenants -> Tenant Card**: Opens `TenantDetailScreen` (statement, historical tenancies, edit/archive, collect payment, assign to vacant unit, call/SMS with missing-app feedback).
- **Ledger -> Sub-tabs**: Switches between `Journal Entries`, `Chart of Accounts`, `Cash & Bank Book`, and `Trial Balance`, with search/month/source filters, friendly localized labels paired with compact account codes, and direct PDF/CSV/XLSX export.
- **More -> Operations & Settings**:
  - `Monthly Rent & Utility Billing` -> meter reading entry, idempotent batch generation, and discount/waiver adjustments (with a **Full balance** quick-fill helper)
  - `Security Deposit Liability` -> receive, deduct, apply to due, refund
  - `Property Expenses` -> draft/post/reverse expenses with receipt attachments
  - `Financial Reports` -> 15 report views (**General Ledger** first & default, month selector capped at current month) + PDF/CSV/XLSX export
  - `Reminders & Due Alerts` -> local WorkManager reminders, upcoming expirations, and Android notification permission / Settings fallback
  - `Encrypted Backup (.rledger)` -> SAF export/restore with unrecoverable-password warning, password & checksum verification, and restore history
  - `Settings` -> Owner Profile, PIN & Biometric Lock (requires current PIN verification before changing/disabling, unrecoverable-PIN warning), Language (EN/BN), 3 Color Themes (**Editorial Burgundy**, **Emerald Ledger**, **Classic iOS**), Theme Mode (Light/Dark/System), Date/Numeral formatting, **Audit Log** dialog (automatically retains up to 7 days / 100 entries, with empty state), **Clear All Data**, About card & dialog with **Tufaful Ambia** developer credit, clickable GitHub repository link, and `tufaful.inbox@gmail.com` contact email (version row intentionally omitted).
