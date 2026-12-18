# RentLedger — Database Schema (`rentledger.db`)

- **Engine**: SQLite via Room (`version = 1`, `exportSchema = true`).
- **Money Representation**: `INTEGER` (`Long` in Kotlin) minor currency units (**poisha**, `100 poisha = 1 BDT`).
- **Dates**: ISO-8601 strings (`YYYY-MM-DD` for dates, `YYYY-MM` for billing months) and `INTEGER` epoch millis for `createdAt`/`updatedAt`.

## Tables (26)
### Property & Tenancy (1–6)
1. `owner_profile`
2. `properties`
3. `units` — FK `propertyId -> properties(id)` ON DELETE RESTRICT; UNIQUE `(propertyId, unitNumber)`
4. `tenants`
5. `tenancies` — FK `unitId -> units(id)`, `tenantId -> tenants(id)` ON DELETE RESTRICT; partial UNIQUE index on `(unitId)` WHERE `status = 'ACTIVE'`
6. `rent_terms` — FK `tenancyId -> tenancies(id)` ON DELETE RESTRICT; UNIQUE `(tenancyId, effectiveFromIso)`

### Billing & Utilities (7–12)
7. `charges` — FKs `tenancyId`, `propertyId`, `unitId`, `tenantId`; composite UNIQUE `(tenancyId, billingMonth, chargeKey)` preventing duplicate monthly charges
8. `charge_adjustments` — FK `chargeId -> charges(id)`
9. `utility_types`
10. `utility_meters` — FKs `unitId`, `utilityTypeId`; UNIQUE `(unitId, utilityTypeId)`
11. `utility_readings` — FK `meterId -> utility_meters(id)`; UNIQUE `(meterId, billingMonth)`
12. `payment_allocations` — FKs `paymentId`, `chargeId`

### Payments & Deposits (13–16)
13. `payments` — FK `tenantId -> tenants(id)`; UNIQUE `(idempotencyKey)`, UNIQUE `(receiptNumber)`
14. `payment_methods` — FK `accountId -> accounts(id)`; UNIQUE `(code)`
15. `deposits` — FK `tenancyId -> tenancies(id)` UNIQUE, `tenantId -> tenants(id)`
16. `deposit_transactions` — FK `depositId -> deposits(id)`

### Accounting & Expenses (17–21)
17. `accounts` — UNIQUE `(code)`
18. `journal_entries` — UNIQUE `(entryNumber)`
19. `journal_lines` — FKs `journalEntryId -> journal_entries(id)`, `accountId -> accounts(id)`
20. `expense_categories` — FK `expenseAccountId -> accounts(id)`; UNIQUE `(code)`
21. `expenses` — FKs `propertyId` (nullable), `unitId` (nullable), `categoryId`

### System (22–26)
22. `attachments`
23. `reminders`
24. `audit_logs`
25. `app_settings`
26. `backup_history`
