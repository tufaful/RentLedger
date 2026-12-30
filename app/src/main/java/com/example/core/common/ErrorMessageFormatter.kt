package com.example.core.common

/**
 * Translates repository/domain validation messages into user-friendly, localized copy
 * and ensures Bengali numeral consistency without exposing raw internal values.
 */
object ErrorMessageFormatter {

    fun format(
        raw: String?,
        isBengali: Boolean,
        bengaliNumerals: Boolean = isBengali
    ): String {
        val message = raw?.trim().orEmpty()
        if (message.isEmpty()) {
            return if (isBengali) "একটি ত্রুটি ঘটেছে। আবার চেষ্টা করুন।" else "Something went wrong. Please try again."
        }
        if (!isBengali) {
            return LocalizationHelper.toDisplayDigits(message, bengaliNumerals)
        }

        // Exact matches for common validation/domain errors
        val exactBn = when (message) {
            "Owner name is required" -> "মালিকের নাম লিখুন।"
            "Property name is required" -> "প্রপার্টির নাম লিখুন।"
            "Property address is required" -> "প্রপার্টির ঠিকানা লিখুন।"
            "End active tenancies before archiving this property" ->
                "এই প্রপার্টি আর্কাইভ করার আগে চালু ভাড়া চুক্তিগুলো শেষ করুন।"
            "Unit number is required" -> "ইউনিট নম্বর লিখুন।"
            "Default rent cannot be negative" -> "ডিফল্ট ভাড়া ঋণাত্মক হতে পারবে না।"
            "End the active tenancy before changing unit status from Occupied" ->
                "ইউনিটের অবস্থা পরিবর্তন করার আগে চালু ভাড়া চুক্তিটি শেষ করুন।"
            "Unit not found" -> "ইউনিটটি পাওয়া যায়নি।"
            "End the active tenancy before archiving this unit" ->
                "এই ইউনিট আর্কাইভ করার আগে চালু ভাড়া চুক্তিটি শেষ করুন।"
            "Tenant full name is required" -> "ভাড়াটিয়ার পূর্ণ নাম লিখুন।"
            "Mobile number is required" -> "মোবাইল নম্বর লিখুন।"
            "Tenant not found" -> "ভাড়াটিয়াকে পাওয়া যায়নি।"
            "Monthly rent must be positive" -> "মাসিক ভাড়া শূন্যের বেশি হতে হবে।"
            "New monthly rent must be positive" -> "নতুন মাসিক ভাড়া শূন্যের বেশি হতে হবে।"
            "Security deposit cannot be negative" -> "সিকিউরিটি ডিপোজিট ঋণাত্মক হতে পারবে না।"
            "Due day must be between 1 and 28" -> "বকেয়া দিন ১ থেকে ২৮-এর মধ্যে হতে হবে।"
            "Cannot assign tenancy to an archived unit" -> "আর্কাইভ করা ইউনিটে ভাড়াটিয়া যুক্ত করা যাবে না।"
            "Tenancy not found" -> "ভাড়া চুক্তিটি পাওয়া যায়নি।"
            "Cannot change rent on an ended/terminated tenancy" -> "সমাপ্ত চুক্তির ভাড়া পরিবর্তন করা যাবে না।"
            "Utility name is required" -> "ইউটিলিটির নাম লিখুন।"
            "Rate cannot be negative" -> "রেট ঋণাত্মক হতে পারবে না।"
            "Utility rate must be positive" -> "ইউটিলিটি রেট শূন্যের বেশি হতে হবে।"
            "Utility meter not found" -> "ইউটিলিটি মিটারটি পাওয়া যায়নি।"
            "Utility type not found" -> "ইউটিলিটির ধরন পাওয়া যায়নি।"
            "No active tenancy for unit to bill utility reading" ->
                "এই ইউনিটে বিল করার মতো কোনো চালু ভাড়া চুক্তি নেই।"
            "Charge amount must be positive" -> "চার্জের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Manual charges can only be added to active tenancies" ->
                "শুধুমাত্র চালু ভাড়া চুক্তিতে ম্যানুয়াল চার্জ যোগ করা যাবে।"
            "Adjustment amount must be positive" -> "ছাড়/মওকুফের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Charge not found" -> "বিল/চার্জটি পাওয়া যায়নি।"
            "Charge is already reversed" -> "এই চার্জটি আগেই বাতিল (রিভার্স) করা হয়েছে।"
            "Cannot reverse a charge with payments applied. Reverse the payment/advance first." ->
                "এই বিলে পেমেন্ট সমন্বয় করা আছে। আগে সংশ্লিষ্ট পেমেন্ট/অগ্রিম রিভার্স করুন।"
            "Cannot reverse a charge that already has a discount/waiver adjustment." ->
                "এই বিলে ছাড়/মওকুফ সমন্বয় করা থাকায় এটি রিভার্স করা যাবে না।"
            "Payment amount must be positive" -> "পেমেন্টের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Advance application amount must be positive" -> "অগ্রিম সমন্বয়ের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Advance adjustment amount must be positive" -> "অগ্রিম সমন্বয়ের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Payment not found" -> "পেমেন্টটি পাওয়া যায়নি।"
            "Advance application entry not found" -> "অগ্রিম সমন্বয়ের তথ্য পাওয়া যায়নি।"
            "This advance application cannot be reversed" -> "এই অগ্রিম সমন্বয়টি রিভার্স করা যাবে না।"
            "Original charge not found for this advance application" ->
                "এই অগ্রিম সমন্বয়ের মূল বিলটি পাওয়া যায়নি।"
            "Deposit amount must be positive" -> "জামানতের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Amount must be positive" -> "পরিমাণ শূন্যের বেশি হতে হবে।"
            "Deduction amount must be positive" -> "কর্তনের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Refund amount must be positive" -> "ফেরতের পরিমাণ শূন্যের বেশি হতে হবে।"
            "No held deposit balance available to refund" -> "ফেরত দেওয়ার মতো কোনো জমাকৃত জামানত নেই।"
            "Expense title is required" -> "খরচের শিরোনাম লিখুন।"
            "Expense amount must be positive" -> "খরচের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Expense not found" -> "খরচটি পাওয়া যায়নি।"
            "Expense category not found" -> "খরচের ক্যাটাগরি পাওয়া যায়নি।"
            "Only posted expenses can be reversed" -> "শুধুমাত্র পোস্ট করা খরচ রিভার্স করা যাবে।"
            "Cannot reverse payment: tenant advance credit has already been applied to charges." ->
                "এই পেমেন্টটি রিভার্স করা যাবে না: ভাড়াটিয়ার অগ্রিম ক্রেডিট ইতোমধ্যেই অন্য বিলে সমন্বয় করা হয়েছে।"
            "Journal entry must have at least 2 lines" -> "জার্নাল এন্ট্রিতে অন্তত ২টি লাইন থাকতে হবে।"
            "Journal line amounts cannot be negative" -> "জার্নাল এন্ট্রির অঙ্ক ঋণাত্মক হতে পারবে না।"
            "Each journal line must have either a positive debit or positive credit" ->
                "প্রতিটি জার্নাল লাইনে শূন্যের বেশি ডেবিট অথবা ক্রেডিট থাকতে হবে।"
            "Allocated + advance must equal total payment amount" ->
                "বণ্টন ও অগ্রিমের যোগফল মোট পেমেন্টের সমান হতে হবে।"
            "Deposit settlement amount must be positive" -> "জামানত সমন্বয়ের পরিমাণ শূন্যের বেশি হতে হবে।"
            "Backup password must be at least 6 characters" ->
                "ব্যাকআপ পাসওয়ার্ড অন্তত ৬ অক্ষরের হতে হবে।"
            "Database file not found" -> "ডেটাবেস ফাইলটি পাওয়া যায়নি।"
            "Password is required to decrypt backup" ->
                "ব্যাকআপ খোলার জন্য পাসওয়ার্ড লিখুন।"
            "Invalid .rledger backup file header" ->
                "নির্বাচিত ফাইলটি বৈধ .rledger ব্যাকআপ ফাইল নয়।"
            "Corrupted backup metadata" -> "ব্যাকআপ ফাইলের তথ্য ক্ষতিগ্রস্ত হয়েছে।"
            "Backup metadata field exceeds limit" -> "ব্যাকআপ ফাইলের তথ্য সীমা অতিক্রম করেছে।"
            "Incorrect backup password or tampered file" ->
                "ব্যাকআপ পাসওয়ার্ড ভুল অথবা ফাইলটি ক্ষতিগ্রস্ত হয়েছে।"
            "Failed to decrypt backup" -> "ব্যাকআপ ফাইলটি ডিক্রিপ্ট করা যায়নি।"
            "Backup checksum verification failed" ->
                "ব্যাকআপ ফাইলের নিরাপত্তা যাচাই ব্যর্থ হয়েছে।"
            "Backup archive exceeds safe extraction size limit" ->
                "ব্যাকআপ ফাইলের আকার নিরাপদ সীমার চেয়ে বেশি।"
            "Backup archive contains too many entries" ->
                "ব্যাকআপ ফাইলে অতিরিক্ত ফাইল রয়েছে।"
            "Backup archive missing database payload" ->
                "ব্যাকআপ ফাইলে মূল ডেটাবেস পাওয়া যায়নি।"
            "Backup archive missing manifest" ->
                "ব্যাকআপ ফাইলের প্রয়োজনীয় তথ্য (manifest) অনুপস্থিত।"
            "Invalid SQLite database file in backup" ->
                "ব্যাকআপের ভেতরের ডেটাবেস ফাইলটি বৈধ নয়।"
            "SQLite integrity check failed" ->
                "ব্যাকআপ ডেটাবেসের অখণ্ডতা যাচাই ব্যর্থ হয়েছে।"
            "Backup file exceeds maximum supported size" ->
                "ব্যাকআপ ফাইলটি সর্বোচ্চ অনুমোদিত আকারের চেয়ে বড়।"
            "Unable to open destination file for export" ->
                "রপ্তানির জন্য নির্বাচিত ফাইলটি খোলা যায়নি।"
            else -> null
        }
        if (exactBn != null) {
            return LocalizationHelper.toDisplayDigits(exactBn, bengaliNumerals)
        }

        // Pattern matches preserving amounts/dates
        Regex("""^Journal entry is unbalanced: debit=(.+), credit=(.+)$""").find(message)?.let { m ->
            val debit = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val credit = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "জার্নাল এন্ট্রি সমান হয়নি: ডেবিট $debit, ক্রেডিট $credit।"
        }
        Regex("""^Discount/waiver \((.+)\) exceeds unpaid balance \((.+)\)$""").find(message)?.let { m ->
            val req = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val rem = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "ডিসকাউন্ট/মওকুফ ($req) বকেয়া বিলের ($rem) চেয়ে বেশি।"
        }
        Regex("""^Total allocations \((.+)\) exceed payment amount \((.+)\)$""").find(message)?.let { m ->
            val alloc = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val total = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "নির্বাচিত বিলগুলোর যোগফল ($alloc) পেমেন্টের ($total) চেয়ে বেশি।"
        }
        Regex("""^Allocation (.+) exceeds remaining (.+) for charge .+$""").find(message)?.let { m ->
            val req = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val rem = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "বণ্টনের পরিমাণ ($req) বকেয়া বিলের ($rem) চেয়ে বেশি।"
        }
        Regex("""^Insufficient security deposit balance: held=(.+), requested=(.+)$""").find(message)?.let { m ->
            val held = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val req = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "পর্যাপ্ত জামানত নেই। জমা আছে: $held, প্রয়োজন: $req।"
        }
        Regex("""^Insufficient tenant advance balance: available=(.+), requested=(.+)$""").find(message)?.let { m ->
            val avail = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val req = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "পর্যাপ্ত অগ্রিম জমা নেই। আছে: $avail, প্রয়োজন: $req।"
        }
        Regex("""^End date cannot be earlier than start date \((.+)\)$""").find(message)?.let { m ->
            val date = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            return "সমাপ্তির তারিখ শুরুর তারিখের ($date) আগে হতে পারবে না।"
        }
        Regex("""^New rent effective date must be after (.+)$""").find(message)?.let { m ->
            val date = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            return "নতুন ভাড়ার কার্যকর তারিখ $date-এর পরে হতে হবে।"
        }
        Regex("""^Reading for (.+) already exists for this meter$""").find(message)?.let { m ->
            val month = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            return "এই মিটারে $month মাসের রিডিং আগেই যোগ করা হয়েছে।"
        }
        Regex("""^Current reading \((.+)\) cannot be less than previous \((.+)\)$""").find(message)?.let { m ->
            val cur = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val prev = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "বর্তমান রিডিং ($cur) আগের রিডিং ($prev)-এর চেয়ে কম হতে পারবে না।"
        }
        Regex("""^Current reading \((.+)\) cannot exceed next month reading \((.+)\)$""").find(message)?.let { m ->
            val cur = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            val next = LocalizationHelper.toDisplayDigits(m.groupValues[2], bengaliNumerals)
            return "বর্তমান রিডিং ($cur) পরের মাসের রিডিং ($next)-এর চেয়ে বেশি হতে পারবে না।"
        }
        Regex("""^Unsupported backup format version (.+)$""").find(message)?.let { m ->
            val ver = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            return "এই ব্যাকআপ ফরম্যাট ভার্সনটি ($ver) সমর্থিত নয়।"
        }
        Regex("""^Backup was created by a newer database schema \((.+)\)$""").find(message)?.let { m ->
            val ver = LocalizationHelper.toDisplayDigits(m.groupValues[1], bengaliNumerals)
            return "এই ব্যাকআপটি অ্যাপের নতুনতর সংস্করণে (স্কিমা $ver) তৈরি; অনুগ্রহ করে অ্যাপ আপডেট করুন।"
        }
        if (message.startsWith("Unsafe path in backup archive:")) {
            return "ব্যাকআপ ফাইলে অনিরাপদ ফাইল পাথ পাওয়া গেছে; রিস্টোর বাতিল করা হয়েছে।"
        }
        if (message.startsWith("Restore failed and rolled back safely:")) {
            return "রিস্টোর ব্যর্থ হয়েছে, তবে আপনার আগের ডেটা নিরাপদে ফিরিয়ে আনা হয়েছে।"
        }
        if (message.startsWith("Unit ") && message.endsWith(" already has an active tenancy")) {
            return "এই ইউনিটে ইতোমধ্যেই একটি চালু ভাড়া চুক্তি আছে।"
        }
        if (message.contains("is posted and immutable")) {
            return "এই লেনদেনটি পোস্ট করা হয়েছে ও সরাসরি পরিবর্তনযোগ্য নয়; সংশোধনের জন্য রিভার্স করুন।"
        }
        if (message.startsWith("Duplicate payment blocked")) {
            return "একই পেমেন্ট পুনরায় রেকর্ড করা ব্লক করা হয়েছে।"
        }
        if (message.startsWith("Duplicate charge blocked")) {
            return "একই মাসে ডুপ্লিকেট বিল তৈরি করা ব্লক করা হয়েছে।"
        }
        if (message.contains("already reversed")) {
            return "এই এন্ট্রিটি আগেই বাতিল (রিভার্স) করা হয়েছে।"
        }
        if (message.contains("is not open for allocation")) {
            return "নির্বাচিত বিলটি বণ্টনের জন্য খোলা নেই।"
        }

        return LocalizationHelper.toDisplayDigits(message, bengaliNumerals)
    }
}
