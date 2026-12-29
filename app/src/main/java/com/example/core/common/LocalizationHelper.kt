package com.example.core.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.designsystem.AppTheme
import com.example.core.designsystem.ThemeMode
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.ChargeStatus
import com.example.domain.model.ChargeType
import com.example.domain.model.DepositTxType
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.ExpenseStatus
import com.example.domain.model.NormalBalance
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReminderType
import com.example.domain.model.TenancyStatus
import com.example.domain.model.UnitStatus
import com.example.domain.model.UtilityType
import com.example.domain.model.VoucherKind
import java.util.Locale

object LocalizationHelper {

    fun isSystemBengali(): Boolean = Locale.getDefault().language == "bn"

    fun localizedMsg(en: String, bn: String): String = if (isSystemBengali()) bn else en

    fun localizedMsg(en: String, bn: String, isBengali: Boolean): String = if (isBengali) bn else en

    fun toDisplayDigits(input: String, bengaliNumerals: Boolean): String {
        if (!bengaliNumerals) return input
        val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return buildString(input.length) {
            for (c in input) {
                if (c in '0'..'9') append(bn[c - '0']) else append(c)
            }
        }
    }

    fun auditActionLabel(action: String, isBengali: Boolean): String {
        if (!isBengali) return action.replace("_", " ").lowercase()
            .replaceFirstChar { it.uppercase() }
        return when (action.uppercase()) {
            "GENERATE_RENT" -> "মাসিক ভাড়া বিল তৈরি"
            "MANUAL_CHARGE" -> "ম্যানুয়াল চার্জ যোগ"
            "UTILITY_BILL" -> "মিটার রিডিং বিল"
            "UTILITY_METER_BASELINE" -> "মিটারের প্রারম্ভিক রিডিং"
            "CHARGE_ADJUSTMENT" -> "ডিসকাউন্ট / মওকুফ"
            "CHARGE_REVERSE" -> "ভুল চার্জ বাতিল"
            "PAYMENT_POST" -> "পেমেন্ট গ্রহণ"
            "PAYMENT_REVERSE" -> "পেমেন্ট বাতিল (রিভার্স)"
            "ADVANCE_APPLY", "ADVANCE_ADJUSTMENT" -> "অগ্রিম সমন্বয়"
            "ADVANCE_REVERSE" -> "অগ্রিম সমন্বয় বাতিল"
            "DEPOSIT_RECEIVE" -> "জামানত গ্রহণ"
            "DEPOSIT_APPLY" -> "বকেয়ায় জামানত সমন্বয়"
            "DEPOSIT_DEDUCT" -> "জামানত থেকে কর্তন"
            "DEPOSIT_REFUND" -> "জামানত ফেরত"
            "DRAFT_CREATE" -> "খসড়া খরচ তৈরি"
            "DRAFT_UPDATE" -> "খসড়া খরচ সম্পাদনা"
            "EXPENSE_POST" -> "খরচ পোস্ট"
            "EXPENSE_REVERSE" -> "খরচ বাতিল (রিভার্স)"
            "UNIT_ARCHIVE" -> "ইউনিট আর্কাইভ"
            "TENANCY_UPDATE" -> "চুক্তির তথ্য হালনাগাদ"
            "TENANT_ARCHIVE" -> "ভাড়াটিয়া আর্কাইভ"
            "TENANT_RESTORE" -> "ভাড়াটিয়া পুনরুদ্ধার"
            "PROPERTY_ARCHIVE" -> "প্রপার্টি আর্কাইভ"
            "PROPERTY_RESTORE" -> "প্রপার্টি পুনরুদ্ধার"
            "BACKUP_EXPORT" -> "এনক্রিপ্টেড ব্যাকআপ তৈরি"
            "BACKUP_RESTORE" -> "ব্যাকআপ রিস্টোর"
            else -> action.replace("_", " ")
        }
    }

