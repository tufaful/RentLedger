# Google Play Store-এ RentLedger পাবলিশ করার সম্পূর্ণ স্টেপ-বাই-স্টেপ গাইড

> **অ্যাপ:** RentLedger (`com.tufaful.rentledger`)  
> **বর্তমান ভার্সন:** `1.7.4` (`versionCode = 174`)  
> **সাপোর্ট ও প্রাইভেসি ইমেইল:** `tufaful.inbox@gmail.com`  
> **রিপোজিটরি:** `https://github.com/tufaful/RentLedger`

এই গাইডটি শুরু থেকে শেষ পর্যন্ত অনুসরণ করলে Google Play Store-এ অ্যাপ পাবলিশ করার কোনো ধাপ বাদ পড়বে না।

---

## ধাপ ০: রিপোজিটরিতে যা ইতোমধ্যে প্রস্তুত করে দেওয়া হয়েছে

- `targetSdk = 36`, `compileSdk = 36.1`, `minSdk = 24`
- ইউনিক প্যাকেজ আইডি: `com.tufaful.rentledger` ও পরিচ্ছন্ন অ্যাপ নাম (`RentLedger` / `রেন্টলেজার`, ৩০ অক্ষরের নিচে)
- ন্যূনতম ও প্লে-পলিসি নিরাপদ পারমিশন: শুধু `POST_NOTIFICATIONS` এবং `USE_BIOMETRIC` (কোনো `INTERNET`, স্টোরেজ বা মিডিয়া পারমিশন নেই)
- `android:allowBackup="false"`, `data_extraction_rules.xml`, `backup_rules.xml` ও সীমিত `file_paths.xml` (`exports/`, `attachments/`, `receipts/`)
- R8/ProGuard মিনিফিকেশন ও রিসোর্স শ্রিঙ্কিং (`isMinifyEnabled = true`, `isShrinkResources = true`) এবং `proguard-rules.pro` — আনসাইনড R8 রিলিজ বিল্ড (`:app:minifyReleaseWithR8`) সফলভাবে পাস করেছে
- কাস্টম adaptive লঞ্চার আইকন (`ic_launcher`, `ic_launcher_round`)
- সব ডেমো ডেটা, অপ্রয়োজনীয় লগ ও অ্যাবাউটের ভার্সন লেখা বাদ দেওয়া হয়েছে
- অডিট লগ রিটেনশন: সর্বোচ্চ ৭ দিন বা ১০০টি এন্ট্রি
- দ্বিভাষিক প্রাইভেসি পলিসি ফাইল তৈরি: [PRIVACY_POLICY.md](../PRIVACY_POLICY.md) ও হোস্ট করার উপযোগী ওয়েব পেজ: [docs/privacy-policy.html](privacy-policy.html)
- README ও User Guide থেকে পুরোনো ডেমো ডেটার নির্দেশনা আপডেট করা হয়েছে

> **নোট (`google-services` প্লাগইন):** `app/build.gradle.kts`-এ `google-services` প্লাগইন থাকলেও Firebase ডিপেন্ডেন্সি বন্ধ আছে এবং `MissingGoogleServicesStrategy.WARN` সেট করা আছে। এতে বিল্ডে শুধু একটি সাধারণ ওয়ার্নিং আসে—অ্যাপ বা প্লে রিভিউতে কোনো সমস্যা হয় না।

---

## ধাপ ১: আপলোড কি-স্টোর (`my-upload-key.jks`) তৈরি ও ব্যাকআপ

> **অতি জরুরি:** কি-স্টোর ফাইলটি (`my-upload-key.jks`) এবং এর পাসওয়ার্ড **কখনো GitHub-এ কমিট করবেন না** এবং **কখনো হারাবেন না**। নিরাপদ ২টি জায়গায় (যেমন: পাসওয়ার্ড ম্যানেজার + অফলাইন ব্যাকআপ ড্রাইভ) সংরক্ষণ করুন।

কম্পিউটারের টার্মিনালে (JDK ইনস্টল থাকা অবস্থায়) চালান:

