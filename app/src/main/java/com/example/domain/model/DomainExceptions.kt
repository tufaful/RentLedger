package com.example.domain.model

sealed class RentLedgerException(message: String) : IllegalStateException(message)

class ValidationException(message: String) : RentLedgerException(message)

class UnbalancedJournalException(debit: Long, credit: Long) :
    RentLedgerException("Journal entry is unbalanced: debit=$debit poisha, credit=$credit poisha")

class DuplicateBillingException(tenancyId: String, billingMonth: String, chargeKey: String) :
    RentLedgerException("Duplicate charge blocked for tenancy=$tenancyId month=$billingMonth key=$chargeKey")

class DuplicatePaymentException(idempotencyKey: String) :
    RentLedgerException("Duplicate payment blocked for key=$idempotencyKey")

class UnitAlreadyOccupiedException(unitId: String) :
    RentLedgerException("Unit $unitId already has an active tenancy")

class AllocationExceedsChargeException(chargeId: String, requested: Long, remaining: Long) :
    RentLedgerException("Allocation $requested exceeds remaining $remaining for charge $chargeId")

class InsufficientDepositBalanceException(held: Long, requested: Long) :
    RentLedgerException("Insufficient security deposit balance: held=$held, requested=$requested")

class InsufficientAdvanceBalanceException(available: Long, requested: Long) :
    RentLedgerException("Insufficient tenant advance balance: available=$available, requested=$requested")

class ImmutableTransactionException(entity: String, id: String) :
    RentLedgerException("$entity ($id) is posted and immutable; use a reversal transaction instead")
