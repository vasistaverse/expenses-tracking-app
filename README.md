# Expense Audit (Android, on-device only)

A personal Android app to log, categorise and audit your spending, with alerts.
Version 1 takes expenses two ways: **typed in by hand** and **imported from bank or card
statements saved as CSV**. Everything stays on the phone.

## What it does

- **Add expense:** amount, what it was for, date, account, optional category and note.
  The category is picked from keyword rules when you leave it blank.
- **Import CSV:** pick a statement file with the system file picker. Columns are detected
  for common Indian formats (HDFC, SBI, ICICI and typical card statements) and you can fix
  them by hand. Importing the same statement twice adds nothing new.
- **Home:** this month's spending, money received, spending by category, budget bars.
- **Activity:** every transaction for the month, with search. Tap one to change its
  category (rules then leave it alone) or delete it.
- **Audit** (also runs every evening at about 9 PM and after each import):
  - large spends (₹10,000 or more) in the last 30 days
  - possible double entries, such as a spend you typed in and later imported
  - bank charges, annual fees and late fees
  - budgets at 80% and over 100%
  - a category well above its usual monthly level
  - bank or card accounts with no statement imported for 35 days
  - spends with no category
  - an evening reminder if you logged nothing by hand that day
- **Setup:** accounts, monthly budgets, keyword rules, extra categories.

## Privacy

- No `INTERNET` permission. The app cannot send anything anywhere.
- The database is encrypted with SQLCipher. Its random passphrase is wrapped by a key in the
  Android Keystore, which never leaves the phone.
- Cloud backup and device-to-device transfer are switched off for the app's data.
- Accounts are stored by a name you choose. Don't enter account numbers, card numbers,
  passwords or OTPs anywhere in the app; nothing in it asks for them.
- Uninstalling the app deletes the data and the key. There is no export yet.

## Getting a CSV from your bank

Most Indian net banking sites let you download an account statement as CSV, XLS or PDF.
If you only get XLS/XLSX, open it in Google Sheets or Excel and save it as CSV. Password
protected PDFs aren't supported.

## Build and install

1. Open this folder in Android Studio (Ladybug or newer). Let it sync. It may offer to
   update library versions; that's fine.
2. Turn on Developer options and USB debugging on your phone, connect it, and press Run.
   Or build an APK with **Build > Build APK(s)** and install it on the phone.
3. Allow notifications when the app asks, so alerts can reach you.
4. In **Setup**, add your bank accounts and credit cards by name, and set any budgets.

The phone needs Android 8.0 or newer.

## Project layout

```
core/   Pure Kotlin, no Android: CSV reading, amount and date parsing, keyword
        categories, duplicate fingerprints and the audit rules. Has its own Gradle
        build and unit tests:  cd core && ../gradlew test
app/    Android app: Jetpack Compose screens, Room database (SQLCipher),
        WorkManager daily audit and notifications.
```

Key files:

- `core/.../StatementParser` (in `StatementImport.kt`): column detection and row parsing
- `core/.../AuditEngine` (in `Audit.kt`): every audit rule and its thresholds (`AuditSettings`)
- `core/.../DefaultData.kt`: starting categories and keywords
- `app/.../data/Repository.kt`: everything the screens and the worker do with data
- `app/.../work/AuditWorker.kt`, `WorkScheduler.kt`: the evening audit

## Ideas for the next version

- Remember the column choices per account so imports need no checking
- Settings screen for the audit thresholds
- Encrypted backup to a file you choose
- Recurring expenses (rent, subscriptions) and a check that they arrived
- Reading bank SMS alerts or UPI app notifications, if you decide you want automatic capture