```bash
keytool -genkey -v \
  -keystore my-upload-key.jks \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias upload
```

- Alias অবশ্যই **`upload`** রাখবেন (কারণ `app/build.gradle.kts`-এ `keyAlias = "upload"` সেট করা আছে)।
- শক্ত `STORE_PASSWORD` এবং `KEY_PASSWORD` ব্যবহার করুন এবং সংরক্ষণ করুন।

*(ঐচ্ছিক, কিন্তু Google Play App Signing-এ রিকভারি নিরাপদ রাখতে উপযোগী:)* Base64 করে GitHub Secrets-এ রাখার জন্য:

```bash
# Linux / macOS
base64 -w 0 my-upload-key.jks > key_base64.txt

# macOS (যদি -w সাপোর্ট না করে)
base64 -i my-upload-key.jks | tr -d '\n' > key_base64.txt
```

`key_base64.txt`-এর লেখা কপি করার পর সাথে সাথে ফাইলটি ডিলিট করে দিন।

---

## ধাপ ২: সাইনড রিলিজ App Bundle (`.aab`) ও APK তৈরি

Google Play Store-এ আপলোডের জন্য **`.aab` (Android App Bundle)** ফাইল প্রয়োজন। দুটি পদ্ধতির যেকোনো একটি ব্যবহার করুন:

### পদ্ধতি ক: GitHub Actions দিয়ে অটোমেটিক রিলিজ (রেকমেন্ডেড)
রিপোজিটরিতে আগে থেকেই `.github/workflows/android-release.yml` তৈরি আছে।

1. GitHub রিপোজিটরি → **Settings → Secrets and variables → Actions → New repository secret**-এ এই ৩টি Secret যোগ করুন:
   - `KEYSTORE_BASE64`: ধাপ ১-এ তৈরি Base64 স্ট্রিং
   - `STORE_PASSWORD`: কি-স্টোরের পাসওয়ার্ড
   - `KEY_PASSWORD`: কী-এর পাসওয়ার্ড
2. কোড পুশ করার পর ট্যাগ পুশ করুন অথবা **Actions → Android Release → Run workflow** চালান:
   ```bash
   git tag v1.7.4
   git push origin v1.7.4
   ```
3. বিল্ড শেষ হলে GitHub **Releases** পেজ থেকে এই ফাইলগুলো ডাউনলোড করুন:
   - `app-release.aab` (Google Play Console-এ আপলোডের জন্য)
   - `app-release.apk` (নিজের আসল ফোনে টেস্ট করার জন্য)
   - `SHA256SUMS.txt` (ফাইলের অখণ্ডতা যাচাইয়ের জন্য)

### পদ্ধতি খ: নিজের কম্পিউটারে Android Studio / টার্মিনাল দিয়ে
1. `my-upload-key.jks` ফাইলটি প্রজেক্ট রুট ফোল্ডারে রাখুন (অথবা `KEYSTORE_PATH` সেট করুন)।
2. টার্মিনালে চালান:
   ```bash
   export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
   export STORE_PASSWORD="আপনার_স্টোর_পাসওয়ার্ড"
   export KEY_PASSWORD="আপনার_কী_পাসওয়ার্ড"
   ./gradlew :app:assembleRelease :app:bundleRelease
   ```
3. ফাইল পাবেন এখানে:
   - AAB: `app/build/outputs/bundle/release/app-release.aab`
   - APK: `app/build/outputs/apk/release/app-release.apk`
   - R8 Mapping ফাইল (ক্র্যাশ ডিবাগের জন্য রেখে দিন): `app/build/outputs/mapping/release/mapping.txt`

---

## ধাপ ৩: মিনিফাইড (R8) রিলিজ APK আসল ফোনে QA টেস্ট চেকলিস্ট

ডিবাগ বিল্ডে কাজ করলেও R8 চালানো **রিলিজ বিল্ড** (`app-release.apk`) একটি আসল Android ফোনে ইনস্টল করে নিচের প্রতিটি জিনিস যাচাই করুন:

