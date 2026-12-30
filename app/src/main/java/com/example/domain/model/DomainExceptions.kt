package com.example.domain.model

import com.example.core.common.MoneyFormatter

sealed class RentLedgerException(message: String) : IllegalStateException(message)

class ValidationException(message: String) : RentLedgerException(message)

class UnbalancedJournalException(debit: Long, credit: Long) :
    RentLedgerException(
        "Journal entry is unbalanced: debit=${MoneyFormatter.formatBdt(debit)}, credit=${MoneyFormatter.formatBdt(credit)}"
    )

class DuplicateBillingException(tenancyId: String, billingMonth: String, chargeKey: String) :
    RentLedgerException("Duplicate charge blocked for tenancy=$tenancyId month=$billingMonth key=$chargeKey")

class DuplicatePaymentException(idempotencyKey: String) :
    RentLedgerException("Duplicate payment blocked for key=$idempotencyKey")

class UnitAlreadyOccupiedException(unitId: String) :
    RentLedgerException("Unit $unitId already has an active tenancy")

class AllocationExceedsChargeException(chargeId: String, requested: Long, remaining: Long) :
    RentLedgerException(
        "Allocation ${MoneyFormatter.formatBdt(requested)} exceeds remaining ${MoneyFormatter.formatBdt(remaining)} for charge $chargeId"
    )

class InsufficientDepositBalanceException(held: Long, requested: Long) :
    RentLedgerException(
        "Insufficient security deposit balance: held=${MoneyFormatter.formatBdt(held)}, requested=${MoneyFormatter.formatBdt(requested)}"
    )

class InsufficientAdvanceBalanceException(available: Long, requested: Long) :
    RentLedgerException(
        "Insufficient tenant advance balance: available=${MoneyFormatter.formatBdt(available)}, requested=${MoneyFormatter.formatBdt(requested)}"
    )

class ImmutableTransactionException(entity: String, id: String) :
    RentLedgerException("$entity ($id) is posted and immutable; use a reversal transaction instead")
