# Changelog

All notable changes to **Aadi-ERP** (formerly Family Finance Manager) are documented in this file.

## [1.1.0] - Aadi-ERP Upgrade

### Added & Improved
- **Aadi-ERP Branding**: Updated visible app name, launcher icon label, localized English & Urdu strings, notification channel name, backup defaults, and Settings About card while preserving `applicationId`, signing configs, and SQLite database compatibility.
- **Protected Ledger & PDF Receipts**: Removed transaction deletion from Ledger while preserving editing and balance updates; added native Android `PdfDocument` receipt generation with preview, Print/Save PDF, and Share (`FileProvider`).
- **Bank Accounts & Balance Adjustments**: Added Account IDs (`#id`), Bank Name, locked Original Opening Balance on edit, and audited Balance Adjustments (`BALANCE_ADJUSTMENT`) with PDF receipts.
- **Protected Family Member Archiving & Deleted History**: Added mandatory deletion reason (minimum 5 characters) + confirmation checkbox soft-delete flow (`isDeleted`, `deletedAt`, `deletionReason`) and a **Deleted History** tab preserving all historical entries and statements.
- **Family Member Statements**: Full-screen bank-style financial statement with period presets (`All Time`, `This Month`, `Last Month`, `Custom`), opening/closing/summary metrics, daily-grouped running balances, and multi-page PDF export/print/share.
- **Money Move Out Banking Transfer**: Guided 3-step transfer sheet (`FORM` -> `CONFIRM` -> `SUCCESS`) with source/destination cards, live available balance display, strict overdraft validation, unique `transferReference`, and PDF transfer receipt.
- **Safe Room Migration (`1 -> 2`)**: Non-destructive `ALTER TABLE` migration preserving all existing accounts, members, transactions, splits, loans, budgets, goals, bills, committees, and balances.

## [1.0.0] - 2026-11-30

### Added
- **Offline-First Financial Core**: Local Room (SQLite) database with 17 relational tables, integer minor currency units (`Long` paisas/cents), atomic database transactions, soft-delete Trash with restore/purge, and transaction audit logging.
- **Onboarding & Localization**: Multi-step first-time setup with English and Urdu (`اردو`) support, full RTL layout mirroring, `Noto Naskh Arabic` & `Plus Jakarta Sans` & `JetBrains Mono` typography, and multi-currency selection (PKR default, USD, SAR, AED, GBP, EUR).
- **Accounts & Transfers**: Cash, Bank, JazzCash, Easypaisa, and custom accounts; archive/unarchive, Personal & Business scopes, opening balances, and neutral account-to-account transfers with optional separately recorded fee expenses.
- **Family Management & Splits**: Family member profiles with Photo Picker avatars, monthly member budgets, individual financial statements, and fixed-amount expense splitting across members.
- **Budgets, Savings & Net Worth**: Overall, category, and member monthly budgets with 75%, 90%, and 100% threshold warnings; Savings Goals and Emergency Fund tracking; Net Worth tracking across cash, savings, loans, and manual assets/liabilities (gold, property).
- **Phase 2 Modules**: Loans & Debts with partial repayments, Household Bills with local `POST_NOTIFICATIONS` reminders, Installments tracker, Pakistani rotating Committees (Bisi), Recurring Schedules with duplicate prevention, Financial Calendar, Universal Search, and Canvas charts.
- **Security & Local Backups**: Salted PBKDF2-HMAC-SHA256 4-digit PIN lock, Android `BiometricPrompt` unlock, background auto-lock, Android Keystore key management, JSON export/import, AES-256-GCM encrypted `.ffbak` export/import, and CSV transaction export/import with duplicate detection.
