package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.business.backup.BusinessBackupManager
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessDatabase
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.repo.BusinessAnalytics
import com.example.business.repo.BusinessDateFilter
import com.example.business.repo.PartyDueStatus
import com.example.membership.CachedMembershipSnapshot
import com.example.membership.EffectiveMembershipResult
import com.example.membership.MembershipEntitlements
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUser
import com.example.membership.PaymentRequestStatus
import com.example.membership.SubscriptionManager
import com.example.membership.SubscriptionSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Part2SubscriptionAndBusinessRobolectricTest {

    @Test
    fun subscriptionManagerResolvesAllRequiredStatusLabels() {
        fun eff(status: MembershipStatus, isTrial: Boolean = false, lifetime: Boolean = false) =
            EffectiveMembershipResult(
                status = status,
                hasPremiumAccess = status == MembershipStatus.PREMIUM || isTrial,
                isLifetime = lifetime,
                isExpiringSoon = false,
                remainingDays = 5L,
                needsOnlineVerification = false,
                clockTamperDetected = false,
                offlineNotice = null,
                isTrial = isTrial,
            )

        assertEquals(
            "Free Trial",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.TRIAL, isTrial = true), SubscriptionSource.TRIAL, "")
        )
        assertEquals(
            "Premium Active",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.PREMIUM), SubscriptionSource.PAYMENT_VERIFIED, "")
        )
        assertEquals(
            "Admin Activated Premium",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.PREMIUM), SubscriptionSource.ADMIN_ACTIVATED, "")
        )
        assertEquals(
            "Admin Activated Premium",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.PREMIUM), SubscriptionSource.COMPLIMENTARY, "")
        )
        assertEquals(
            "Premium Expired",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.EXPIRED), SubscriptionSource.PAYMENT_VERIFIED, "")
        )
        assertEquals(
            "Payment Pending",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.FREE), SubscriptionSource.FREE, "PENDING")
        )
        assertEquals(
            "Payment Rejected",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.FREE), SubscriptionSource.FREE, "REJECTED")
        )
        assertEquals(
            "Admin Revoked Premium",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.FREE), SubscriptionSource.ADMIN_REVOKED, "")
        )
        assertEquals(
            "Account Suspended",
            SubscriptionManager.resolveDisplayLabel(eff(MembershipStatus.SUSPENDED), SubscriptionSource.FREE, "")
        )
    }

    @Test
    fun subscriptionManagerProducesAll8DeduplicatedReminderSpecs() {
        val now = 1_700_000_000_000L
        val keys = mutableSetOf<String>()

        fun collect(snap: CachedMembershipSnapshot, eff: EffectiveMembershipResult, reqId: String = "", reqStatus: String = "") {
            val specs = SubscriptionManager.buildDueNotificationSpecs(snap, eff, reqId, reqStatus)
            specs.forEach { keys += it.dedupeKey }
        }

        // Trial: 3d, 1d, expired
        val tSnap = CachedMembershipSnapshot(trialUsed = true, trialExpiryAtMillis = now + 86_400_000L * 3)
        collect(tSnap, EffectiveMembershipResult(status = MembershipStatus.TRIAL, hasPremiumAccess = true, isLifetime = false, isExpiringSoon = true, remainingDays = 3L, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null, isTrial = true))
        collect(tSnap, EffectiveMembershipResult(status = MembershipStatus.TRIAL, hasPremiumAccess = true, isLifetime = false, isExpiringSoon = true, remainingDays = 1L, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null, isTrial = true))
        collect(tSnap, EffectiveMembershipResult(status = MembershipStatus.EXPIRED, hasPremiumAccess = false, isLifetime = false, isExpiringSoon = false, remainingDays = 0L, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null, isTrial = false))

        // Premium: 7d, 3d, expired
        val pSnap = CachedMembershipSnapshot(planId = "monthly", expiryAtMillis = now + 86_400_000L * 7)
        collect(pSnap, EffectiveMembershipResult(status = MembershipStatus.PREMIUM, hasPremiumAccess = true, isLifetime = false, isExpiringSoon = false, remainingDays = 7L, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null))
        collect(pSnap, EffectiveMembershipResult(status = MembershipStatus.PREMIUM, hasPremiumAccess = true, isLifetime = false, isExpiringSoon = true, remainingDays = 3L, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null))
        collect(pSnap, EffectiveMembershipResult(status = MembershipStatus.EXPIRED, hasPremiumAccess = false, isLifetime = false, isExpiringSoon = false, remainingDays = 0L, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null))

        // Payments: pending & verified
        collect(pSnap, EffectiveMembershipResult(status = MembershipStatus.FREE, hasPremiumAccess = false, isLifetime = false, isExpiringSoon = false, remainingDays = null, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null), "req_1", PaymentRequestStatus.PENDING.name)
        collect(pSnap, EffectiveMembershipResult(status = MembershipStatus.PREMIUM, hasPremiumAccess = true, isLifetime = false, isExpiringSoon = false, remainingDays = 30L, needsOnlineVerification = false, clockTamperDetected = false, offlineNotice = null), "req_2", PaymentRequestStatus.APPROVED.name)

        assertEquals(8, keys.size)
    }

    @Test
    fun analyticsComputesPart2CountersAndTrialPremiumBreakdown() {
        val now = System.currentTimeMillis()
        val futureTs = com.google.firebase.Timestamp(java.util.Date(now + 10L * 86_400_000L))
        val pastTs = com.google.firebase.Timestamp(java.util.Date(now - 5L * 86_400_000L))

        val users = listOf(
            MembershipUser(uid = "u1", membershipStatus = "TRIAL", trialUsed = true, trialExpiryAt = futureTs, businessProfileCount = 2L, financeEntryCount = 10L, assistantUsageCount = 3L),
            MembershipUser(uid = "u2", membershipStatus = "TRIAL", trialUsed = true, trialExpiryAt = pastTs, businessProfileCount = 1L, businessEntryCount = 5L),
            MembershipUser(uid = "u3", membershipStatus = "PREMIUM", planId = "monthly", expiryAt = futureTs, financeEntryCount = 4L, assistantUsageCount = 2L),
            MembershipUser(uid = "u4", membershipStatus = "PREMIUM", planId = "monthly", expiryAt = pastTs),
            MembershipUser(uid = "u5", membershipStatus = "SUSPENDED", suspended = true),
        )
        val summary = MembershipEntitlements.computeAnalytics(users, emptyList(), nowMillis = now)
        assertEquals(5, summary.totalUsers)
        assertEquals(1, summary.trialUsers)
        assertEquals(1, summary.expiredTrialUsers)
        assertEquals(1, summary.premiumUsers)
        assertEquals(1, summary.expiredPremiumUsers)
        assertEquals(1, summary.suspendedUsers)
        assertEquals(3L, summary.totalBusinessProfiles)
        assertEquals(14L, summary.financeEntryEvents)
        assertEquals(5L, summary.businessEntryEvents)
        assertEquals(5L, summary.assistantUsageEvents)
    }

    @Test
    fun businessAccountingCashInOutReceivablesPayablesAndTransfersStayExact() {
        val now = 1_700_000_000_000L
        val accounts = listOf(
            BusinessAccountEntity(id = 1L, name = "Cash", type = BusinessAccountType.CASH, openingBalanceMinor = 100_000L),
            BusinessAccountEntity(id = 2L, name = "Bank", type = BusinessAccountType.BANK, openingBalanceMinor = 50_000L),
        )
        val ledger = listOf(
            // Cash In: Customer payment +500
            BusinessLedgerEntryEntity(id = 1L, timestamp = now, type = BusinessLedgerType.CUSTOMER_PAYMENT, description = "Cust Pay", accountId = 1L, amountMinor = 50_000L),
            // Cash Out: Expense -200
            BusinessLedgerEntryEntity(id = 2L, timestamp = now, type = BusinessLedgerType.BUSINESS_EXPENSE, description = "Fuel", accountId = 1L, amountMinor = 20_000L),
            // Transfer Cash -> Bank (neutral to total cash flow & income/expense)
            BusinessLedgerEntryEntity(id = 3L, timestamp = now, type = BusinessLedgerType.ACCOUNT_TRANSFER, description = "Deposit", accountId = 1L, toAccountId = 2L, amountMinor = 30_000L),
            // Credit Sale invoice (MUST NOT count as Cash In!)
            BusinessLedgerEntryEntity(id = 4L, timestamp = now, type = BusinessLedgerType.SALE_INVOICE, description = "Credit Sale", amountMinor = 90_000L),
            // Voided expense (MUST be excluded from totals)
            BusinessLedgerEntryEntity(id = 5L, timestamp = now, type = BusinessLedgerType.BUSINESS_EXPENSE, description = "Voided", accountId = 1L, amountMinor = 40_000L, isVoided = true),
        )
        val balances = BusinessAnalytics.computeAccountBalances(accounts, ledger)
        // Cash: 1000 + 500 - 200 - 300 = 1000 (100_000)
        assertEquals(100_000L, balances[1L])
        // Bank: 500 + 300 = 800 (80_000)
        assertEquals(80_000L, balances[2L])

        val (start, end) = BusinessAnalytics.periodBounds(BusinessDateFilter.MONTHLY, nowMillis = now)
        val reports = BusinessAnalytics.computeFinancialReports(
            periodStartMillis = start,
            periodEndMillis = end,
            accounts = accounts,
            customers = emptyList(),
            suppliers = emptyList(),
            categories = emptyList(),
            sales = emptyList(),
            saleReturns = emptyList(),
            purchases = emptyList(),
            customerPayments = emptyList(),
            supplierPayments = emptyList(),
            ledgerEntries = ledger,
        )
        assertEquals(50_000L, reports.cashFlow.totalCashInflowMinor)
        assertEquals(20_000L, reports.cashFlow.totalCashOutflowMinor)
        assertEquals(30_000L, reports.cashFlow.internalTransfersVolumeMinor)

        val dash = BusinessAnalytics.computeDashboardMetrics(
            accounts = accounts,
            accountBalances = balances,
            reports = reports,
            sales = listOf(
                SaleEntity(id = 1L, invoiceNumber = "INV-1", customerNameSnapshot = "Ali", saleDateMillis = now - 10_000L, description = "Goods", unitPriceMinor = 10_000L, totalAmountMinor = 10_000L, paidMinor = 2_000L, dueDateMillis = now - 1_000L),
            ),
            saleReturns = emptyList(),
            nowMillis = now,
            ledgerEntries = ledger,
            purchases = listOf(
                PurchaseEntity(id = 1L, invoiceNumber = "PUR-1", supplierId = 1L, supplierNameSnapshot = "Sup", purchaseDateMillis = now - 10_000L, description = "Stock", unitCostMinor = 5_000L, totalAmountMinor = 5_000L, paidMinor = 5_000L, dueDateMillis = now - 1_000L),
            ),
        )
        // Current Balance = Opening (150_000) + Total Cash In (50_000) - Total Cash Out (20_000) = 180_000
        assertEquals(dash.openingBalanceTotalMinor + dash.totalCashInAllTimeMinor - dash.totalCashOutAllTimeMinor, dash.totalLiquidBalanceMinor)
        assertEquals(180_000L, dash.totalLiquidBalanceMinor)
        assertEquals(1, dash.overdueReceivablesCount)
        assertEquals(0, dash.overduePayablesCount) // Fully paid purchase is never overdue
    }

    @Test
    fun dueStatusDetectsUnpaidPartialPaidAndOverdue() {
        val now = 1_700_000_000_000L
        assertEquals(PartyDueStatus.UNPAID, BusinessAnalytics.computePartyDueStatus(1000L, 0L, null, now))
        assertEquals(PartyDueStatus.PARTIAL, BusinessAnalytics.computePartyDueStatus(1000L, 400L, now + 10_000L, now))
        assertEquals(PartyDueStatus.PAID, BusinessAnalytics.computePartyDueStatus(1000L, 1000L, now - 10_000L, now))
        assertEquals(PartyDueStatus.OVERDUE, BusinessAnalytics.computePartyDueStatus(1000L, 200L, now - 1_000L, now))
    }

    @Test
    fun businessBackupRoundTripPreservesDueDateMillis() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db1 = Room.inMemoryDatabaseBuilder(ctx, BusinessDatabase::class.java).allowMainThreadQueries().build()
        val db2 = Room.inMemoryDatabaseBuilder(ctx, BusinessDatabase::class.java).allowMainThreadQueries().build()
        try {
            val due = 1_800_000_000_000L
            db1.accountDao().insert(BusinessAccountEntity(id = 1L, name = "Cash", openingBalanceMinor = 10_000L))
            db1.supplierDao().insert(com.example.business.db.SupplierEntity(id = 1L, name = "Supplier A"))
            db1.saleDao().insert(
                SaleEntity(
                    invoiceNumber = "INV-DUE-1",
                    customerNameSnapshot = "Walk-in",
                    saleDateMillis = 1_700_000_000_000L,
                    description = "Credit Invoice",
                    unitPriceMinor = 5_000L,
                    totalAmountMinor = 5_000L,
                    dueDateMillis = due,
                )
            )
            db1.purchaseDao().insert(
                PurchaseEntity(
                    invoiceNumber = "PUR-DUE-1",
                    supplierId = 1L,
                    supplierNameSnapshot = "Supplier A",
                    purchaseDateMillis = 1_700_000_000_000L,
                    description = "Credit Purchase",
                    unitCostMinor = 4_000L,
                    totalAmountMinor = 4_000L,
                    dueDateMillis = due,
                )
            )
            val json = BusinessBackupManager(db1).exportBusinessJson()
            assertTrue(json.contains("\"schemaVersion\": 4"))

            val summary = BusinessBackupManager(db2).importBusinessJson(json, replaceExisting = true)
            assertEquals(1, summary.salesRestored)
            assertEquals(1, summary.purchasesRestored)

            val restoredSale = db2.saleDao().getAllOnce().first()
            val restoredPurchase = db2.purchaseDao().getAllOnce().first()
            assertEquals(due, restoredSale.dueDateMillis)
            assertEquals(due, restoredPurchase.dueDateMillis)
            assertNotNull(restoredSale.invoiceNumber)
        } finally {
            db1.close()
            db2.close()
        }
    }

    @Test
    fun businessDatabaseMigration3To4AddsNullableDueDateColumnsSafely() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "biz_mig_3_4_test.db"
        ctx.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS sales (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, invoiceNumber TEXT NOT NULL, customerId INTEGER, customerNameSnapshot TEXT NOT NULL, saleDateMillis INTEGER NOT NULL, description TEXT NOT NULL, quantity REAL NOT NULL, unitPriceMinor INTEGER NOT NULL, discountMinor INTEGER NOT NULL, totalAmountMinor INTEGER NOT NULL, cogsMinor INTEGER NOT NULL, paidMinor INTEGER NOT NULL, status TEXT NOT NULL, paymentMethod TEXT NOT NULL, receiptUri TEXT, note TEXT NOT NULL, isVoided INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS purchases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, invoiceNumber TEXT NOT NULL, supplierId INTEGER NOT NULL, supplierNameSnapshot TEXT NOT NULL, purchaseDateMillis INTEGER NOT NULL, description TEXT NOT NULL, quantity REAL NOT NULL, unitCostMinor INTEGER NOT NULL, additionalExpenseMinor INTEGER NOT NULL, totalAmountMinor INTEGER NOT NULL, paidMinor INTEGER NOT NULL, status TEXT NOT NULL, paymentMethod TEXT NOT NULL, receiptUri TEXT, note TEXT NOT NULL, isVoided INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO sales VALUES (1,1,'INV-OLD',NULL,'Ali',1000,'Old Sale',1.0,500,0,500,0,0,'UNPAID','Cash',NULL,'',0,1000)")
                        db.execSQL("INSERT INTO purchases VALUES (1,1,'PUR-OLD',1,'Sup',1000,'Old Pur',1.0,300,0,300,0,'UNPAID','Cash',NULL,'',0,1000)")
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        BusinessDatabase.MIGRATION_3_4.migrate(sqlite)

        val saleCursor = sqlite.query("SELECT invoiceNumber, dueDateMillis FROM sales WHERE id = 1")
        assertTrue(saleCursor.moveToFirst())
        assertEquals("INV-OLD", saleCursor.getString(0))
        assertTrue(saleCursor.isNull(1))
        saleCursor.close()

        val purCursor = sqlite.query("SELECT invoiceNumber, dueDateMillis FROM purchases WHERE id = 1")
        assertTrue(purCursor.moveToFirst())
        assertEquals("PUR-OLD", purCursor.getString(0))
        assertTrue(purCursor.isNull(1))
        purCursor.close()

        sqlite.close()
        ctx.deleteDatabase(dbName)
    }
}
