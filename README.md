# Family Finance Manager (Android)

An offline-first personal and family finance management Android application built with **Kotlin**, **Jetpack Compose (Material Design 3)**, and **Room (SQLite)**.

> **Environment Note:** This AI Studio Android workspace uses the native Android Gradle + Kotlin + Jetpack Compose toolchain (Flutter SDK is not installed in the container). All requested Phase 1, Phase 2, Phase 3-ready, Security, Bilingual English/Urdu RTL, Backup/Restore, and Testing features are implemented natively in Kotlin/Compose.

## Key Features Implemented

### Core Financial Engine & Offline SQLite (Room)
- **Integer Minor Currency Units**: All amounts are stored as `Long` minor units (paisas/cents) to eliminate floating-point rounding errors.
- **Atomic Database Transactions**: Transfers, split expenses, loan repayments, bill payments, installments, and committee movements execute inside Room `withTransaction`.
- **Audit Log & Recoverable Deletion**: Soft-deleting a transaction records an audit entry and moves it to Trash where it can be restored or purged.
- **100% Offline**: Zero internet permissions, zero external APIs, zero mandatory logins.

### Phase 1 Features
- **Onboarding**: Language selection (English / Urdu RTL), Currency (PKR default + USD/SAR/AED/GBP/EUR), optional Name, first Account + Opening Balance, and optional Family Members with Skip support.
- **Dashboard**: Total balance, Today In/Out, Monthly Income/Expense/Net, Quick Actions (Money In, Money Out, Transfer), Budget alerts, Accounts carousel, and Recent Transactions.
- **Accounts**: Cash, Bank, JazzCash, Easypaisa, Custom accounts; edit, archive/unarchive, Personal & Business scopes, and per-account ledger history.
- **Family Members**: Profiles with relationship, Photo Picker avatar (`PickVisualMedia`), monthly budgets, individual member financial statements, and fixed-amount expense splitting.
- **Transactions & History**: Search, multi-facet filters (type, account, member), sorting (date/amount), edit/soft-delete/restore, receipt photo attachments, and custom categories.
- **Monthly Budgets & Savings Goals**: Overall, Category, and Family Member budgets with 75%, 90%, and 100% alerts; Savings Goals & Emergency Fund with account transfers.
- **Backup & Restore**: Full JSON export/import, AES-256-GCM passphrase-encrypted `.ffbak` export/import, and RFC-4180 CSV export/import with validation, duplicate detection, and Merge vs Replace confirmation.

### Phase 2 & Phase 3-Ready Features
- **Loans & Debts**: Lent vs Borrowed tracking with partial repayments and remaining balances.
- **Bills Management**: Utility/school/rent bills with local due notifications (`POST_NOTIFICATIONS`).
- **Installments Tracker**: Down payment, monthly installment progress, and one-tap payment recording.
- **Pakistani Committees (Bisi)**: Pool amount, monthly contribution, receiving turn, payment tracking, and payout recording.
- **Recurring Transactions**: Daily/Weekly/Monthly/Yearly rules with `dedupeKey` duplicate prevention.
- **Advanced Reports**: Custom Canvas 6-month Income vs Expense bar chart, Category Donut chart, Financial Calendar, and Net Worth (Assets including Gold/Property & Liabilities).
- **Business Mode Toggle**: Modular `AccountScope.PERSONAL` / `AccountScope.BUSINESS` separation ready for small-business expansion.

## Security Features Implemented & Tested
- **Salted PBKDF2-HMAC-SHA256 PIN Lock**: 4-digit PINs are never stored in plain text; verified using constant-time comparison (`MessageDigest.isEqual`).
- **Biometric Unlock**: Integrated with Android `BiometricPrompt` on `FragmentActivity`.
- **Auto-Lock**: Automatically locks when the app transitions to background (`ON_STOP`).
- **Android Keystore & Encrypted Backups**: Uses `AndroidKeyStore` AES-256-GCM key management and passphrase-derived AES-256-GCM encryption for `.ffbak` backups.

## Build & Test Commands
- Run unit and Robolectric database/UI tests:
  `gradle :app:testDebugUnitTest`
- Build Debug APK:
  `gradle :app:assembleDebug`
