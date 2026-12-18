# RentLedger — Product Requirements Document (PRD)

## 1. Product Overview
RentLedger is a single-owner, multi-property, 100% offline-first native Android rental management and double-entry accounting application designed specifically for residential landlords operating in BDT (`৳`).

## 2. Core Functional Requirements (FR)
- **FR-01 Dashboard & Portfolio KPIs**: Real-time SQLite-derived metrics (Total Properties, Total/Occupied/Vacant Units, Current Month Rent, Total Collection, Outstanding Receivables, Security Deposit Liability, Total Expenses, Net Operating Income, 6-month Collection vs Outstanding chart, Recent Transactions), with Combined/Property-specific and Monthly/Annual filters.
- **FR-02 Property Management**: Create, edit, archive (soft archival preserving financial history), attach property photo via Android Photo Picker, view property-level summary & reports.
- **FR-03 Unit Management**: Manage unlimited units per property (number, floor, area, bedrooms, bathrooms, default rent, status: Vacant/Occupied/Maintenance/Archived) and unit tenancy history. Enforce single active tenancy per unit.
- **FR-04 Tenant Management**: Manage tenant profile (name, mobile, address, optional photo, optional identity fields, emergency contact, notes), financial statement, and soft archival preserving history.
- **FR-05 Tenancy & Rent Terms**: Create active/future/ended/terminated tenancies with due day, billing cycle, security deposit requirement, agreement notes, and effective-dated `rent_terms` that never alter past billing records.
- **FR-06 Idempotent Monthly Rent & Utility Billing**: Generate monthly rent and fixed/metered utilities (Electricity, Gas, Water, Internet, Service, Cleaning, Other) with composite unique constraints (`tenancyId`, `billingMonth`, `chargeKey`) preventing duplicate billing, plus discounts/waivers/adjustments.
- **FR-07 Payment Collection & Allocation**: Receive full or partial payments via Cash, Bank Transfer, bKash, Nagad, Rocket, or Other MFS; allocate across multiple charges; automatically book unallocated remainder as Tenant Advance Liability; generate receipts; support reversal-only cancellation.
- **FR-08 Security Deposit Liability**: Receive, add, apply to rent due, deduct, and partial/full refund security deposits strictly as a Liability (`2100`), never Rental Income.
- **FR-09 Expense Management**: Create draft expenses, edit drafts, attach receipts, post to double-entry ledger, and correct posted expenses exclusively via reversal entries.
- **FR-10 Double-Entry Accounting & Ledger**: Chart of Accounts, General Ledger, Cash/Bank/MFS Books, Trial Balance (`Total Debit == Total Credit`), Income & Expense summary, integer poisha precision (`Long`).
- **FR-11 Reports & Exports**: Generate real-data financial statements and export offline to PDF, CSV, and XLSX.
- **FR-12 Local Reminders**: WorkManager local notifications for monthly rent, due reminders, utility bills, and agreement expiration.
- **FR-13 Security, Backup & Localization**: PIN + optional Biometric App Lock, AES-256-GCM encrypted `.rledger` backup & pre-restore-protected restore, English & Bengali (`বাংলা`) languages, Light/Dark/System themes.