- [ ] প্রথমবার অ্যাপ খোলার পর কোনো ডেমো ডেটা ছাড়াই একদম খালি ড্যাশবোর্ড দেখায়
- [ ] প্রপার্টি ও ইউনিট যোগ, এডিট, ছবি সংযুক্তি (Photo Picker) ও আর্কাইভ কাজ করে
- [ ] ভাড়াটিয়া যোগ, ইউনিটে অ্যাসাইন, ভাড়া রিভিশন এবং চুক্তি সমাপ্তি (End Tenancy) সতর্কতাসহ কাজ করে
- [ ] মাসিক ভাড়া বিল তৈরি (একই মাসে দুবার চাপলে ডুপ্লিকেট হয় না) এবং ফিক্সড/মিটার ইউটিলিটি বিল ঠিকভাবে যোগ হয়
- [ ] আংশিক/পূর্ণ পেমেন্ট গ্রহণ, অগ্রিম সমন্বয় এবং পেমেন্ট রিভার্সাল কাজ করে
- [ ] সিকিউরিটি ডিপোজিট জমা, বিলে সমন্বয়, কর্তন ও ফেরত ঠিকভাবে কাজ করে
- [ ] খরচ যোগ (রসিদের ছবিসহ), ড্রাফট → পোস্ট এবং রিভার্সাল কাজ করে
- [ ] যেকোনো লেনদেন থেকে ভাউচার ওপেন করে **Share PDF**, **Save PDF**, **Share Text**, **Copy** কাজ করে
- [ ] সব ১৫টি রিপোর্ট লোড হয় এবং **PDF / CSV / XLSX** এক্সপোর্ট ও শেয়ার কাজ করে
- [ ] নেভিগেশন, ব্যাক বাটন, ট্যাব সুইচ এবং বাংলা/ইংরেজি ভাষা ও বাংলা সংখ্যা (`০-৯`) কোথাও ক্র্যাশ বা কাটা পড়ে না
- [ ] ৩টি কালার থিম ও লাইট/ডার্ক/সিস্টেম মোড ঠিকভাবে দেখায়
- [ ] **App Lock:** PIN সেট, ভুল PIN-এ লকআউট টাইমার, ব্যাকগ্রাউন্ড থেকে ফিরলে লক, PIN পরিবর্তন/বন্ধে বর্তমান PIN যাচাই এবং বায়োমেট্রিক আনলক কাজ করে
- [ ] **ব্যাকআপ ও রিস্টোর:** পাসওয়ার্ড দিয়ে `.rledger` এক্সপোর্ট → ডেটা মুছে → একই ফাইল রিস্টোর করে সব ডেটা ও ছবি অক্ষত ফেরত আসে
- [ ] **রিমাইন্ডার:** নোটিফিকেশন পারমিশন অনুরোধ ও রিমাইন্ডার শিডিউল কাজ করে
- [ ] **About:** `tufaful.inbox@gmail.com` ইমেইল ও GitHub লিংক কাজ করে, ভার্সন লেখা নেই

*(ভুল/ক্র্যাশ পেলে `adb logcat` দিয়ে চেক করুন—বিশেষ করে R8/ProGuard keep rule মিস হয়েছে কিনা।)*

---

## ধাপ ৪: পাবলিক Privacy Policy URL লাইভ করা

অফলাইন অ্যাপ হলেও Google Play Console-এ একটি চালু, পাবলিক **HTTPS Privacy Policy URL** দেওয়া বাধ্যতামূলক।

1. `docs/privacy-policy.html` ফাইলটি GitHub-এ পুশ করুন।
2. GitHub রিপোজিটরি → **Settings → Pages**:
   - **Source:** `Deploy from a branch`
   - **Branch:** `main` (বা আপনার ডিফল্ট ব্রাঞ্চ), ফোল্ডার: `/docs`
   - **Save** চাপুন।
