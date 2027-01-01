package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.business.db.BusinessDatabase
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.SaleEntity
import com.example.business.repo.BusinessRepository
import com.example.business.ui.BusinessUiState
import com.example.data.backup.UnifiedAppBackupManager
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionAuditEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.FinanceRepository
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.FinanceUiState
import com.example.ui.components.MandatoryDeleteReasonDialog
import com.example.ui.screens.TrashFolderScreen
import com.example.ui.theme.FamilyFinanceTheme
import com.example.util.AppSoundEffect
import com.example.util.AppSoundEvent
import com.example.util.SoundEffectsEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class TrashSoundAndNoCodeBackupRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var appDb: AppDatabase
    private lateinit var bizDb: BusinessDatabase
    private lateinit var financeRepo: FinanceRepository
    private lateinit var bizRepo: BusinessRepository
    private lateinit var prefsRepo: UserPreferencesRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        appDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        bizDb = Room.inMemoryDatabaseBuilder(context, BusinessDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        financeRepo = FinanceRepository(appDb)
        bizRepo = BusinessRepository(bizDb)
        prefsRepo = UserPreferencesRepository(context)
        runBlocking {
            financeRepo.ensureSeeded()
            bizRepo.ensureSeeded()
        }
    }

    @After
    fun tearDown() {
        appDb.close()
        bizDb.close()
    }

    @Test
    fun `direct json export and import works without any passphrase`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val manager = UnifiedAppBackupManager(context, appDb, bizDb, prefsRepo)

        val accountId = financeRepo.createAccount(
            name = "Cash Wallet",
            type = AccountType.CASH,
            scope = AccountScope.PERSONAL,
            currency = "PKR",
            openingBalanceMinor = 5000_00L,
        )
        val catId = appDb.categoryDao().getAllOnce().first().id
        financeRepo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 250_00L,
            accountId = accountId,
            toAccountId = null,
            categoryId = catId,
            memberId = null,
            note = "NoCode Backup Test",
            timestamp = System.currentTimeMillis(),
            transferFeeMinor = 0L,
            splits = emptyList(),
            receiptUri = null,
        )

        val json = manager.exportUnifiedJson()
        assertTrue("Exported JSON should start with {", json.trim().startsWith("{"))
        assertFalse("Exported JSON must not require FFBAK1 encryption header", json.startsWith("FFBAK1:"))

        val result = manager.importUnifiedJson(json, replaceExisting = true)
        assertTrue("Imported personal tx count should be >= 1", result.personal.transactionsImported >= 1)
        val restored = appDb.transactionDao().getAllOnce().any { it.note == "NoCode Backup Test" }
        assertTrue("Restored transaction should exist after password-free import", restored)
    }

    @Test
    fun `sound effects list provides 7 selectable presets and valid pcm audio`() {
        val presets = AppSoundEffect.selectablePresets
        assertEquals(7, presets.size)
        assertEquals(AppSoundEffect.SOFT_POP, AppSoundEffect.fromId(null))
        assertEquals(AppSoundEffect.CASH_DING, AppSoundEffect.fromId("cash_ding"))

        presets.filter { it != AppSoundEffect.OFF }.forEach { preset ->
            AppSoundEvent.entries.forEach { event ->
                val pcm = SoundEffectsEngine.synthesize(preset, event)
                assertTrue("Expected PCM samples for $preset/$event", pcm.isNotEmpty())
            }
        }
        assertEquals(0, SoundEffectsEngine.synthesize(AppSoundEffect.OFF, AppSoundEvent.TAP).size)
    }

    @Test
    fun `mandatory delete reason dialog blocks short input and submits valid reason`() {
        var submittedReason: String? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    MandatoryDeleteReasonDialog(
                        title = "Delete Transaction",
                        itemSummary = "Groceries • PKR 500",
                        isUrdu = false,
                        minLength = 4,
                        onConfirm = { submittedReason = it },
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mandatory_delete_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("mandatory_delete_reason_input").performTextInput("ab")
        composeRule.onNodeWithTag("mandatory_delete_confirm_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("mandatory_delete_reason_input").performTextInput("cd wrong")
        composeRule.onNodeWithTag("mandatory_delete_confirm_button").assertIsEnabled().performClick()
        assertEquals("abcd wrong", submittedReason)
    }

    @Test
    fun `family member and business trash restore and permanent delete work cleanly`() = runBlocking {
        // Family member soft delete -> restore -> soft delete -> permanent purge
        val memberId = financeRepo.saveFamilyMember(
            FamilyMemberEntity(name = "Bilal", relationship = "Brother", monthlyBudgetMinor = 0L)
        )
        financeRepo.softDeleteFamilyMember(memberId, "Moved out of house")
        val deletedMember = appDb.familyMemberDao().getById(memberId)
        assertNotNull(deletedMember)
        assertTrue(deletedMember!!.isDeleted)
        assertEquals("Moved out of house", deletedMember.deletionReason)

        financeRepo.restoreFamilyMember(deletedMember)
        assertFalse(appDb.familyMemberDao().getById(memberId)!!.isDeleted)

        financeRepo.softDeleteFamilyMember(memberId, "Duplicate entry")
        financeRepo.purgeFamilyMember(appDb.familyMemberDao().getById(memberId)!!)
        assertNull(appDb.familyMemberDao().getById(memberId))

        // Business ledger void -> purge (never touches non-voided entries)
        val bizId = bizDb.profileDao().getAllProfilesOnce().first().id
        val accId = bizDb.accountDao().getAllOnce(bizId).first().id
        val activeEntryId = bizDb.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
                type = BusinessLedgerType.BUSINESS_EXPENSE,
                amountMinor = 500_00L,
                accountId = accId,
                description = "Active Utility Bill",
                timestamp = System.currentTimeMillis(),
            )
        )
        val voidEntryId = bizDb.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
                type = BusinessLedgerType.BUSINESS_EXPENSE,
                amountMinor = 100_00L,
                accountId = accId,
                description = "Wrong Expense",
                timestamp = System.currentTimeMillis(),
            )
        )
        bizRepo.voidLedgerEntry(voidEntryId, "Entered by mistake")
        assertTrue(bizDb.ledgerDao().getById(voidEntryId)!!.isVoided)

        bizRepo.emptyBusinessTrash(bizId)
        assertNull("Voided entry should be purged", bizDb.ledgerDao().getById(voidEntryId))
        assertNotNull("Active entry must remain untouched", bizDb.ledgerDao().getById(activeEntryId))
    }

    @Test
    fun `trash folder screen displays reasons and triggers restore and permanent delete`() {
        var restoredTx: TransactionEntity? = null
        var purgedTx: TransactionEntity? = null
        val tx = TransactionEntity(
            id = 42L,
            type = TransactionType.EXPENSE,
            amountMinor = 1200_00L,
            accountId = 1L,
            toAccountId = null,
            categoryId = 1L,
            memberId = null,
            note = "Tea Shop",
            timestamp = 1700000000000L,
            isDeleted = true,
            deletedAt = 1700000100000L,
        )
        val audit = TransactionAuditEntity(
            id = 1L,
            transactionId = 42L,
            action = "SOFT_DELETE",
            summary = "Deleted #TX-42 • EXPENSE: Tea Shop • Reason: Duplicate bill entered",
            previousAmountMinor = 1200_00L,
            newAmountMinor = 0L,
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    TrashFolderScreen(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true),
                            deletedTransactions = listOf(tx),
                            auditLog = listOf(audit),
                        ),
                        bizState = BusinessUiState(
                            voidedSales = listOf(
                                SaleEntity(
                                    id = 7L,
                                    invoiceNumber = "INV-7",
                                    customerNameSnapshot = "Walk-in",
                                    saleDateMillis = 1700000000000L,
                                    description = "Sale Item",
                                    unitPriceMinor = 5000_00L,
                                    totalAmountMinor = 5000_00L,
                                    isVoided = true,
                                )
                            )
                        ),
                        onRestoreTransaction = { restoredTx = it },
                        onPurgeTransaction = { purgedTx = it },
                        onRestoreMember = {},
                        onPurgeMember = {},
                        onRestoreBizSale = {},
                        onPurgeBizSale = {},
                        onRestoreBizPurchase = {},
                        onPurgeBizPurchase = {},
                        onRestoreBizLedger = {},
                        onPurgeBizLedger = {},
                        onEmptyAllTrash = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Tea Shop").assertIsDisplayed()
        composeRule.onNodeWithText("Reason: Duplicate bill entered").assertIsDisplayed()
        composeRule.onNodeWithTag("trash_restore_tx_42").performClick()
        assertEquals(42L, restoredTx?.id)

        composeRule.onNodeWithTag("trash_purge_tx_42").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trash_confirm_purge_button").performClick()
        assertEquals(42L, purgedTx?.id)
    }
}
