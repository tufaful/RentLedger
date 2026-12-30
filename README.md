# RentLedger 🏢📊

[![Latest Release](https://img.shields.io/github/v/release/tufaful/RentLedger?label=Download&color=2e7d32)](https://github.com/tufaful/RentLedger/releases/latest)
[![Platform](https://img.shields.io/badge/Android-7.0%2B-3ddc84.svg?logo=android&logoColor=white)](https://github.com/tufaful/RentLedger/releases/latest)
[![Offline](https://img.shields.io/badge/100%25-Offline%20%26%20Private-blue.svg)](#-privacy--security)
[![Language](https://img.shields.io/badge/Language-English%20%7C%20%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE-teal.svg)](README_BN.md)

**RentLedger** is a complete, 100% offline rental property management and accounting app for Android. Built for landlords, house owners, and property managers who want accurate accounts, instant rent receipts, and financial reports—**with complete privacy, no internet required, and no monthly subscription.**

> 🌐 **বাংলায় পড়ুন:** [README_BN.md](README_BN.md) • 📘 **Step-by-Step User Guide:** [docs/USER_GUIDE.md](docs/USER_GUIDE.md) ([বাংলা নির্দেশিকা](docs/USER_GUIDE_BN.md))

---

## 📥 Download & Install

1. Open the [**Latest Release**](https://github.com/tufaful/RentLedger/releases/latest) page.
2. Under **Assets**, download the signed release APK file (`app-release.apk`).
3. Tap the downloaded APK on your Android phone to install it.  
   *(If Android asks, allow **"Install unknown apps"** for your browser or file manager.)*
4. *(Optional)* Verify the download integrity using the attached `SHA256SUMS.txt` file.

**Requirements:** Android **7.0 (Nougat)** or newer.

> **Updating from an older version:** Simply download and install the newer `app-release.apk` over the existing app—your data stays intact. Still, taking a quick backup before updating is always good practice.

---

## ✨ What You Can Do with RentLedger

### 🏘️ Properties, Units & Tenants
- Manage multiple buildings/properties and individual flats, shops, or offices in one place.
- Instantly see which units are **Vacant** or **Occupied**.
- Store tenant details, tenancy history, and lease start/end dates.
- Update rent amounts with effective dates without affecting past billing history.

### 💡 Monthly Rent & Utility Billing
- Generate monthly rent bills for all active units in one tap—without accidental duplicates.
- Track both **fixed** and **meter-based** utility charges (electricity, gas, water, service charges, etc.).

### 💰 Payments, Advances & Security Deposits
- Pick any tenant via live inline search and record full or partial payments cleanly across multiple unpaid bills.
- Automatically track **tenant advance balances** and apply them to future bills.
- Manage **security deposits** separately as liabilities—record collections, deductions, and refunds accurately.

### 🧾 Instant Interactive Vouchers & Receipts
- Tap any transaction across **Home**, **Payments**, **Expenses**, **Security Deposits**, **Monthly Billing**, or **General Ledger** to open its itemized voucher.
- **Share Text**, **Share PDF**, **Save PDF** to your device, or **Copy Summary** in seconds.

### 🧰 Property Expenses
- Record maintenance, repair, utility, and operational costs as drafts or posted expenses so your true net income is always clear.

### ⚖️ Accurate, Reliable Accounting
- Powered by strict double-entry bookkeeping behind the scenes—every entry stays balanced automatically (`Debit = Credit`).
- Corrections use safe reversals rather than silently deleting history, keeping your books transparent and auditable.

### 📈 15 Ready-to-Share Financial Reports
Generate professional reports anytime and export them as **PDF**, **CSV**, or **Excel (XLSX)**:
- **General Ledger (default first view)**, Cash Book, Trial Balance & Income/Expense Statement
- Monthly & Annual Rent Statements
- Property-wise, Unit-wise & Tenant-wise Statements
- Collection & Outstanding Receivables
- Advance Balances & Security Deposit Liability
- Utility & Expense Reports

### 🔔 Offline Reminders
- Get local reminders for upcoming rent due dates and expiring leases—no cloud notification service needed.

### 🌐 Built for You
- Clean, compact **Dashboard** with month/annual switcher, interactive 6-month chart, and a quick `+` Speed-Dial menu (`Collect`, `Expense`, `Bills`, `Deposits`, `Reports`).
- Full **English** and **Bengali (`বাংলা`)** interface.
- Optional **Bengali numerals (`০১২৩৪৫৬৭৮৯`)**.
- **3 Color Themes** — **Editorial Burgundy**, **Emerald Ledger**, and glossy **Classic iOS** — each with **Light**, **Dark**, and **System** modes.

---

## 🔒 Privacy & Security

- **100% Offline & Private:** Your financial records live exclusively on your phone. RentLedger has **no sign-up, no cloud storage, no ads, and no tracking**.
- **App Lock:** Protect your accounts with a **PIN** (with current-PIN verification and failed-attempt lockout timer) and **Fingerprint / Biometric unlock**.
- **Encrypted Backups:** Export password-protected `.rledger` backup files (AES-256-GCM encryption). Before restoring any backup, RentLedger automatically creates a safety backup of your current data.
- **Activity History:** Built-in audit log keeps track of important changes, security actions, and backups (up to 7 days or 100 entries).

> ⚠️ **Important:** Because RentLedger does not store your data on any online server:
> - **Back up regularly** and save your `.rledger` file somewhere safe (Google Drive, email to yourself, SD card, or computer).
> - **Remember your backup password**—if you lose it, encrypted backups cannot be unlocked or recovered.
> - **Uninstalling the app without a backup will permanently erase your data.**

---

## 🚀 Quick Start Guide

> 📖 **Need a detailed walkthrough?** Read the full [**User Guide & Monthly Workflow**](docs/USER_GUIDE.md).

1. **Launch RentLedger** — Start directly with a clean ledger and set up your owner profile in **Settings**.
2. **Add your property, units, and tenants** with their rent amounts and security deposits.
3. **Run Monthly Billing** to create rent and utility charges.
4. **Record payments and expenses** and share PDF receipts directly with tenants.
5. **Turn on App Lock** and create your **first encrypted backup** from **Settings / Backup**.

---

## ❓ Frequently Asked Questions

**Does RentLedger need an internet connection?**  
No. Everything works completely offline—adding records, generating vouchers, creating reports, reminders, and backups.

**Is my data uploaded anywhere?**  
Never. Data only leaves your device when you choose to share a receipt, export a report, or save a backup file.

**How do I move my data to a new phone?**  
Create an encrypted backup (`.rledger`) on your old phone, copy it to your new phone, install RentLedger, and restore it from **Backup & Restore**.

**Is it free to use?**  
Yes, RentLedger is open-source and free under the Apache License 2.0.

---

## 💬 Support & Feedback

Found a bug or have a feature suggestion?  
- Report an issue: [GitHub Issues](https://github.com/tufaful/RentLedger/issues)
- Contact developer: [tufaful.inbox@gmail.com](mailto:tufaful.inbox@gmail.com)
- Review release history: [Changelog](CHANGELOG.md)
- Privacy policy: [PRIVACY_POLICY.md](PRIVACY_POLICY.md)
- Security policy: [SECURITY.md](SECURITY.md)
- Play Store release guide (বাংলা): [docs/PLAY_STORE_RELEASE_GUIDE_BN.md](docs/PLAY_STORE_RELEASE_GUIDE_BN.md)

---

## 📜 License

Licensed under the **Apache License 2.0**. See [LICENSE](LICENSE) for details.

Developed with ❤️ by **Tufaful Ambia** ([GitHub](https://github.com/tufaful/RentLedger)).