3. ১–২ মিনিট পর আপনার লাইভ URL হবে:
   ```text
   https://tufaful.github.io/RentLedger/privacy-policy.html
   ```
   *(যদি রিপোজিটরি প্রাইভেট হয়, তাহলে Google Sites / Netlify / Cloudflare Pages-এ `docs/privacy-policy.html` আপলোড করে পাবলিক HTTPS লিংক নিন।)*
4. ইনকগনিটো ব্রাউজারে লিংকটি খুলে যাচাই করুন যেন লগইন ছাড়াই ইংরেজি ও বাংলা দুটি অংশ স্পষ্টভাবে দেখা যায়।

---

## ধাপ ৫: Google Play Console অ্যাকাউন্ট তৈরি ও ভেরিফিকেশন

1. [Google Play Console](https://play.google.com/console)-এ যান।
2. এককালীন **$25 USD** ডেভেলপার রেজিস্ট্রেশন ফি প্রদান করুন।
3. অ্যাকাউন্ট টাইপ নির্বাচন করুন (**Personal** অথবা **Organization**) এবং পরিচয় যাচাই (NID/পাসপোর্ট, ফোন ও ইমেইল ভেরিফিকেশন) সম্পন্ন করুন।
   - *মনে রাখবেন:* নভেম্বর ২০২৩-এর পর খোলা নতুন **Personal** অ্যাকাউন্টে প্রোডাকশন অ্যাক্সেসের আগে **১২ জন টেস্টার × ১৪ দিন** ক্লোজড টেস্টিং বাধ্যতামূলক।

---

## ধাপ ৬: অ্যাপ তৈরি ও Store Listing গ্রাফিক্স/টেক্সট প্রস্তুত

Play Console → **Create app**:
- **App name:** `RentLedger` (৩০ অক্ষরের নিচে — ইমোজি বা ALL CAPS বা "Free/#1/Best" শব্দ ব্যবহার করবেন না)
- **Default language:** English (United States) *(চাইলে পরে Bengali `bn-BD` অনুবাদও যোগ করবেন)*
- **App or game:** `App`
- **Free or paid:** `Free`

### প্রয়োজনীয় গ্রাফিক্স অ্যাসেট (Play Console → Main store listing)
1. **App Icon:** `512 × 512 px`, 32-bit PNG (স্বচ্ছ ব্যাকগ্রাউন্ড ছাড়া, সর্বোচ্চ 1 MB)
2. **Feature Graphic:** `1024 × 500 px`, PNG বা JPEG (কোনো ট্রান্সপারেন্সি নয়)
3. **Phone Screenshots:** কমপক্ষে **২টি** (ভালো হয় **৪–৮টি**), `9:16` অনুপাত (যেমন `1080 × 1920` বা `1080 × 2400`) — আসল রিলিজ অ্যাপ থেকে নিন:
   - Dashboard / Home (বাংলা বা ইংরেজি)
   - Properties & Units
   - Tenants & Monthly Billing
   - Receive Payment & PDF Receipt Voucher
   - Reports / General Ledger
   - Encrypted Backup / Themes & App Lock
4. **Tablet Screenshots (ঐচ্ছিক, কিন্তু রেকমেন্ডেড):** ৭" ও ১০" ট্যাবলেটের জন্য স্ক্রিনশট দিলে বড় স্ক্রিনের লিস্টিং ভালো দেখায়।

### স্টোর টেক্সট খসড়া (কপি-পেস্ট করে পছন্দমতো সম্পাদনা করুন)

**English Short Description (≤ 80 characters):**
```text
Offline rental property management, rent billing, receipts & accounting ledger.
```

**English Full Description:**
```text
RentLedger is a 100% offline-first rental property management and accounting app built for landlords, house owners, and property managers. Track buildings, units, tenants, monthly rent & utility bills, payments, security deposits, expenses, and financial reports right on your phone—no internet, no account, no ads, and no monthly subscription.

KEY FEATURES
• Properties, Units & Tenants: Manage buildings, flats, shops, offices, occupancy status, lease dates, and rent revisions with full history.
• Monthly Rent & Utility Billing: Generate duplicate-safe monthly rent bills in one tap, plus fixed and meter-based utility charges.
• Payments, Advances & Deposits: Record full or partial payments, track tenant advance balances, and manage security deposits separately as liabilities.
• Instant Receipts & Vouchers: Open itemized vouchers for any transaction and share or save as PDF or text.
• Double-Entry Accounting & 15 Reports: Balanced General Ledger, Cash Book, Trial Balance, Income/Expense, Receivables, and Property/Tenant statements exportable as PDF, CSV, or XLSX.
• Offline Reminders: Local due-date and lease-expiry reminders powered by Android WorkManager.
• Privacy & Security: 100% local storage with optional PIN + Biometric App Lock and password-encrypted (.rledger, AES-256-GCM) backups.
• Bilingual & Customizable: Full English and Bengali interface, optional Bengali numerals, and 3 themes with Light/Dark/System modes.

Note: Because RentLedger has no cloud server, remember to export encrypted .rledger backups regularly and store your backup password safely.
```

**Bengali Short Description (≤ 80 characters):**
```text
অফলাইনে ভাড়া হিসাব, বিল, রসিদ, খরচ, রিপোর্ট ও ডাবল-এন্ট্রি লেজার অ্যাপ।
```

---

## ধাপ ৭: Play Console-এর সব বাধ্যতামূলক App Content ফর্ম পূরণ

Play Console → **Policy → App content**-এ গিয়ে প্রতিটি ফর্ম সঠিকভাবে পূরণ করুন:

| ফর্ম | কী নির্বাচন করবেন |
|---|---|
| **Privacy Policy** | ধাপ ৪-এর লাইভ HTTPS লিংক (`https://tufaful.github.io/RentLedger/privacy-policy.html`) |
| **App Access** | `All functionality in my app is available without any access restrictions` (কারণ কোনো লগইন বা অ্যাকাউন্ট নেই) |
| **Ads** | `No, my app does not contain ads` |
| **Content Rating (IARC)** | ক্যাটাগরি: `Utility, Productivity, Communication, or Other` → সব সংবেদনশীল প্রশ্নে `No` |
| **Target Audience** | `18 and over` নির্বাচন করুন (বাড়িওয়ালা/প্রপার্টি ম্যানেজারদের জন্য; `Under 13` নির্বাচন করবেন না) |
| **News Apps** | `No` |
| **COVID-19 / Health / Govt App** | `No` |
| **Data Safety** | *"Does your app collect or share any of the required user data types?"* → **`No`** (অ্যাপটি সম্পূর্ণ অফলাইন, কোনো ডেটা সার্ভারে যায় না) |
| **Financial Features** | *"My app doesn't provide any financial features"* (যদি অপশনগুলো শুধু লোন, ব্যাংকিং, পেমেন্ট গেটওয়ে, ক্রিপ্টো বা ব্রোকারেজ বোঝায়—কারণ RentLedger শুধু একটি অফলাইন বুককিপিং/হিসাব রাখার খাতা, কোনো টাকা লেনদেন বা ঋণ প্রসেস করে না) |
| **Foreground Services / Broad Storage** | কোনো বিশেষ ডিক্লেয়ারেশন লাগবে না (ব্যবহৃত নেই) |

এছাড়া **Store settings**-এ:
- **Category:** `Business` (বা `Finance`)
- **Email address:** `tufaful.inbox@gmail.com`
- **Website (ঐচ্ছিক):** `https://github.com/tufaful/RentLedger`
- **Tags:** `Business`, `Accounting`, `Productivity`, `Real Estate` (প্রাপ্য ট্যাগ অনুযায়ী)

---

## ধাপ ৮: Internal Testing ও Closed Testing (১২ জন টেস্টার × ১৪ দিন)

1. Play Console → **Testing → Internal testing → Create new release**:
   - **Google Play App Signing** চালু করুন (ডিফল্ট ও রেকমেন্ডেড—আপনার `my-upload-key.jks` হবে Upload Key)।
   - `app-release.aab` আপলোড করুন।
   - Release name: `1.7.4` ও Release notes লিখুন।
   - টেস্টার ইমেইল যোগ করে নিজে Play Store থেকে ইনস্টল করে একবার যাচাই করুন।
2. **Closed testing** (নতুন Personal অ্যাকাউন্টের জন্য বাধ্যতামূলক):
   - একটি নতুন Closed Testing ট্র্যাক তৈরি করুন ও একই `.aab` প্রোমোট/আপলোড করুন।
   - কমপক্ষে **১২ জন** প্রকৃত ব্যবহারকারীর Gmail ঠিকানা যোগ করুন।
   - তাদের অপ্ট-ইন লিংক দিয়ে Play Store থেকে অ্যাপটি ইনস্টল ও ব্যবহার করতে বলুন।
   - সবাই টানা **১৪ দিন** অপ্ট-ইন অবস্থায় থাকতে হবে।
   - ১৪ দিন পূর্ণ হলে **Dashboard → Apply for production access**-এ আবেদন করুন (টেস্টারদের ফিডব্যাক ও অ্যাপের ব্যবহার সংক্ষেপে লিখে দিন)।

---

## ধাপ ৯: Production রিলিজ ও Rollout

1. Production access পাওয়ার পর **Production → Countries / regions** থেকে দেশ নির্বাচন করুন (যেমন: **Bangladesh** অথবা **All countries**)।
2. **Production → Create new release**:
   - `app-release.aab` আপলোড করুন (বা Closed testing থেকে Promote করুন)।
   - ProGuard/R8 `mapping.txt` ফাইলটি **Deobfuscation file** হিসেবে স্বয়ংক্রিয়ভাবে `.aab`-তে থাকে—না থাকলে ম্যানুয়ালি আপলোড করুন।
   - **Release notes** (উদাহরণ):
     ```text
     <en-US>
     Initial Google Play release of RentLedger v1.7.4.
     • 100% offline property, unit, tenant, billing, payment & deposit management
     • Instant PDF/text vouchers and 15 exportable reports (PDF, CSV, XLSX)
     • Optional PIN/Biometric App Lock and AES-256-GCM encrypted backups
     • Full English and Bengali support with 3 themes
     </en-US>
     ```
3. **Next → Save → Go to Publishing overview → Send for review** চাপুন।
4. Google রিভিউ সাধারণত কয়েক ঘণ্টা থেকে কয়েক দিন (প্রথম রিলিজে কখনো ৩–৭ দিন) সময় নেয়। অনুমোদিত হলেই অ্যাপ Google Play Store-এ লাইভ হয়ে যাবে!

---

## ধাপ ১০: পাবলিশের পরের জরুরি কাজ ও ভবিষ্যৎ আপডেট

- প্রতিটি নতুন আপডেটে `app/build.gradle.kts`-এ **`versionCode`** অবশ্যই আগের চেয়ে বড় করতে হবে (যেমন `174` → `175`) এবং **`versionName`** আপডেট করতে হবে (যেমন `"1.7.4"` → `"1.7.5"`)।
- কখনো `applicationId` (`com.tufaful.rentledger`) বদলাবেন না।
- `my-upload-key.jks` ও পাসওয়ার্ড নিরাপদ রাখুন। (Play App Signing চালু থাকলে হারিয়ে গেলেও Google Support থেকে Upload Key রিসেট করা সম্ভব।)
- Play Console-এ **Android vitals** (Crashes & ANRs) ও ইউজার রিভিউ নিয়মিত দেখুন এবং **`tufaful.inbox@gmail.com`** ইমেইলের ফিডব্যাকের উত্তর দিন।
- কখনো ডেটা/পারমিশন নীতি বদলালে **`PRIVACY_POLICY.md`**, **`docs/privacy-policy.html`** এবং Play Console-এর **Data safety** ফর্ম একসাথে আপডেট করুন।
