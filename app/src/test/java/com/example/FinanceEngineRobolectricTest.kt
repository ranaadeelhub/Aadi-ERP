package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryType
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.LoanDirection
import com.example.data.db.RecurrenceFrequency
import com.example.data.db.TransactionType
import com.example.data.repo.FinanceRepository
import com.example.data.repo.SplitInput
import com.example.data.security.SecurityManager
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinanceEngineRobolectricTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository
    private lateinit var backup: BackupManager

    @Before
    fun setup() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FinanceRepository(db)
        backup = BackupManager(db)
        repo.ensureSeeded()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `accounts opening balance income expense transfer with fee and edit delete restore accuracy`() = runTest {
        val cashId = repo.createAccount("Cash", AccountType.CASH, AccountScope.PERSONAL, "PKR", 100_000L) // Rs. 1,000
        val bankId = repo.createAccount("Bank", AccountType.BANK, AccountScope.PERSONAL, "PKR", 500_000L) // Rs. 5,000

        // Income Rs. 2,000 -> Bank
        val incId = repo.recordTransaction(
            type = TransactionType.INCOME,
            amountMinor = 200_000L,
            accountId = bankId,
            categoryId = 1L,
            note = "Salary bonus"
        )
        // Expense Rs. 350 -> Cash
        val expId = repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 35_000L,
            accountId = cashId,
            categoryId = 101L,
            note = "Milk and bread"
        )
        // Transfer Rs. 1,000 Bank -> Cash with Rs. 25 fee
        repo.recordTransaction(
            type = TransactionType.TRANSFER,
            amountMinor = 100_000L,
            accountId = bankId,
            toAccountId = cashId,
            note = "ATM withdrawal",
            transferFeeMinor = 2_500L
        )

        var accounts = db.accountDao().getAllOnce()
        var txs = db.transactionDao().getAllOnce()
        var loans = db.phase2Dao().getAllLoansOnce()
        var balances = FinanceRepository.computeAccountBalances(accounts, txs, loans)

        // Cash: 1000 - 350 + 1000 = 1650 (165_000)
        assertEquals(165_000L, balances[cashId])
        // Bank: 5000 + 2000 - 1000 - 25 fee = 5975 (597_500)
        assertEquals(597_500L, balances[bankId])

        // Verify transfers do not inflate income or expense; only fee is expense
        val totalIncome = txs.filter { !it.isDeleted && it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        val totalExpense = txs.filter { !it.isDeleted && it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        assertEquals(200_000L, totalIncome)
        assertEquals(37_500L, totalExpense)

        // Edit expense Rs. 350 -> Rs. 450
        val expTx = db.transactionDao().getById(expId)!!
        repo.updateTransaction(
            existing = expTx,
            newType = TransactionType.EXPENSE,
            newAmountMinor = 45_000L,
            newAccountId = cashId,
            newToAccountId = null,
            newCategoryId = 101L,
            newMemberId = null,
            newNote = "Milk, bread, eggs",
            newTimestamp = expTx.timestamp
        )
        balances = FinanceRepository.computeAccountBalances(accounts, db.transactionDao().getAllOnce(), loans)
        assertEquals(155_000L, balances[cashId])

        // Soft-delete income and verify balance reverts, then restore it
        val incTx = db.transactionDao().getById(incId)!!
        repo.softDeleteTransaction(incTx)
        balances = FinanceRepository.computeAccountBalances(accounts, db.transactionDao().getAllOnce(), loans)
        assertEquals(397_500L, balances[bankId])

        repo.restoreTransaction(incTx)
        balances = FinanceRepository.computeAccountBalances(accounts, db.transactionDao().getAllOnce(), loans)
        assertEquals(597_500L, balances[bankId])
    }

    @Test
    fun `family expense splitting and member monthly budget calculation`() = runTest {
        val cashId = repo.createAccount("Cash", AccountType.CASH, AccountScope.PERSONAL, "PKR", 500_000L)
        val aliId = repo.saveFamilyMember(FamilyMemberEntity(name = "Ali", relationship = "Father"))
        val saraId = repo.saveFamilyMember(FamilyMemberEntity(name = "Sara", relationship = "Mother"))

        repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 100_000L,
            accountId = cashId,
            categoryId = 101L,
            note = "Monthly grocery split",
            splits = listOf(SplitInput(aliId, 60_000L), SplitInput(saraId, 40_000L))
        )

        val monthKey = DateFormatUtil.monthKey()
        val spending = FinanceRepository.computeMemberMonthlySpending(
            monthKey,
            db.transactionDao().getAllOnce(),
            db.transactionDao().getAllSplitsOnce()
        )
        assertEquals(60_000L, spending[aliId])
        assertEquals(40_000L, spending[saraId])
    }

    @Test
    fun `loans repayments bills installments committees and recurring anti duplication`() = runTest {
        val bankId = repo.createAccount("Bank", AccountType.BANK, AccountScope.PERSONAL, "PKR", 1_000_000L) // Rs. 10,000

        // Lend Rs. 2,000 -> Bank drops to 8,000
        val loanId = repo.createLoan("Bilal", LoanDirection.LENT, 200_000L, bankId, null, "Short loan")
        var bal = FinanceRepository.computeAccountBalances(
            db.accountDao().getAllOnce(),
            db.transactionDao().getAllOnce(),
            db.phase2Dao().getAllLoansOnce()
        )[bankId]
        assertEquals(800_000L, bal)

        // Partial repayment Rs. 750 -> Bank rises to 8,750, remaining loan 1,250
        repo.recordLoanRepayment(loanId, 75_000L, bankId, "First part")
        val updatedLoan = db.phase2Dao().getLoanById(loanId)!!
        assertEquals(125_000L, updatedLoan.principalMinor - updatedLoan.paidMinor)
        bal = FinanceRepository.computeAccountBalances(
            db.accountDao().getAllOnce(),
            db.transactionDao().getAllOnce(),
            db.phase2Dao().getAllLoansOnce()
        )[bankId]
        assertEquals(875_000L, bal)

        // Committee contribution + payout
        val comId = repo.addCommittee("Home Bisi", 50_000L, 4, 1, "Family")
        repo.payCommitteeContribution(comId, bankId) // -500
        repo.receiveCommitteePayout(comId, bankId) // +2000
        bal = FinanceRepository.computeAccountBalances(
            db.accountDao().getAllOnce(),
            db.transactionDao().getAllOnce(),
            db.phase2Dao().getAllLoansOnce()
        )[bankId]
        assertEquals(1_025_000L, bal)

        // Recurring rule anti-duplication
        val now = System.currentTimeMillis()
        repo.addRecurringRule("Internet", TransactionType.EXPENSE, 25_000L, bankId, 102L, null, RecurrenceFrequency.MONTHLY, now - 1000L)
        val run1 = repo.processDueRecurringRules(now)
        val run2 = repo.processDueRecurringRules(now)
        assertEquals(1, run1)
        assertEquals(0, run2)
    }

    @Test
    fun `json encrypted and csv backup export import with duplicate detection`() = runTest {
        val cashId = repo.createAccount("Cash", AccountType.CASH, AccountScope.PERSONAL, "PKR", 50_000L)
        repo.recordTransaction(
            type = TransactionType.EXPENSE,
            amountMinor = 12_500L,
            accountId = cashId,
            categoryId = 101L,
            note = "Backup test item"
        )

        val json = backup.exportFullJson()
        val encrypted = backup.exportEncrypted("Secret123!")
        val csv = backup.exportTransactionsCsv()

        // Merging same JSON skips duplicate transaction
        val mergeJsonSummary = backup.importFullJson(json, replaceExisting = false)
        assertEquals(0, mergeJsonSummary.transactionsImported)
        assertEquals(1, mergeJsonSummary.duplicatesSkipped)

        // Merging same CSV skips duplicate transaction
        val mergeCsvSummary = backup.importTransactionsCsv(csv, "PKR")
        assertEquals(0, mergeCsvSummary.transactionsImported)
        assertEquals(1, mergeCsvSummary.duplicatesSkipped)

        // Replace with encrypted backup restores cleanly
        val replaceSummary = backup.importEncrypted(encrypted, "Secret123!", replaceExisting = true)
        assertEquals(1, replaceSummary.transactionsImported)
    }

    @Test
    fun `pin hashing verification and money formatting`() {
        val salt = SecurityManager.generateSaltBase64()
        val hash = SecurityManager.hashPin("4829", salt)
        assertTrue(SecurityManager.verifyPin("4829", hash, salt))
        assertFalse(SecurityManager.verifyPin("0000", hash, salt))
        assertEquals("Rs. 1,500", MoneyFormat.format(150_000L, "PKR"))
        assertEquals(12345L, MoneyFormat.parseToMinor("123.45"))
    }
}
