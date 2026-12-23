package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.FinanceAnalytics
import com.example.data.repo.FinanceRepository
import com.example.ui.components.FamilyRelationType
import com.example.ui.screens.CategoryLedgerPeriod
import com.example.ui.screens.computeCategoryLedgerRange
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LedgerAmountTone
import com.example.ui.theme.LedgerAppearanceMode
import com.example.ui.theme.LedgerCardStyle
import com.example.ui.theme.LedgerCornerStyle
import com.example.ui.theme.LedgerDateStyle
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.LedgerIconSize
import com.example.ui.theme.LedgerRowSpacing
import com.example.ui.theme.LedgerStylePreset
import com.example.ui.theme.ThemeColorUtils
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.resolveBatvioTheme
import com.example.ui.theme.resolveLedgerVisuals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioMasterUpdateRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FinanceRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- 1. Expense Category Ledger Isolation, Date Filters & Stats ---

    @Test
    fun `category ledger isolates transactions strictly by category and computes stats accurately`() = runBlocking {
        val cashId = repo.createAccount(
            name = "Cash Wallet",
            type = AccountType.CASH,
            scope = AccountScope.PERSONAL,
            currency = "PKR",
            openingBalanceMinor = 500_000L
        )
        val foodCatId = db.categoryDao().insert(
            CategoryEntity(name = "Food", nameUrdu = "کھانا", type = CategoryType.EXPENSE, iconKey = "food")
        )
        val groceryCatId = db.categoryDao().insert(
            CategoryEntity(name = "Grocery", nameUrdu = "راشن", type = CategoryType.EXPENSE, iconKey = "grocery")
        )
        val now = System.currentTimeMillis()

        val food1 = repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 100_00L,
            accountId = cashId,
            toAccountId = null,
            categoryId = foodCatId,
            memberId = null,
            note = "Lunch Biryani",
            timestamp = now
        )
        repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 300_00L,
            accountId = cashId,
            toAccountId = null,
            categoryId = foodCatId,
            memberId = null,
            note = "Family Dinner",
            timestamp = now - 1000L
        )
        val groceryTx = repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 800_00L,
            accountId = cashId,
            toAccountId = null,
            categoryId = groceryCatId,
            memberId = null,
            note = "Monthly Flour & Oil",
            timestamp = now
        )

        // Filter strictly for Food
        val allTxs = db.transactionDao().getAllOnce()
        val foodTxs = allTxs.filter { !it.isDeleted && it.type == TransactionType.EXPENSE && it.categoryId == foodCatId }
        assertEquals(2, foodTxs.size)
        assertTrue(foodTxs.none { it.id == groceryTx })
        assertEquals(400_00L, foodTxs.sumOf { it.amountMinor })
        assertEquals(200_00L, foodTxs.sumOf { it.amountMinor } / foodTxs.size)
        assertEquals(300_00L, foodTxs.maxOf { it.amountMinor })

        // Delete one Food transaction -> totals update automatically
        val txToDelete = foodTxs.first { it.id == food1 }
        repo.softDeleteTransactionWithReason(txToDelete, "Duplicate entry")

        val updatedFoodTxs = db.transactionDao().getAllOnce()
            .filter { !it.isDeleted && it.type == TransactionType.EXPENSE && it.categoryId == foodCatId }
        assertEquals(1, updatedFoodTxs.size)
        assertEquals(300_00L, updatedFoodTxs.sumOf { it.amountMinor })
    }

    @Test
    fun `category ledger date range filters return ordered bounds`() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis

        for (period in CategoryLedgerPeriod.entries) {
            val (start, end, label) = computeCategoryLedgerRange(
                period = period,
                customStartMillis = now - 86_400_000L * 5,
                customEndMillis = now,
                nowMillis = now,
                isUrdu = false
            )
            assertTrue("start <= end for $period", start <= end)
            assertTrue("label non-blank for $period", label.isNotBlank())
        }

        val (prevStart, prevEnd, _) = computeCategoryLedgerRange(
            period = CategoryLedgerPeriod.PREVIOUS_MONTH,
            customStartMillis = now,
            customEndMillis = now,
            nowMillis = now,
            isUrdu = false
        )
        val (curStart, _, _) = computeCategoryLedgerRange(
            period = CategoryLedgerPeriod.THIS_MONTH,
            customStartMillis = now,
            customEndMillis = now,
            nowMillis = now,
            isUrdu = false
        )
        assertTrue("Previous month ends before current month starts", prevEnd < curStart)
        assertTrue("Previous month start < end", prevStart < prevEnd)
    }

    // --- 2. Receipt Actions: Edit in Place (No Duplicates) & Delete With Reason Audit ---

    @Test
    fun `editing transaction from receipt updates in place with zero duplicates`() = runBlocking {
        val accId = repo.createAccount(
            name = "HBL Bank",
            type = AccountType.BANK,
            scope = AccountScope.PERSONAL,
            currency = "PKR",
            openingBalanceMinor = 1_000_000L
        )
        val catId = db.categoryDao().insert(
            CategoryEntity(name = "Fuel", nameUrdu = "پٹرول", type = CategoryType.EXPENSE, iconKey = "fuel")
        )
        val now = System.currentTimeMillis()
        val txId = repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 250_00L,
            accountId = accId,
            toAccountId = null,
            categoryId = catId,
            memberId = null,
            note = "Petrol Pump",
            timestamp = now
        )
        val original = db.transactionDao().getAllOnce().first { it.id == txId }

        repo.updateTransaction(
            existing = original,
            newType = TransactionType.EXPENSE,
            newAmountMinor = 320_00L,
            newAccountId = accId,
            newToAccountId = null,
            newCategoryId = catId,
            newMemberId = null,
            newNote = "Petrol Pump Updated",
            newTimestamp = now
        )

        val allAfter = db.transactionDao().getAllOnce()
        assertEquals(1, allAfter.size)
        assertEquals(txId, allAfter.first().id)
        assertEquals(320_00L, allAfter.first().amountMinor)
        assertEquals("Petrol Pump Updated", allAfter.first().note)

        val audits = db.transactionDao().getAllAuditOnce()
        assertTrue(audits.any { it.transactionId == txId && it.action == "UPDATE" })
    }

    @Test
    fun `soft delete with reason rejects short reason and records audit trail`() = runBlocking {
        val accId = repo.createAccount(
            name = "Cash",
            type = AccountType.CASH,
            scope = AccountScope.PERSONAL,
            currency = "PKR",
            openingBalanceMinor = 500_000L
        )
        val now = System.currentTimeMillis()
        val txId = repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 150_00L,
            accountId = accId,
            toAccountId = null,
            categoryId = null,
            memberId = null,
            note = "Wrong bill entry",
            timestamp = now
        )
        val tx = db.transactionDao().getAllOnce().first { it.id == txId }

        // Reject blank / too short reason
        try {
            repo.softDeleteTransactionWithReason(tx, "  ")
            fail("Expected IllegalArgumentException for blank deletion reason")
        } catch (_: IllegalArgumentException) {
            // expected
        }

        // Valid deletion reason succeeds
        repo.softDeleteTransactionWithReason(tx, "Entered by mistake")
        val deletedTx = db.transactionDao().getAllOnce().first { it.id == txId }
        assertTrue(deletedTx.isDeleted)
        assertNotNull(deletedTx.deletedAt)

        // Balance is restored when transaction is deleted
        val balances = FinanceRepository.computeAccountBalances(
            db.accountDao().getAllOnce(),
            db.transactionDao().getAllOnce(),
            db.phase2Dao().getAllLoansOnce()
        )
        assertEquals(500_000L, balances[accId])

        // Audit record preserves reason and ID
        val audit = db.transactionDao().getAllAuditOnce()
            .firstOrNull { it.transactionId == txId && it.action == "SOFT_DELETE" }
        assertNotNull(audit)
        assertTrue(audit!!.summary.contains("Entered by mistake"))
        assertTrue(audit.summary.contains("#TX-$txId"))
    }

    // --- 3. Ledger Design Customization & Persistence ---

    @Test
    fun `ledger design JSON round-trips all 7 presets and persists in DataStore without affecting Room`() = runBlocking {
        assertEquals(7, LedgerStylePreset.entries.size)

        for (preset in LedgerStylePreset.entries) {
            val config = LedgerDesignConfig.forPreset(preset)
            val parsed = LedgerDesignConfig.fromJson(config.toJson())
            assertEquals(config, parsed)
        }

        val custom = LedgerDesignConfig(
            preset = LedgerStylePreset.TABLE_VIEW,
            cardStyle = LedgerCardStyle.ELEVATED,
            rowSpacing = LedgerRowSpacing.SPACIOUS,
            amountTone = LedgerAmountTone.PRIMARY_BLUE,
            dateStyle = LedgerDateStyle.DATE_AND_TIME,
            iconSize = LedgerIconSize.LARGE,
            cornerStyle = LedgerCornerStyle.SQUARE,
            appearanceMode = LedgerAppearanceMode.DARK
        )

        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.setLedgerDesign(custom)
        assertEquals(custom, prefsRepo.preferencesFlow.first().ledgerDesign)

        // Reset restores default cleanly
        prefsRepo.resetLedgerDesign()
        assertEquals(LedgerDesignConfig(), prefsRepo.preferencesFlow.first().ledgerDesign)
    }

    @Test
    fun `all 7 ledger style presets keep readable text contrast in light and dark modes`() {
        val lightFin = resolveBatvioTheme(AppThemePreset.CLASSIC_BLUE, ThemeMode.LIGHT, null, false).financeColors
        val darkFin = resolveBatvioTheme(AppThemePreset.DARK_PREMIUM, ThemeMode.DARK, null, true).financeColors

        for (preset in LedgerStylePreset.entries) {
            val cfg = LedgerDesignConfig.forPreset(preset)
            val vLight = resolveLedgerVisuals(cfg, lightFin, lightFin.deepBlue)
            val vDark = resolveLedgerVisuals(cfg, darkFin, darkFin.deepBlue)

            assertTrue(
                "Primary text contrast failed in light for ${preset.id}",
                ThemeColorUtils.contrastRatio(vLight.textPrimary, vLight.cardColor) >= 4.5
            )
            assertTrue(
                "Primary text contrast failed in dark for ${preset.id}",
                ThemeColorUtils.contrastRatio(vDark.textPrimary, vDark.cardColor) >= 4.5
            )
        }
    }

    // --- 4. Family Member Relationship Icons & Cross-Member Ledger Isolation ---

    @Test
    fun `family relation icon mapper resolves English and Urdu relationships`() {
        assertEquals(FamilyRelationType.FATHER, FamilyRelationType.fromRelationship("Father"))
        assertEquals(FamilyRelationType.FATHER, FamilyRelationType.fromRelationship("والد"))
        assertEquals(FamilyRelationType.MOTHER, FamilyRelationType.fromRelationship("Mother"))
        assertEquals(FamilyRelationType.MOTHER, FamilyRelationType.fromRelationship("امی"))
        assertEquals(FamilyRelationType.BROTHER, FamilyRelationType.fromRelationship("Brother"))
        assertEquals(FamilyRelationType.BROTHER, FamilyRelationType.fromRelationship("بھائی"))
        assertEquals(FamilyRelationType.SISTER, FamilyRelationType.fromRelationship("Sister"))
        assertEquals(FamilyRelationType.SISTER, FamilyRelationType.fromRelationship("بہن"))
        assertEquals(FamilyRelationType.HUSBAND, FamilyRelationType.fromRelationship("Husband"))
        assertEquals(FamilyRelationType.HUSBAND, FamilyRelationType.fromRelationship("شوہر"))
        assertEquals(FamilyRelationType.WIFE, FamilyRelationType.fromRelationship("Wife"))
        assertEquals(FamilyRelationType.WIFE, FamilyRelationType.fromRelationship("بیوی"))
        assertEquals(FamilyRelationType.SON, FamilyRelationType.fromRelationship("Son"))
        assertEquals(FamilyRelationType.SON, FamilyRelationType.fromRelationship("بیٹا"))
        assertEquals(FamilyRelationType.DAUGHTER, FamilyRelationType.fromRelationship("Daughter"))
        assertEquals(FamilyRelationType.DAUGHTER, FamilyRelationType.fromRelationship("بیٹی"))
        assertEquals(FamilyRelationType.OTHER, FamilyRelationType.fromRelationship("Cousin"))
        assertEquals(FamilyRelationType.OTHER, FamilyRelationType.fromRelationship(""))
    }

    @Test
    fun `member statement strictly isolates transactions per family member`() {
        val acc = AccountEntity(
            id = 1L,
            name = "Main Cash",
            type = AccountType.CASH,
            scope = AccountScope.PERSONAL,
            openingBalanceMinor = 500_000L
        )
        val father = FamilyMemberEntity(id = 10L, name = "Tariq", relationship = "Father")
        val mother = FamilyMemberEntity(id = 20L, name = "Sadia", relationship = "Mother")
        val now = System.currentTimeMillis()

        val txs = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.EXPENSE,
                amountMinor = 50_000L,
                accountId = 1L,
                memberId = 10L,
                note = "Father medicine",
                timestamp = now - 2000L
            ),
            TransactionEntity(
                id = 2L,
                type = TransactionType.INCOME,
                amountMinor = 20_000L,
                accountId = 1L,
                memberId = 10L,
                note = "From Father",
                timestamp = now - 1000L
            ),
            TransactionEntity(
                id = 3L,
                type = TransactionType.EXPENSE,
                amountMinor = 90_000L,
                accountId = 1L,
                memberId = 20L,
                note = "Mother grocery",
                timestamp = now
            )
        )

        val fatherReport = FinanceAnalytics.computeMemberStatement(
            member = father,
            startMillis = null,
            endMillis = null,
            accounts = listOf(acc),
            transactions = txs,
            splits = emptyList(),
            loans = emptyList()
        )
        val motherReport = FinanceAnalytics.computeMemberStatement(
            member = mother,
            startMillis = null,
            endMillis = null,
            accounts = listOf(acc),
            transactions = txs,
            splits = emptyList(),
            loans = emptyList()
        )

        assertEquals(2, fatherReport.entries.size)
        assertTrue(fatherReport.entries.none { it.txId == 3L })
        assertEquals(50_000L, fatherReport.totalPaidMinor)
        assertEquals(20_000L, fatherReport.totalReceivedMinor)

        assertEquals(1, motherReport.entries.size)
        assertTrue(motherReport.entries.all { it.txId == 3L })
        assertEquals(90_000L, motherReport.totalPaidMinor)
        assertEquals(0L, motherReport.totalReceivedMinor)
        assertFalse(fatherReport.entries.any { f -> motherReport.entries.any { m -> m.txId == f.txId } })
    }
}
