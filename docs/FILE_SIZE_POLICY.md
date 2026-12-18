# RentLedger — File Size & Modularity Policy

- Target < 500 lines per Kotlin source file.
- Split database DAOs by functional boundary (`PropertyUnitDao`, `TenantTenancyDao`, `BillingDao`, `PaymentDepositDao`, `AccountingDao`, `SystemDao`).
- Split ViewModels, Screen composables, and Form/Dialog sub-components into separate focused files per feature package.
- Keep business rules in `domain/` rather than Composables or ViewModels.
