# RentLedger — Double-Entry Accounting Rules

## 1. Fundamental Invariants
1. All monetary values use integer minor units (`Long` poisha; `1 BDT = 100 poisha`). Floating-point arithmetic is strictly prohibited.
2. Every posted `JournalEntry` must have at least 2 `JournalLine` records.
3. For every posted `JournalEntry`: `sum(debitPoisha) == sum(creditPoisha)` and `sum(debitPoisha) > 0`.
4. Posted journal entries, payments, charges, deposit transactions, and posted expenses are **immutable**. Deletions are forbidden; corrections occur exclusively via balanced **reversal journal entries** (`reversalOfEntryId`).

## 2. Chart of Accounts
| Code | Name | Type | Normal Balance |
|------|------|------|----------------|
| 1010 | Cash on Hand | ASSET | DEBIT |
| 1020 | Bank Account | ASSET | DEBIT |
| 1030 | Mobile Banking (bKash) | ASSET | DEBIT |
| 1031 | Mobile Banking (Nagad) | ASSET | DEBIT |
| 1032 | Mobile Banking (Rocket) | ASSET | DEBIT |
| 1033 | Other MFS | ASSET | DEBIT |
| 1100 | Tenant Receivables | ASSET | DEBIT |
| 2100 | Security Deposit Liability | LIABILITY | CREDIT |
| 2200 | Tenant Advance Liability | LIABILITY | CREDIT |
| 4010 | Rental Income | INCOME | CREDIT |
| 4020 | Utility Recovery | INCOME | CREDIT |
| 4030 | Service Charge Income | INCOME | CREDIT |
| 4090 | Other Income | INCOME | CREDIT |
| 5010 | Maintenance Expense | EXPENSE | DEBIT |
| 5020 | Repair Expense | EXPENSE | DEBIT |
| 5030 | Cleaning Expense | EXPENSE | DEBIT |
| 5040 | Security Expense | EXPENSE | DEBIT |
| 5050 | Electricity Expense | EXPENSE | DEBIT |
| 5060 | Water Expense | EXPENSE | DEBIT |
| 5070 | Property Management Expense | EXPENSE | DEBIT |
| 5090 | Other Expenses | EXPENSE | DEBIT |

## 3. Standard Posting Patterns
- **Rent Charge**: Dr `1100 Tenant Receivables` / Cr `4010 Rental Income`
- **Utility Charge**: Dr `1100 Tenant Receivables` / Cr `4020 Utility Recovery` (or `4030 Service Charge Income`)
- **Rent Waiver / Discount**: Dr `4010 Rental Income` / Cr `1100 Tenant Receivables`
- **Payment Received (Allocated)**: Dr `Cash/Bank/MFS` / Cr `1100 Tenant Receivables`
- **Payment Received (Unallocated Advance)**: Dr `Cash/Bank/MFS` / Cr `2200 Tenant Advance Liability`
- **Advance Applied to Charge**: Dr `2200 Tenant Advance Liability` / Cr `1100 Tenant Receivables`
- **Security Deposit Received**: Dr `Cash/Bank/MFS` / Cr `2100 Security Deposit Liability`
- **Security Deposit Applied to Due**: Dr `2100 Security Deposit Liability` / Cr `1100 Tenant Receivables`
- **Security Deposit Deducted (Damage/Forfeit)**: Dr `2100 Security Deposit Liability` / Cr `4090 Other Income`
- **Security Deposit Refunded**: Dr `2100 Security Deposit Liability` / Cr `Cash/Bank/MFS`
- **Expense Posted**: Dr `50xx Expense Account` / Cr `Cash/Bank/MFS`
