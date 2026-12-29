# BATVIO — Project Context & Architecture Guide

> Permanent engineering reference for the **BATVIO** Android application (updated at completion of **Part 3**).
> Always keep this document accurate when adding modules, changing database schemas, modifying Firebase rules, or upgrading authentication.

---

## 1. Project Identity & Environment

- **App Name:** BATVIO
- **Platform:** Android (Kotlin, Jetpack Compose, Material Design 3)
- **Application ID:** `com.aistudio.familyfinance.kp7m4z` (do **NOT** change)
- **Namespace:** `com.example` (kept unchanged for generated `R` class and package structure)
- **Firebase Project ID:** `gen-lang-client-0402172272`
- **Firestore Named Database ID:** `ai-studio-android-familyfi-99b26e1a-0c54-466f-8294-ea452f712ea9` (referenced via `R.string.firestore_database_id`)
- **Build System:** Gradle Kotlin DSL (`build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`)
- **Release Shrinking:** `isMinifyEnabled = true`, `isShrinkResources = true` (see `app/proguard-rules.pro`)
- **Version Control Note:** The workspace `/app/applet` currently has no `.git` repository. Keep manual backups before major upgrades.

---

## 2. Core Architectural Principles

1. **Offline-First & Private Local Data:** All Personal Finance and Business financial ledgers live exclusively on-device in separate Room SQLite databases. Cloud services (Firebase Auth, Firestore, optional Gemini AI) never hold private transaction records or balances.
2. **Physical Module Isolation:** Personal Finance (`family_finance_ledger.db`) and Business Management (`business_management.db`) use completely independent databases, repositories, and ViewModels.
3. **Zero Data Loss:** Never replace or wipe user databases. Use explicit Room `Migration` objects only.
4. **Centralized Entitlements:** Premium / 14-Day Free Trial gating flows solely through `MembershipEntitlements` — expired trials or free plans **never** delete, lock, or hide existing financial records.
5. **Lifecycle-Safe Coroutines & State:** ViewModels expose `StateFlow` collected via `collectAsStateWithLifecycle()`. Active jobs are cancelled on re-entry and in `onCleared()`.

---

## 3. Codebase Structure & Key Files

### Entry Point & App Shell
- `app/src/main/java/com/example/MainActivity.kt` — Hosts `FamilyFinanceApp`, triggers one-time silent Google session restore, routes Onboarding / PIN Lock / Personal `MainShell` / `BusinessShell` / sub-screens.
- `app/src/main/java/com/example/BatvioApplication.kt` — App initialization, crash logger setup, and optional Firebase App Check init.
- `app/src/main/java/com/example/diagnostics/BatvioCrashLogger.kt` — Local crash capture and diagnostics surfaced in Settings.

### Personal Finance Module
- **Database:** `app/src/main/java/com/example/data/db/AppDatabase.kt` (`family_finance_ledger.db`, Room v2, `MIGRATION_1_2`)
  - 17 entities: `accounts`, `family_members`, `categories`, `transactions`, `transaction_splits`, `transaction_audit`, `budgets`, `savings_goals`, `loans`, `loan_repayments`, `bills`, `installments`, `committees`, `committee_payments`, `recurring_rules`, `attachments`, `assets_liabilities`.
- **ViewModel:** `app/src/main/java/com/example/ui/FinanceViewModel.kt`
- **Key Screens (`app/src/main/java/com/example/ui/screens/`):**
  - `HomeDashboardScreen.kt` — Overview, balances, quick category shortcuts.
  - `TransactionsScreen.kt` — Full ledger, filters, deleted items & audit modal.
  - `AccountsScreen.kt` — Active & archived accounts, per-account history sheet.
  - `CategoryLedgerScreen.kt` — Category drill-down ledger with date filters.
  - `MemberStatementSheet.kt` — Per-family-member running statement.
  - `ReportsScreen.kt` — Overview, Budgets, Goals, Calendar, Net Worth tabs.
  - `ModulesSheets.kt` — Members, Deleted Members, Loans, Bills, Installments, Committees, Recurring Rules, Global Search.
  - `OnboardingScreen.kt` & `OnboardingPages.kt` — **6-screen premium `HorizontalPager` onboarding** shown once to first-time users (local completion flag in DataStore): (1) Welcome to BATVIO (language/currency), (2) Complete Financial Control, (3) Your Personal Offline Assistant, (4) Privacy Comes First (5 truthful disclosures), (5) Business Management, (6) Get Started (optional account + Google 14-day trial + `GET STARTED` button with duplicate-tap protection). Uses 5 bespoke static illustrations (`img_onboard_*`) plus hero art loaded via Coil 2 `AsyncImage`.
  - `SettingsScreen.kt` — Theme/appearance, PIN/biometric, backups, diagnostics, **My Membership** card with trial countdown, and **Sign out of Google** confirmation dialog.

