# RentLedger — Naming Conventions

- **Database Tables & Columns**: `snake_case` tables (`journal_entries`, `rent_terms`); camelCase Kotlin properties with explicit SQL column names where needed.
- **Money Identifiers**: Always suffix poisha values with `Poisha` (e.g., `monthlyRentPoisha`, `debitPoisha`).
- **Date Identifiers**: Suffix ISO date strings with `Iso` (`startDateIso` = `YYYY-MM-DD`, `billingMonth` = `YYYY-MM`), epoch timestamps with `At` (`createdAt`).
- **Compose TestTags**: `snake_case` on all interactive controls (`collect_payment_button`, `add_property_button`).
- **Resources**: Prefix drawables (`ic_...`), descriptive `strings.xml` keys (`nav_home`, `error_duplicate_unit`).
