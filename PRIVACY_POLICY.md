# Privacy Policy — RentLedger (রেন্টলেজার)

**Effective Date:** December 29, 2026  
**Application:** RentLedger (`com.tufaful.rentledger`)  
**Developer:** Tufaful Ambia  
**Contact Email:** [tufaful.inbox@gmail.com](mailto:tufaful.inbox@gmail.com)  
**Repository:** [https://github.com/tufaful/RentLedger](https://github.com/tufaful/RentLedger)

> 🌐 **বাংলা সংস্করণ নিচে দেওয়া হয়েছে ([বাংলায় পড়ুন](#-গোপনীয়তা-নীতি--রেন্টলেজার-rentledger))**

---

## English

### 1. Summary
RentLedger is a **100% offline-first** rental property management and accounting application for Android. We do **not** collect, transmit, sell, rent, or share your personal or financial data with any server or third party.

### 2. Data Storage (Device-Only)
All records you create—including owner/landlord profile details, properties, units, tenants, leases, bills, meter readings, payments, security deposits, expenses, attachments, and receipt PDFs—are stored **exclusively inside your device's private app storage** (`rentledger.db`, `rentledger_settings` DataStore, and private `attachments/` and `receipts/` directories).

- **No Internet Access:** RentLedger does **not** request the `INTERNET` permission and cannot communicate with external servers.
- **No Accounts or Cloud Sync:** There is no sign-up, login, cloud database, or remote backup service.
- **No Ads or Tracking:** The app contains no advertisements, analytics SDKs, crash-reporting trackers, or behavioral profiling tools.
- **System Auto-Backup Disabled:** Android automatic cloud backup and device-to-device transfer are explicitly disabled (`android:allowBackup="false"`) so sensitive financial records are not copied automatically.

### 3. Permissions Used
RentLedger follows strict permission minimization and only requests:
- **`POST_NOTIFICATIONS` (Optional, runtime):** Used solely to display local offline reminders for upcoming rent due dates and lease expirations scheduled on your device via Android WorkManager.
- **`USE_BIOMETRIC` (Optional):** Used solely for local fingerprint/biometric unlocking when you choose to enable App Lock. Biometric data is processed exclusively by Android's secure hardware/OS and is never accessed or stored by RentLedger.

For selecting receipt or profile photos and exporting/restoring backups, RentLedger uses Android's zero-permission **Photo Picker** and **Storage Access Framework (SAF)**—it never requests broad storage or media library permissions.

### 4. Backups, Encryption & User-Initiated Sharing
- Encrypted backup files (`.rledger`) are created locally using **AES-256-GCM** encryption with `PBKDF2WithHmacSHA256` (120,000 iterations) key derivation from a password you choose, verified with SHA-256 checksums.
- Data only leaves your device when **you explicitly choose** to save or share a receipt, report (`PDF`, `CSV`, `XLSX`, text), or `.rledger` backup file via another app or storage location. Shared files are served through a strictly scoped Android `FileProvider` limited to the app's `exports/`, `attachments/`, and `receipts/` folders.
- Because no copies are stored on any server, losing your backup password or uninstalling the app without an exported `.rledger` backup will result in permanent data loss.

### 5. Local Security, Retention & Deletion
- Optional App Lock stores only a salted `PBKDF2WithHmacSHA256` PIN hash (never the plain-text PIN), protected with Android Keystore AES-GCM where supported.
- The local activity/audit log automatically retains at most **7 days or 100 entries** (whichever limit is reached first).
- You can permanently erase all local data at any time via **More → Settings → Clear All Data**, or by clearing app storage / uninstalling RentLedger from your device.

### 6. Children's Privacy
RentLedger is a general business and property bookkeeping utility intended for landlords and property managers (adults). It is not directed at children under 13 and does not knowingly collect data from anyone.

### 7. Changes to This Policy
If future versions of RentLedger introduce any change to data practices, this Privacy Policy will be updated with a revised effective date.

### 8. Contact Us
For privacy questions or security concerns, contact **tufaful.inbox@gmail.com** or open an advisory on [tufaful/RentLedger](https://github.com/tufaful/RentLedger/security).

---

## বাংলা

### গোপনীয়তা নীতি — রেন্টলেজার (RentLedger)

**কার্যকর তারিখ:** ২৯ ডিসেম্বর ২০২৬  
**অ্যাপ্লিকেশন:** RentLedger (`com.tufaful.rentledger`)  
**নির্মাতা:** Tufaful Ambia  
**যোগাযোগের ইমেইল:** [tufaful.inbox@gmail.com](mailto:tufaful.inbox@gmail.com)

### ১. সংক্ষিপ্ত সারসংক্ষেপ
RentLedger একটি **১০০% অফলাইন** ভাড়া ব্যবস্থাপনা ও হিসাবরক্ষণ অ্যান্ড্রয়েড অ্যাপ। আমরা আপনার কোনো ব্যক্তিগত বা আর্থিক তথ্য সংগ্রহ, সার্ভারে প্রেরণ, বিক্রি বা কোনো তৃতীয় পক্ষের সাথে শেয়ার করি **না**।

### ২. ডেটা সংরক্ষণ (শুধু আপনার ফোনে)
আপনি যেসব তথ্য তৈরি করেন—মালিকের প্রোফাইল, প্রপার্টি, ইউনিট, ভাড়াটিয়া, চুক্তি, বিল, মিটার রিডিং, পেমেন্ট, সিকিউরিটি ডিপোজিট, খরচ, সংযুক্ত ছবি ও রসিদ PDF—সবকিছু **শুধু আপনার ডিভাইসের প্রাইভেট স্টোরেজে** সংরক্ষিত থাকে।

- **কোনো ইন্টারনেট অ্যাক্সেস নেই:** অ্যাপটিতে `INTERNET` পারমিশন নেই; এটি কোনো বাহ্যিক সার্ভারের সাথে যোগাযোগ করে না।
- **কোনো অ্যাকাউন্ট বা ক্লাউড নেই:** সাইন-আপ, লগইন বা ক্লাউড সিঙ্ক নেই।
- **কোনো বিজ্ঞাপন বা ট্র্যাকিং নেই:** অ্যাপে কোনো বিজ্ঞাপন, অ্যানালিটিক্স বা ট্র্যাকিং SDK নেই।
- **অটো-ব্যাকআপ বন্ধ:** আপনার আর্থিক তথ্য স্বয়ংক্রিয়ভাবে ক্লাউডে কপি না হওয়ার জন্য Android Auto-Backup বন্ধ রাখা হয়েছে (`android:allowBackup="false"`)।

### ৩. ব্যবহৃত পারমিশনসমূহ
- **`POST_NOTIFICATIONS` (ঐচ্ছিক):** শুধু আপনার ফোনেই ভাড়ার তারিখ ও চুক্তির মেয়াদের অফলাইন রিমাইন্ডার দেখানোর জন্য ব্যবহৃত হয়।
- **`USE_BIOMETRIC` (ঐচ্ছিক):** শুধু অ্যাপ লক চালু করলে ফিঙ্গারপ্রিন্ট/বায়োমেট্রিক দিয়ে আনলক করার জন্য ব্যবহৃত হয়। বায়োমেট্রিক তথ্য Android সিস্টেম নিজেই প্রক্রিয়া করে; অ্যাপ তা কখনো দেখতে বা সংরক্ষণ করতে পারে না।

ছবি বা ব্যাকআপ ফাইল নির্বাচনের জন্য Android-এর পারমিশন-মুক্ত **Photo Picker** ও **Storage Access Framework (SAF)** ব্যবহার করা হয়।

### ৪. ব্যাকআপ, এনক্রিপশন ও শেয়ারিং
- `.rledger` ব্যাকআপ ফাইলগুলো আপনার দেওয়া পাসওয়ার্ড দিয়ে **AES-256-GCM** এনক্রিপশনে লোকালি তৈরি হয়।
- আপনি নিজে যখন কোনো ভাউচার/রসিদ, রিপোর্ট (`PDF`, `CSV`, `XLSX`, টেক্সট) বা `.rledger` ব্যাকআপ ফাইল শেয়ার বা সেভ করেন, কেবল তখনই সেটি আপনার ফোনের বাইরে যায়।
- কোনো সার্ভারে কপি থাকে না বলে **ব্যাকআপ পাসওয়ার্ড হারালে বা ব্যাকআপ ছাড়া অ্যাপ আনইনস্টল করলে ডেটা পুনরুদ্ধার করা সম্ভব নয়।**

### ৫. ডেটা সংরক্ষণ মেয়াদ ও মুছে ফেলা
- লোকাল অডিট লগ সর্বোচ্চ **৭ দিন অথবা ১০০টি এন্ট্রি** সংরক্ষণ করে।
- যেকোনো সময় **আরও → সেটিংস → সব ডেটা মুছুন** ব্যবহার করে অথবা অ্যাপ আনইনস্টল করে আপনার সব ডেটা স্থায়ীভাবে মুছে ফেলতে পারবেন।

### ৬. শিশুদের গোপনীয়তা
RentLedger মূলত বাড়িওয়ালা ও প্রপার্টি ম্যানেজারদের (প্রাপ্তবয়স্কদের) জন্য তৈরি একটি হিসাবরক্ষণ অ্যাপ; এটি ১৩ বছরের কম বয়সী শিশুদের জন্য নয়।

### ৭. যোগাযোগ
গোপনীয়তা বা নিরাপত্তা সংক্রান্ত যেকোনো প্রশ্নে ইমেইল করুন: **tufaful.inbox@gmail.com**
