# RentLedger — File Size & Modularity Policy

- Target < 500 lines per Kotlin source file.
- Split database DAOs by functional boundary (`PropertyUnitDao`, `TenantTenancyDao`, `BillingDao`, `PaymentDepositDao`, `AccountingDao`, `SystemDao`).
- Split ViewModels, Screen composables, and Form/Dialog sub-components into separate focused files per feature package.
- Keep business rules in `domain/` rather than Composables or ViewModels.
- When expanding existing multi-section files currently exceeding 500 lines (`DashboardScreen`, `MonthlyBillingScreen`, `SettingsScreen`, `ReportsViewModel`, `TenantDetailScreen`, `ReportExportEngine`, `PropertyDetailScreen`, `ReceivePaymentScreen`, `Theme`, `TenantsScreen`, `TransactionVoucherModal`, `ExpensesScreen`, `AccountingEngine`, `LedgerScreen`, `MainActivity`, `DemoDataSeeder`, `SecurityDepositScreen`, `Components`, `PropertiesScreen`, `BillingRepositoryImpl`), extract new sub-components into separate focused files progressively.
- Unused template files under `com/example/ui/theme/` remain unreferenced; all active theming lives in `com/example/core/designsystem/`.