### Business Management Module
- **Database:** `app/src/main/java/com/example/business/db/BusinessDatabase.kt` (`business_management.db`, Room v4, `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, 14 entities)
  - v3→v4 adds nullable `dueDateMillis` column to `sales` and `purchases` safely without altering existing rows. Default expense categories include `Fuel` (id=11) and `Purchases` (id=12).
- **Backup & Analytics:**
  - `BusinessBackupManager.kt` — Schema v4 JSON export/import preserving `dueDateMillis` (backward-compatible).
  - `BusinessAnalytics.kt` — `PartyDueStatus` (`UNPAID`, `PARTIAL`, `PAID`, `OVERDUE`), `BusinessDueReminder`, Cash In/Out totals (`Current Balance = Opening + Cash In − Cash Out`), Today/Weekly/Monthly activity metrics, overdue receivable/payable counts.
- **ViewModel:** `app/src/main/java/com/example/business/ui/BusinessViewModel.kt` — Exposes `dueReminders`, `exportBusinessBackupJson()`, and `importBusinessBackupJson()`.
- **Theme Inheritance:** Business Module automatically inherits the Main Personal Profile theme/colors/typography (`ProfileAppearanceKeys.PERSONAL` in `MainActivity.kt`).
- **Key Screens (`app/src/main/java/com/example/business/ui/screens/`):**
  - `BusinessShell.kt` (JSON backup/restore SAF launchers, Cash In/Out navigation), `BusinessDashboardScreen.kt` (Hero Cash In/Out formula, `+ Cash In` / `− Cash Out` actions, Today/Weekly/Monthly activity, Overdue badges), `BusinessOperationsScreen.kt` (`CASH_IN` & `CASH_OUT` tabs with totals, payment method, running balance, receipts, edit/delete), `BusinessPartiesScreen.kt` (Receivables/Payables due & overdue banners), `BusinessPartyDialogs.kt`, `BusinessReportsScreen.kt` (Business Backup & Restore card), `BusinessEntrySheets.kt`.

### Offline Personal & Business AI Assistant (`com.example.assistant.*`)
- `BatvioSmartAssistantEngine.kt` — 100% offline rule-based + keyword/reason financial analysis engine.
- `SmartQueryParser.kt` — Natural language parser (English / Urdu / Roman Urdu), follow-up context tracking, multi-account & multi-period queries, keyword/reason lookup. Null-safe context access (`lastCategoryId` non-null assertions removed).
- `BatvioBusinessAssistantHandler.kt` — Dedicated offline handler for Business profiles.
- `BatvioAssistantHistoryStore.kt` — Atomic JSON persistence per profile (`filesDir/assistant_history/`). Hardened to skip corrupted entries, sanitize `NaN`/`Infinity` chart bar fractions, and **deduplicate colliding message IDs on load**.
- `AssistantPdfExporter.kt` — PDF share export with `FLAG_ACTIVITY_NEW_TASK` guard for non-Activity contexts and finite chart fraction guards.
- `BatvioGeminiAdvisor.kt` & `AppCheckInit.kt` — Strictly optional cloud Gemini AI via Firebase AI Logic + App Check (never required for offline Assistant).
- `SmartAssistantScreen.kt` — Shared chat UI supporting voice input (with exception-safe launcher), bookmarks, mini charts, PDF export, action confirmations, inline **loading indicator**, and **inline error banner with Retry & Dismiss** without app restart.

### Google Authentication, Membership, Subscription Manager & Admin Dashboard (`com.example.membership.*`)
- `GoogleAuthHelper.kt` — Official Jetpack Credential Manager integration (`GetGoogleIdOption` auto-select silent restore + `GetSignInWithGoogleOption` interactive sign-in + `NonCancellable` sign-out). Zero anonymous/password auth, zero plaintext tokens/passwords stored.
- `MembershipModels.kt` — `MembershipStatus` (`FREE`, `TRIAL`, `PENDING`, `PREMIUM`, `EXPIRED`, `REJECTED`, `SUSPENDED`), `MembershipConstants.TRIAL_DURATION_DAYS = 14L`, `SubscriptionSource`, `PaymentProviderType`, `SubscriptionRecord`, `UsageEventEntry`, `AccountActivityEntry`, `AppNotificationEntry`, `AdminRoleEntry`, `AdminAuditLogEntry`, `AppSettingsConfig`, privacy-safe counters on `MembershipUser`, expanded `AdminAnalyticsSummary`.
- `SubscriptionManager.kt` — Centralized display labels (`resolveDisplayLabel`), billing cycles (`resolveBillingCycle`), `evaluateSummary`, **8 deduplicated notification specs** (`buildDueNotificationSpecs`: trial 3d/1d/expired, premium 7d/3d/expired, payment pending/verified), non-destructive `canCreateBusinessProfile`, and privacy-safe event constants.
- `MembershipEntitlements.kt` — Centralized pure-domain entitlement & anti-clock-tamper engine (`evaluateTrustedTime` using monotonic `SystemClock.elapsedRealtime()` + server-verified timestamp) plus expanded `computeAnalytics()` covering expired trials, expired premium, business profiles, and privacy-safe usage event totals.
- `MembershipPrefsStore.kt` — DataStore (`batvio_membership_cache`) storing **only** membership metadata (no private financial records), including `photoUrl` and trial timestamps for instant offline entitlement checks.
- `MembershipRepository.kt` — Uses custom Firestore database `R.string.firestore_database_id`. **Strict role-based admin:** email-based admin checks removed; `checkIsAdmin()` checks `/admin_roles/{uid}` (`active == true && role in ['OWNER','ADMIN']`) or legacy `/admins/{uid}` ONLY. Mirrors writes to `subscriptions/{uid}` & `admin_audit_logs/{logId}` and manages `usage_events`, `account_activity`, `notifications`, and `app_settings`.
- `MembershipViewModel.kt` — Manages `AuthStateListener` restoration, `attemptSilentSignInIfNeeded`, revoked-session handling, real-time user/admin listeners (`ownNotifications`, `appSettings`, `subscriptionSummary`, `adminAuditLogs`, `selectedUserActivity`), all 8 deduplicated in-app expiry/payment notifications, `adminGrantComplimentary`, `adminSetExpiryDate`, `loadUserActivity`, `markNotificationRead`, `saveAppSettings`, and privacy-safe `recordUsageEvent`.
- **UI (`com.example.membership.ui.*`):**
  - `MyMembershipScreen.kt` — Displays plan label, billing cycle, expiry, and in-app Notifications list with Mark-as-Read.
  - `UpgradePremiumScreen.kt` — Manual payment submission flow (configurable receiving accounts, no fake gateway credentials).
  - `AdminPanelScreen.kt` & `AdminPanelSections.kt` — Owner-only dashboard with KPI overview (registrations today/week/month, trials, premium, expired, suspended, business profiles, privacy-safe usage counts), Compose `Canvas` bar chart & distribution bars, searchable directory (`BAT-XXXXXX`, name, email, **UID**), scrollable user detail dialog with account activity & **7 admin controls** (Activate, Extend, Change Expiration Date, Complimentary, Lifetime, Revoke, Suspend/Reactivate) requiring **Confirmation Dialog + Reason**, configurable `AdminAppSettingsSection`, and structured `AdminAuditLogEntry` trail.
  - `MembershipComponents.kt` — Shared membership badges and cards.

### Utilities, UI/UX System & Performance
- `app/src/main/java/com/example/util/ListKeySanitizer.kt` — Pure Kotlin helper (`withUniqueStableKeys`, `deduplicateByStableId`, `indexedStableKey`) preventing duplicate/blank `LazyColumn`/`LazyRow` key crashes.
- `app/src/main/java/com/example/ui/components/BatvioActionButton.kt` — Reusable `BatvioActionButton` & `BatvioOutlinedActionButton` supporting **Pressed, Processing, Success, Error** states with spring press feedback and duplicate-submission prevention.
- `app/src/main/java/com/example/ui/theme/` — Material 3 theme (70/20/10 primary/secondary/accent balance via `BatvioThemes.kt` with WCAG AA contrast checks), `GlassComponents.kt` (`20.dp` soft rounded cards, lighter `6.dp` ambient shadow), and `Type.kt` (max 2 font families per locale: `InterFontFamily`/`JetBrainsMonoFamily`, Urdu `NotoNaskhArabicFamily`; strictly 3 font weights: `Normal`, `Medium`, `Bold`).
- **Performance:** Heavy `combine(...)` aggregations in both `FinanceViewModel.uiState` (single-pass today/monthly/category-expense loop) and `BusinessViewModel.uiState` run off the main UI thread via `.flowOn(Dispatchers.Default)`.
- **OS Backup Privacy Hardening:** `app/src/main/res/xml/data_extraction_rules.xml` & `backup_rules.xml` explicitly exclude local databases, files, and shared preferences from automatic OS cloud backup (paired with `android:allowBackup="false"` in `AndroidManifest.xml`).
- **Security Primitives:** `SecurityManager.kt` uses PBKDF2-HMAC-SHA256 (100,000 iterations, salted, constant-time `MessageDigest.isEqual`) for PINs and AES-256-GCM (Android Keystore / passphrase-derived) for encrypted backups.

---

## 4. Firebase & Firestore Security

- **Files:** `firestore.rules`, `firebase-blueprint.json`, `firebase.json`, `firestore.test.js`, `app/google-services.json`
- **Collections:**
  - Part 1: `/admins/{uid}`, `/counters/{counterId}`, `/userIdIndex/{batvioUserId}`, `/users/{uid}`, `/membershipPlans/{planId}`, `/appConfig/{configId}`, `/paymentRequests/{requestId}`, `/paymentProofs/{requestId}`, `/txRefs/{normalizedRef}`, `/membershipHistory/{historyId}`, `/adminLogs/{logId}`.
  - Part 2: `/admin_roles/{uid}`, `/subscriptions/{uid}`, `/usage_events/{eventId}`, `/account_activity/{activityId}`, `/notifications/{notifId}`, `/admin_audit_logs/{logId}`, `/app_settings/{docId}`.
- **Strict Role-Based Admin Authorization (BREAKING from Part 1):**
  - Email-equality admin grants have been **completely removed** from `firestore.rules` and `MembershipRepository.kt`.
  - `isAdmin()` checks `/admin_roles/{uid}` (`active == true && role in ['OWNER', 'ADMIN']`) or legacy `/admins/{uid}` ONLY.
  - **Required Post-Deploy Owner Action:** In Firebase Console (Firestore named DB `ai-studio-android-familyfi-99b26e1a-0c54-466f-8294-ea452f712ea9`), create document `/admin_roles/{ownerFirebaseUid}` with `{ "role": "OWNER", "active": true }`.
- **14-Day Trial Anti-Abuse & Privacy-Safe Rules:**
  - Non-admin user creation allows `TRIAL` **only** when `trialUsed == true`, `trialStartAt == request.time`, and `trialExpiryAt` is bounded between `request.time + 13d` and `request.time + 14d10m` (legacy `FREE` create also preserved).
  - Non-admin updates (`Action 1`) cannot modify `uid`, `batvioUserId`, `registrationDate`, `trialUsed`, `trialStartAt`, or `trialExpiryAt`.
  - `Action 2` (payment submission) supports transitioning to `PENDING` only with an atomic `paymentRequests` document.
  - `Action 3` (expiry sync) allows transitioning `TRIAL` or `PREMIUM` to `EXPIRED` after expiry.
  - `usage_events` & `account_activity` accept privacy-safe metadata only (never amounts, descriptions, receipts, or chat text). `notifications` allow users to mark read only; `admin_audit_logs` are immutable.
  - **Deployment Status:** Updated Part 2 `firestore.rules` **DEPLOYED** to `gen-lang-client-0402172272` (`ai-studio-android-familyfi-99b26e1a-0c54-466f-8294-ea452f712ea9`) via `deploy_firebase`.

---

## 5. Implemented vs Planned Features

### Completed (Parts 1, 2 & 3 Verified)
- Offline Personal Finance & Business Management modules with isolated Room DBs (`family_finance_ledger.db` v2, `business_management.db` v4) and safe migrations (`MIGRATION_3_4` adding nullable `dueDateMillis`).
- Offline Personal & Business AI Assistant with keyword/reason lookup, voice input, history persistence, PDF export, action confirmations, coroutine deduplication, `onCleared` cleanup, inline error banner + Retry, and ProGuard keep rules.
- App-wide `LazyColumn`/`LazyRow` key hardening (`ListKeySanitizer.kt`) fixing `IllegalArgumentException: Key "2" was already used.`.
- Google Sign-In via Firebase Auth + Jetpack Credential Manager (silent session restore, revoked-token handling, Settings Logout confirmation, `photoUrl` persistence).
- Centralized `SubscriptionManager` with 14-day Free Trial, status labels, billing cycles, non-destructive expiry (local data never hidden/deleted), and **8 deduplicated in-app notifications**.
- Owner-only Firebase Admin Dashboard with strict role-based security (`/admin_roles/{uid}` — email-only access removed), KPI & chart overview, UID search, account activity view, **7 admin controls with mandatory confirmation + reason**, configurable app/payment settings, and immutable `admin_audit_logs`.
- Business Module redesign: automatic Main Personal Profile theme inheritance, Hero Cash In/Out formula (`Opening + Cash In − Cash Out`), `+ Cash In` / `− Cash Out` actions, Today/Weekly/Monthly activity card, `CASH_IN` & `CASH_OUT` tabs, party due/overdue status badges, and JSON backup/restore v4 preserving `dueDateMillis`.
- **6-screen premium Onboarding** (`OnboardingScreen.kt` + `OnboardingPages.kt`) with 5 bespoke static illustrations (`img_onboard_*`), truthful privacy disclosures, local completion flag, and duplicate-tap protection.
- **Unified UI/UX system:** `BatvioActionButton` & `BatvioOutlinedActionButton` (Pressed/Processing/Success/Error states), `Type.kt` tightened to strictly 3 font weights (`Normal`, `Medium`, `Bold`), and `GlassCard` softened to `20.dp` radius / `6.dp` shadow.
- **Performance & Privacy Hardening:** `.flowOn(Dispatchers.Default)` on both ViewModel `combine` pipelines, single-pass transaction loop in `FinanceViewModel`, explicit OS cloud-backup exclusions in `data_extraction_rules.xml` & `backup_rules.xml`.
- Updated `firestore.rules`, `firebase-blueprint.json`, and `firestore.test.js` (rules deployed to Firebase).
- Optional Gemini cloud AI integration via Firebase AI Logic (off by default).

### Incomplete / Requires External Setup
- **Admin Role Document:** Owner must manually create `/admin_roles/{ownerFirebaseUid}` (`{ "role": "OWNER", "active": true }`) in Firebase Console before accessing the Admin Dashboard.
- **Manual Payment Receiving Details:** Must be configured by owner in Admin Panel → Payment/App Settings (no placeholder credentials included).
- **Signed Release APK/AAB:** Requires upload keystore env vars (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`); `:app:compileReleaseKotlin` passed, while signed `:app:assembleRelease` could not run without credentials.
- **Live Device / Emulator Tests:** Instrumented tests, live Google Sign-In UI flow, and `firestore.test.js` emulator tests were not executed in this cloud container.

