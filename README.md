# Family Finance Manager

A privacy-focused, 100% offline personal and family finance management Android application with complete English and Urdu (`اردو`) RTL support.

## Application Overview

Family Finance Manager helps households track daily income, expenses, account balances, family member spending, monthly budgets, savings goals, loans, utility bills, installments, and rotating committees (Bisi) entirely on-device—without requiring internet access, accounts, or cloud servers.

> **Implementation Note:** Because this project runs in a native Android toolchain environment, the app is built natively with **Kotlin**, **Jetpack Compose (Material Design 3)**, and **Room (SQLite)** rather than Flutter/Dart.

---

## Implemented Features

### Core Financial Engine
- **Integer Minor Currency Units**: All amounts are stored as `Long` minor units (paisas/cents) to eliminate floating-point rounding drift.
- **Atomic Database Transactions**: Transfers, split expenses, loan repayments, bill payments, installments, and committee movements run inside Room `withTransaction`.
- **Audit Log & Recoverable Trash**: Deleting a transaction moves it to Trash with full restore/purge capability and writes an audit trail entry.

### Phase 1 Features
- **First-Time Onboarding**: Select English or Urdu (RTL), choose default currency (`PKR` default, plus `USD`, `SAR`, `AED`, `GBP`, `EUR`), enter optional name, create first account with opening balance, and optionally add family members.
- **Dashboard**: Total balance, Today In/Out, Monthly Income/Expense/Net, quick actions (Money In, Money Out, Transfer), budget alerts, accounts overview carousel, and recent transactions.
- **Accounts**: Cash, Bank, JazzCash, Easypaisa, and custom accounts; edit, archive/unarchive, Personal & Business scopes, and per-account ledger history.
- **Family Members**: Profiles with relationships, Android Photo Picker avatars, monthly member budgets, individual financial statements, and fixed-amount expense splitting.
- **Transaction Ledger**: Search, multi-facet filtering (type, account, member), sorting (date/amount), edit/soft-delete/restore, receipt photo attachments, and custom categories.
- **Monthly Budgets & Savings Goals**: Overall, category, and member budgets with 75%, 90%, and 100% warnings; Savings Goals and Emergency Fund contributions.

### Phase 2 Features
- **Debts & Loans**: Money lent and money borrowed tracking with partial repayments and remaining balances.
- **Bills Management**: Electricity, Gas, Water, Internet, Mobile, Rent, and School Fee bills with due dates and local notifications (`POST_NOTIFICATIONS`).
- **Installments Tracker**: Purchase price, down payment, monthly installment progress, and one-tap next-installment payment.
- **Pakistani Committees (Bisi)**: Pool amount, monthly contribution, member count, receiving turn, contribution tracking, and payout recording.
- **Recurring Transactions**: Daily, Weekly, Monthly, and Yearly rules with duplicate-safe `dedupeKey` execution.
- **Reports & Net Worth**: Custom Canvas 6-month Income vs. Expense bar chart, Category Donut chart, Financial Calendar, Universal Search, and Net Worth (Cash, Savings, Loans, Gold/Property assets & liabilities).

---

## Installation

1. Open the **Releases** page on GitHub and download `app-release.apk` from the latest release (`v1.0.0`).
2. Transfer or download the APK on an Android device running **Android 7.0 (API 24) or higher**.
3. Tap `app-release.apk`, enable **Install unknown apps** for your file manager/browser if prompted, and tap **Install**.

---

## Technology

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose + Material Design 3
- **Database**: SQLite via AndroidX Room (`AppDatabase`, 17 entities, KSP)
- **State Management**: `ViewModel` + `StateFlow` (`collectAsStateWithLifecycle`)
- **Preferences**: Jetpack DataStore Preferences
- **Security**: PBKDF2-HMAC-SHA256 salted PIN hashing, Android `BiometricPrompt`, `AndroidKeyStore` AES-256-GCM key management, AES-256-GCM passphrase-encrypted backups
- **Testing**: JUnit4 + Robolectric + Compose UI Testing

---

## Privacy & Offline Design

- **Zero Network Permissions**: `AndroidManifest.xml` requests only optional `POST_NOTIFICATIONS` (for due bill reminders) and declares zero `INTERNET` permission.
- **100% Local Storage**: All financial records, receipts, and preferences remain on the user's device.
- **No Plain-Text PINs**: App Lock PINs are salted and hashed with 100,000 PBKDF2-HMAC-SHA256 iterations and verified in constant time.

---

## Backup & Restore

Navigate to **Settings → Local Backup & Restore** to:
- **Export / Import Full JSON Backup** (`.json`)
- **Export / Import Encrypted Backup** (`.ffbak`, AES-256-GCM encrypted with your passphrase)
- **Export / Import CSV Transactions** (`.csv`)

Imports validate file structure, detect duplicates automatically, and prompt you to choose **Merge (Keep Existing)** or **Replace All Data**.

---

## Version

- **Current Version**: `v1.0.0` (`versionCode = 1`, `versionName = "1.0"`)
- **Package ID**: `com.aistudio.familyfinance.kp7m4z`
- **Supported Android**: Min SDK 24 (Android 7.0), Target SDK 36

---

## Future Development (Phase 3 Roadmap)

The codebase includes modular `AccountScope` (`PERSONAL` / `BUSINESS`) and `AssetLiabilityEntity` foundations for future expansion:
- Small business income, inventory, customer/supplier ledgers, and employee salary management
- Multi-currency conversion & investment portfolio tracking
- Optional end-to-end encrypted family device sync