    fun readableAuditDetails(raw: String, isBengali: Boolean): String {
        val cleaned = raw.trim()
        if (cleaned.startsWith("{") && cleaned.endsWith("}")) {
            val messageMatch = Regex(""""(?:message|summary|detail|reason|title)"\s*:\s*"([^"]+)"""")
                .find(cleaned)
                ?.groupValues
                ?.getOrNull(1)
            if (!messageMatch.isNullOrBlank()) return messageMatch
            return cleaned
                .removeSurrounding("{", "}")
                .replace("\"", "")
                .replace(",", " • ")
                .replace(":", ": ")
        }
        return if (cleaned.isBlank()) {
            if (isBengali) "বিস্তারিত তথ্য নেই" else "No additional details"
        } else cleaned
    }

    fun formatTimestamp(
        millis: Long,
        isBengali: Boolean,
        bengaliNumerals: Boolean,
        pattern: String = DateUtil.defaultDisplayPattern
    ): String {
        val iso = DateUtil.todayIso(millis)
        val dateStr = DateUtil.formatDisplayDate(
            isoDate = iso,
            pattern = pattern,
            isBengali = isBengali,
            bengaliNumerals = bengaliNumerals
        )
        val sdf = java.text.SimpleDateFormat("hh:mm a", Locale.US)
        val timeRaw = sdf.format(java.util.Date(millis))
        val timeStr = if (bengaliNumerals) toDisplayDigits(timeRaw, true) else timeRaw
        return "$dateStr, $timeStr"
    }

    fun journalSourceLabel(sourceType: String, isBengali: Boolean): String {
        val key = sourceType.trim().uppercase()
        return if (!isBengali) {
            when (key) {
                "PAYMENT" -> "Rent Payment"
                "CHARGE", "RENT_CHARGE", "MONTHLY_RENT" -> "Rent Bill"
                "UTILITY_CHARGE", "UTILITY_BILL" -> "Utility Bill"
                "ADJUSTMENT", "CHARGE_ADJUSTMENT" -> "Adjustment / Waiver"
                "ADVANCE_APPLY", "ADVANCE_ADJUSTMENT" -> "Advance Applied"
                "DEPOSIT_RECEIVE" -> "Deposit Received"
                "DEPOSIT_DEDUCT" -> "Deposit Deducted"
                "DEPOSIT_REFUND" -> "Deposit Refunded"
                "DEPOSIT_APPLY" -> "Deposit Applied"
                "EXPENSE" -> "Expense"
                "REVERSAL" -> "Reversal"
                else -> key.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
            }
        } else {
            when (key) {
                "PAYMENT" -> "ভাড়া আদায়"
                "CHARGE", "RENT_CHARGE", "MONTHLY_RENT" -> "ভাড়া বিল"
                "UTILITY_CHARGE", "UTILITY_BILL" -> "ইউটিলিটি বিল"
                "ADJUSTMENT", "CHARGE_ADJUSTMENT" -> "ডিসকাউন্ট / মওকুফ"
                "ADVANCE_APPLY", "ADVANCE_ADJUSTMENT" -> "অগ্রিম সমন্বয়"
                "DEPOSIT_RECEIVE" -> "জামানত গ্রহণ"
                "DEPOSIT_DEDUCT" -> "জামানত কর্তন"
                "DEPOSIT_REFUND" -> "জামানত ফেরত"
                "DEPOSIT_APPLY" -> "বকেয়ায় জামানত"
                "EXPENSE" -> "খরচ"
                "REVERSAL" -> "সংশোধনী (রিভার্স)"
                else -> key.replace("_", " ")
            }
        }
    }

    @Composable
    fun chargeStatusLabel(status: ChargeStatus): String = when (status) {
        ChargeStatus.UNPAID -> stringResource(R.string.status_unpaid)
        ChargeStatus.PARTIAL -> stringResource(R.string.status_partial)
        ChargeStatus.PAID -> stringResource(R.string.status_paid)
        ChargeStatus.WAIVED -> stringResource(R.string.status_waived)
        ChargeStatus.REVERSED -> stringResource(R.string.status_reversed)
    }

    fun chargeStatusLabel(status: ChargeStatus, isBengali: Boolean): String = if (!isBengali) {
        status.name
    } else when (status) {
        ChargeStatus.UNPAID -> "অপরিশোধিত"
        ChargeStatus.PARTIAL -> "আংশিক"
        ChargeStatus.PAID -> "পরিশোধিত"
        ChargeStatus.WAIVED -> "মওকুফ"
        ChargeStatus.REVERSED -> "রিভার্সকৃত"
    }

    @Composable
    fun unitStatusLabel(status: UnitStatus): String = when (status) {
        UnitStatus.VACANT -> stringResource(R.string.status_vacant)
        UnitStatus.OCCUPIED -> stringResource(R.string.status_occupied)
        UnitStatus.MAINTENANCE -> stringResource(R.string.status_maintenance)
        UnitStatus.ARCHIVED -> stringResource(R.string.archive_action)
    }

    fun unitStatusLabel(status: UnitStatus, isBengali: Boolean): String = if (!isBengali) {
        status.name
    } else when (status) {
        UnitStatus.VACANT -> "খালি"
        UnitStatus.OCCUPIED -> "ভাড়া দেওয়া"
        UnitStatus.MAINTENANCE -> "মেরামতাধীন"
        UnitStatus.ARCHIVED -> "আর্কাইভ"
    }

    @Composable
    fun tenancyStatusLabel(status: TenancyStatus): String = when (status) {
        TenancyStatus.ACTIVE -> stringResource(R.string.status_active)
        TenancyStatus.FUTURE -> stringResource(R.string.status_active)
        TenancyStatus.ENDED -> stringResource(R.string.status_ended)
        TenancyStatus.TERMINATED -> stringResource(R.string.status_terminated)
    }

    @Composable
    fun expenseStatusLabel(status: ExpenseStatus): String = when (status) {
        ExpenseStatus.DRAFT -> stringResource(R.string.status_draft)
        ExpenseStatus.POSTED -> stringResource(R.string.status_posted)
        ExpenseStatus.REVERSED -> stringResource(R.string.status_reversed)
    }

    @Composable
    fun chargeTypeLabel(type: ChargeType): String = when (type) {
        ChargeType.RENT -> stringResource(R.string.charge_rent)
        ChargeType.ELECTRICITY -> localizedUtilityName("Electricity", true).takeIf { isCurrentLocaleBengali() } ?: "Electricity"
        ChargeType.GAS -> if (isCurrentLocaleBengali()) "গ্যাস" else "Gas"
        ChargeType.WATER -> if (isCurrentLocaleBengali()) "পানি" else "Water"
        ChargeType.INTERNET -> if (isCurrentLocaleBengali()) "ইন্টারনেট" else "Internet"
        ChargeType.SERVICE_CHARGE -> stringResource(R.string.charge_service)
        ChargeType.CLEANING -> if (isCurrentLocaleBengali()) "পরিচ্ছন্নতা চার্জ" else "Cleaning"
        ChargeType.OTHER -> stringResource(R.string.charge_other)
    }

    fun chargeTypeLabel(type: ChargeType, isBengali: Boolean): String = if (!isBengali) {
        when (type) {
            ChargeType.RENT -> "Rent"
            ChargeType.ELECTRICITY -> "Electricity"
            ChargeType.GAS -> "Gas"
            ChargeType.WATER -> "Water"
            ChargeType.INTERNET -> "Internet"
            ChargeType.SERVICE_CHARGE -> "Service Charge"
            ChargeType.CLEANING -> "Cleaning"
            ChargeType.OTHER -> "Other"
        }
    } else {
        when (type) {
            ChargeType.RENT -> "ভাড়া"
            ChargeType.ELECTRICITY -> "বিদ্যুৎ বিল"
            ChargeType.GAS -> "গ্যাস বিল"
            ChargeType.WATER -> "পানি বিল"
            ChargeType.INTERNET -> "ইন্টারনেট বিল"
            ChargeType.SERVICE_CHARGE -> "সার্ভিস চার্জ"
            ChargeType.CLEANING -> "পরিচ্ছন্নতা চার্জ"
            ChargeType.OTHER -> "অন্যান্য"
        }
    }

    @Composable
    fun depositTxLabel(type: DepositTxType): String = when (type) {
        DepositTxType.RECEIVE, DepositTxType.ADDITIONAL -> stringResource(R.string.deposit_tx_received)
        DepositTxType.DEDUCT -> stringResource(R.string.deposit_tx_deducted)
        DepositTxType.PARTIAL_REFUND, DepositTxType.FULL_REFUND -> stringResource(R.string.deposit_tx_refunded)
        DepositTxType.APPLY_TO_DUE -> stringResource(R.string.deposit_tx_applied)
        DepositTxType.REVERSAL -> stringResource(R.string.status_reversal)
    }

    fun depositTxLabel(type: DepositTxType, isBengali: Boolean): String = if (!isBengali) {
        type.name.replace("_", " ")
    } else when (type) {
        DepositTxType.RECEIVE, DepositTxType.ADDITIONAL -> "গ্রহণকৃত"
        DepositTxType.DEDUCT -> "কর্তনকৃত"
        DepositTxType.PARTIAL_REFUND, DepositTxType.FULL_REFUND -> "ফেরতকৃত"
        DepositTxType.APPLY_TO_DUE -> "বকেয়ায় সমন্বয়"
        DepositTxType.REVERSAL -> "রিভার্সাল"
    }

    fun voucherStatusLabel(rawStatus: String, isBengali: Boolean): String {
        if (!isBengali) return rawStatus
        return when (rawStatus.uppercase()) {
            "POSTED" -> "পোস্টকৃত"
            "REVERSED" -> "বাতিলকৃত"
            "REVERSAL" -> "সংশোধনী"
            "DRAFT" -> "খসড়া"
            "UNPAID" -> "অপরিশোধিত"
            "PARTIAL" -> "আংশিক"
            "PAID" -> "পরিশোধিত"
            "WAIVED" -> "মওকুফ"
            else -> rawStatus
        }
    }

    fun customerVoucherStatusLabel(rawStatus: String, kind: VoucherKind, isBengali: Boolean): String {
        return when (rawStatus.uppercase()) {
            "POSTED" -> when (kind) {
                VoucherKind.PAYMENT_RECEIPT -> if (isBengali) "পরিশোধিত" else "Paid"
                else -> if (isBengali) "নিশ্চিত" else "Confirmed"
            }
            "REVERSED", "REVERSAL" -> if (isBengali) "বাতিল" else "Cancelled"
            "DRAFT" -> if (isBengali) "খসড়া" else "Draft"
            "UNPAID" -> if (isBengali) "অপরিশোধিত" else "Unpaid"
            "PARTIAL" -> if (isBengali) "আংশিক" else "Partial"
            "PAID" -> if (isBengali) "পরিশোধিত" else "Paid"
            "WAIVED" -> if (isBengali) "মওকুফ" else "Waived"
            else -> rawStatus
        }
    }

    @Composable
    fun reminderTypeLabel(type: ReminderType): String = when (type) {
        ReminderType.MONTHLY_RENT -> stringResource(R.string.reminder_rent_due)
        ReminderType.DUE -> stringResource(R.string.reminder_overdue)
        ReminderType.PAYMENT -> stringResource(R.string.filter_payments)
        ReminderType.AGREEMENT_EXPIRY -> stringResource(R.string.reminder_lease_expiry)
        ReminderType.UTILITY_BILL -> stringResource(R.string.reminder_billing_pending)
    }

    @Composable
    fun accountTypeLabel(type: AccountType): String = when (type) {
        AccountType.ASSET -> stringResource(R.string.acct_asset)
        AccountType.LIABILITY -> stringResource(R.string.acct_liability)
        AccountType.INCOME -> stringResource(R.string.acct_income)
        AccountType.EXPENSE -> stringResource(R.string.acct_expense)
    }

    fun accountTypeLabel(type: AccountType, isBengali: Boolean): String = if (!isBengali) {
        type.name
    } else when (type) {
        AccountType.ASSET -> "সম্পদ"
        AccountType.LIABILITY -> "দায়"
        AccountType.INCOME -> "আয়"
        AccountType.EXPENSE -> "ব্যয়"
    }

    @Composable
    fun normalBalanceLabel(nb: NormalBalance): String = when (nb) {
        NormalBalance.DEBIT -> stringResource(R.string.normal_debit)
        NormalBalance.CREDIT -> stringResource(R.string.normal_credit)
    }

    @Composable
    fun themeModeLabel(mode: ThemeMode): String = when (mode) {
        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
        ThemeMode.DARK -> stringResource(R.string.theme_dark)
    }

    @Composable
    fun appThemeLabel(theme: AppTheme): String = when (theme) {
        AppTheme.BURGUNDY -> stringResource(R.string.color_theme_burgundy)
        AppTheme.EMERALD -> stringResource(R.string.color_theme_emerald)
        AppTheme.CLASSIC_IOS -> stringResource(R.string.color_theme_classic_ios)
    }

    @Composable
    fun propertyTypeLabel(rawType: String): String = when (rawType.trim().lowercase()) {
        "residential" -> stringResource(R.string.prop_type_residential)
        "commercial" -> stringResource(R.string.prop_type_commercial)
        "mixed" -> stringResource(R.string.prop_type_mixed)
        "apartment" -> stringResource(R.string.prop_type_apartment)
        else -> rawType
    }

    fun paymentMethodLabel(codeOrName: String, isBengali: Boolean): String {
        if (!isBengali) {
            return when (codeOrName.uppercase()) {
                "CASH" -> "Cash"
                "BANK" -> "Bank Transfer"
                "BKASH" -> "bKash"
                "NAGAD" -> "Nagad"
                "ROCKET" -> "Rocket"
                "OTHER_MFS" -> "Other MFS"
                else -> codeOrName
            }
        }
        return when (codeOrName.uppercase()) {
            "CASH" -> "নগদ"
            "BANK", "BANK TRANSFER" -> "ব্যাংক ট্রান্সফার"
            "BKASH" -> "বিকাশ"
            "NAGAD" -> "নগদ (MFS)"
            "ROCKET" -> "রকেট"
            "OTHER_MFS", "OTHER MFS" -> "অন্যান্য MFS"
            else -> codeOrName
        }
    }

    fun paymentMethodDisplayName(method: PaymentMethod, isBengali: Boolean): String =
        if (!isBengali) method.displayName else paymentMethodLabel(method.code, true)

    fun accountName(account: Account, isBengali: Boolean): String =
        accountName(account.code, account.name, isBengali)

    fun accountName(code: String, fallbackName: String, isBengali: Boolean): String {
        if (!isBengali) return fallbackName
        return when (code) {
            "1010" -> "হাতে নগদ"
            "1020" -> "ব্যাংক হিসাব"
            "1030" -> "মোবাইল ব্যাংকিং (বিকাশ)"
            "1031" -> "মোবাইল ব্যাংকিং (নগদ)"
            "1032" -> "মোবাইল ব্যাংকিং (রকেট)"
            "1033" -> "অন্যান্য মোবাইল ব্যাংকিং"
            "1100" -> "ভাড়াটিয়া পাওনা"
            "2100" -> "জামানত দায়"
            "2200" -> "ভাড়াটিয়া অগ্রিম দায়"
            "4010" -> "ভাড়া আয়"
            "4020" -> "ইউটিলিটি পুনরুদ্ধার"
            "4030" -> "সার্ভিস চার্জ আয়"
            "4090" -> "অন্যান্য আয়"
            "5010" -> "রক্ষণাবেক্ষণ খরচ"
            "5020" -> "মেরামত খরচ"
            "5030" -> "পরিচ্ছন্নতা খরচ"
            "5040" -> "নিরাপত্তা খরচ"
            "5050" -> "বিদ্যুৎ খরচ"
            "5060" -> "পানি খরচ"
            "5070" -> "প্রপার্টি পরিচালনা খরচ"
            "5090" -> "অন্যান্য খরচ"
            else -> fallbackName
        }
    }

    fun expenseCategoryName(cat: ExpenseCategory, isBengali: Boolean): String =
        expenseCategoryByCodeOrName(cat.code, cat.name, isBengali)

    fun expenseCategoryByCodeOrName(code: String, fallbackName: String, isBengali: Boolean): String {
        if (!isBengali) return fallbackName
        return when (code.uppercase()) {
            "MAINTENANCE" -> "রক্ষণাবেক্ষণ"
            "REPAIR" -> "মেরামত"
            "CLEANING" -> "পরিচ্ছন্নতা"
            "SECURITY" -> "নিরাপত্তা"
            "ELECTRICITY" -> "বিদ্যুৎ"
            "WATER" -> "পানি"
            "MANAGEMENT" -> "প্রপার্টি পরিচালনা"
            "OTHER" -> "অন্যান্য খরচ"
            else -> fallbackName
        }
    }

    fun utilityTypeName(ut: UtilityType, isBengali: Boolean): String =
        localizedUtilityName(ut.name, isBengali)

    fun localizedUtilityName(name: String, isBengali: Boolean): String {
        if (!isBengali) return name
        return when (name.trim().lowercase()) {
            "electricity" -> "বিদ্যুৎ"
            "gas" -> "গ্যাস"
            "water" -> "পানি"
            "internet" -> "ইন্টারনেট"
            "service charge" -> "সার্ভিস চার্জ"
            "cleaning charge" -> "পরিচ্ছন্নতা চার্জ"
            else -> name
        }
    }

    fun localizedUtilityUnit(unitLabel: String, isBengali: Boolean): String {
        if (!isBengali) return unitLabel
        return when (unitLabel.trim().lowercase()) {
            "month" -> "মাস"
            "unit" -> "ইউনিট"
            "kwh" -> "কি.ও.ঘ"
            else -> unitLabel
        }
    }

    @Composable
    fun isCurrentLocaleBengali(): Boolean =
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "bn"
}