### Planned (Future Releases)
- Automated Play Billing or server-verified payment gateway integration.
- Cloud Functions for 100% server-side trial/subscription timestamp generation.
- Optional user-consented encrypted cloud backup/sync for personal/business records.
- Incremental rollout of `BatvioActionButton` to remaining secondary forms/dialogs.

---

## 6. Known Bugs & Operational Notes

- **Fixed in Part 1:**
  - `IllegalArgumentException: Key "2" was already used.` (v1.0.16, Infinix X6831, API 33) — resolved via prefixed, deduplicated, indexed stable keys across all `LazyColumn`/`LazyRow` lists (`AccountsScreen` shared active+archived list, `SmartAssistantScreen` restart ID collisions, blank Firestore `docId`/`uid`/`planId`, `MemberStatementSheet` split collisions, etc.).
  - Personal/Business AI Assistant crashes on open/query/history load — resolved via non-null assertion removal in `SmartQueryParser`, `NaN`/`Infinity` chart sanitization, `FLAG_ACTIVITY_NEW_TASK` guards, per-entry JSON error isolation, `@Volatile` context, `AtomicLong` IDs, `assistantQueryJob` cancellation/deduplication, `onCleared()` cleanup, inline Retry UI, and ProGuard keep rules.
- **Note on Firestore Clock Skew:** Because trial creation currently uses `FieldValue.serverTimestamp()` for `trialStartAt` and client UTC + 14 days for `trialExpiryAt`, Firestore rules reject registrations if a device's clock is skewed by more than ~24 hours behind/10 minutes ahead.
- **Note on Legacy Free Users:** Existing accounts created before Part 1 with `membershipStatus == "FREE"` remain valid and untouched; updating `photoUrl`/`lastActiveAt` works cleanly without schema breakage.

---

## 7. Testing Instructions

- **Android Unit & Robolectric Tests (no emulator/ADB required):**
  ```bash
  ./gradlew :app:testDebugUnitTest --console=plain
  ```
  Key test files:
  - `app/src/test/java/com/example/SmartAssistantCrashRobolectricTest.kt`
  - `app/src/test/java/com/example/BatvioDiagnosticsRobolectricTest.kt`
  - `app/src/test/java/com/example/Part1FixesAndTrialRobolectricTest.kt` (duplicate list keys, 14-day trial entitlement lifecycle, anti-clock-tamper, DataStore cache persistence)
  - `app/src/test/java/com/example/Part2SubscriptionAndBusinessRobolectricTest.kt` (status labels, 8 deduplicated notifications, analytics counters, Cash In/Out invariants, `PartyDueStatus`, backup v4 round-trip, `MIGRATION_3_4`)
  - `app/src/test/java/com/example/Part3OnboardingUiAndPerfRobolectricTest.kt` (6-screen onboarding copy/navigation/duplicate-tap guard, `BatvioActionButton` 4 states, strict 3-weight typography)
  - `app/src/test/java/com/example/BusinessModuleRobolectricTest.kt` (updated `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4` migration chain test)
  - *Note:* Running all Compose Robolectric suites in a single shared JVM can hit cross-class Espresso `AppNotIdleException` timeouts; run suites individually with `--tests "com.example.<ClassName>"` when diagnosing.
- **Firestore Security Rules Emulator Tests (requires Firebase CLI + Node deps):**
  ```bash
  firebase emulators:exec --only firestore "node --test firestore.test.js"
  ```
- **Static Security & Auth Audit:**
  ```bash
  grep -rnIE 'signInAnonymously|signInWithEmailAndPassword|\.apps\.googleusercontent\.com|MODE_WORLD_READABLE|X509TrustManager|ALLOW_ALL_HOSTNAME' app/src/main/
  ```
  Verified result: `0` matches.
- **Build & Release Instructions:**
  - Debug build check: `compile_applet` (or `./gradlew :app:assembleDebug`).
  - Release Kotlin compile check: `./gradlew :app:compileReleaseKotlin --console=plain`.
  - Signed Release APK/AAB: set `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables (via CI/local secure env — never commit keys), then run `./gradlew :app:assembleRelease` or `./gradlew :app:bundleRelease`.
- **Part 3 Verification Status:**
  - `compile_applet`: **PASSED** (`Build succeeded - the applet is compiled`).
  - `:app:compileReleaseKotlin`: **PASSED**.
  - Unit & Robolectric suites (`--tests` per class): **115/115 PASSED** across all 16 test suites (including `Part3OnboardingUiAndPerfRobolectricTest` 3/3, `ExampleRobolectricTest` 2/2, `Part2SubscriptionAndBusinessRobolectricTest` 7/7, `BusinessModuleRobolectricTest` 18/18).
  - `firestore.rules` deployment: **DEPLOYED** via `deploy_firebase` (unchanged from Part 2).
  - `firestore.test.js` emulator run: **NOT RUN** in this container (`@firebase/rules-unit-testing` is not installed).
  - Instrumented tests / signed release APK / live device Google Sign-In UI flow: **NOT RUN** (no emulator/ADB or release upload keystore in this build environment).
