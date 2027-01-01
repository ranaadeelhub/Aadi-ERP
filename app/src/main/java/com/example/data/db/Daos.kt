package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isArchived ASC, id ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY id ASC")
    suspend fun getAllOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)
}

@Dao
interface FamilyMemberDao {
    @Query("SELECT * FROM family_members ORDER BY id ASC")
    fun observeAll(): Flow<List<FamilyMemberEntity>>

    @Query("SELECT * FROM family_members WHERE isDeleted = 0 ORDER BY id ASC")
    fun observeActive(): Flow<List<FamilyMemberEntity>>

    @Query("SELECT * FROM family_members WHERE isDeleted = 1 ORDER BY deletedAt DESC, id DESC")
    fun observeDeleted(): Flow<List<FamilyMemberEntity>>

    @Query("SELECT * FROM family_members ORDER BY id ASC")
    suspend fun getAllOnce(): List<FamilyMemberEntity>

    @Query("SELECT * FROM family_members WHERE id = :id")
    suspend fun getById(id: Long): FamilyMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(member: FamilyMemberEntity): Long

    @Update
    suspend fun update(member: FamilyMemberEntity)

    @Query("UPDATE family_members SET isDeleted = 1, deletedAt = :deletedAt, deletionReason = :reason WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long, reason: String)

    @Query("UPDATE family_members SET isDeleted = 0, deletedAt = NULL, deletionReason = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM family_members WHERE id = :id")
    suspend fun purge(id: Long)

    @Delete
    suspend fun delete(member: FamilyMemberEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isCustom ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustom(id: Long)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY timestamp DESC, id DESC")
    fun observeActive(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 1 ORDER BY deletedAt DESC, id DESC")
    fun observeDeleted(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE dedupeKey = :key LIMIT 1")
    suspend fun findByDedupeKey(key: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tx: TransactionEntity): Long

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("UPDATE transactions SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    @Query("UPDATE transactions SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun purge(id: Long)

    @Query("SELECT * FROM transaction_splits")
    fun observeAllSplits(): Flow<List<TransactionSplitEntity>>

    @Query("SELECT * FROM transaction_splits")
    suspend fun getAllSplitsOnce(): List<TransactionSplitEntity>

    @Query("SELECT * FROM transaction_splits WHERE transactionId = :txId")
    suspend fun getSplitsForTransaction(txId: Long): List<TransactionSplitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<TransactionSplitEntity>)

    @Query("DELETE FROM transaction_splits WHERE transactionId = :txId")
    suspend fun deleteSplitsForTransaction(txId: Long)

    @Query("SELECT * FROM transaction_audit ORDER BY timestamp DESC, id DESC LIMIT 200")
    fun observeAuditLog(): Flow<List<TransactionAuditEntity>>

    @Query("SELECT * FROM transaction_audit ORDER BY timestamp DESC, id DESC")
    suspend fun getAllAuditOnce(): List<TransactionAuditEntity>

    @Insert
    suspend fun insertAudit(audit: TransactionAuditEntity)

    @Query("SELECT * FROM attachments")
    fun observeAllAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments")
    suspend fun getAllAttachmentsOnce(): List<AttachmentEntity>

    @Insert
    suspend fun insertAttachment(attachment: AttachmentEntity): Long

    @Query("DELETE FROM attachments WHERE transactionId = :txId")
    suspend fun deleteAttachmentsForTransaction(txId: Long)
}

@Dao
interface BudgetGoalDao {
    @Query("SELECT * FROM budgets ORDER BY monthKey DESC, scope ASC")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgetsOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity): Long

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudget(id: Long)

    @Query("SELECT * FROM savings_goals ORDER BY isEmergencyFund DESC, id DESC")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllGoalsOnce(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getGoalById(id: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoal(id: Long)
}

@Dao
interface Phase2Dao {
    // Loans
    @Query("SELECT * FROM loans ORDER BY id DESC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans")
    suspend fun getAllLoansOnce(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getLoanById(id: Long): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEntity): Long

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoanById(id: Long)

    @Query("SELECT * FROM loan_repayments ORDER BY timestamp DESC")
    fun observeRepayments(): Flow<List<LoanRepaymentEntity>>

    @Query("SELECT * FROM loan_repayments")
    suspend fun getAllRepaymentsOnce(): List<LoanRepaymentEntity>

    @Insert
    suspend fun insertRepayment(repayment: LoanRepaymentEntity): Long

    // Bills
    @Query("SELECT * FROM bills ORDER BY isPaid ASC, dueDateMillis ASC")
    fun observeBills(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills")
    suspend fun getAllBillsOnce(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getBillById(id: Long): BillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity): Long

    @Update
    suspend fun updateBill(bill: BillEntity)

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun deleteBill(id: Long)

    // Installments
    @Query("SELECT * FROM installments ORDER BY nextPaymentDateMillis ASC")
    fun observeInstallments(): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments")
    suspend fun getAllInstallmentsOnce(): List<InstallmentEntity>

    @Query("SELECT * FROM installments WHERE id = :id")
    suspend fun getInstallmentById(id: Long): InstallmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallment(item: InstallmentEntity): Long

    @Update
    suspend fun updateInstallment(item: InstallmentEntity)

    @Query("DELETE FROM installments WHERE id = :id")
    suspend fun deleteInstallmentById(id: Long)

    // Committees
    @Query("SELECT * FROM committees ORDER BY id DESC")
    fun observeCommittees(): Flow<List<CommitteeEntity>>

    @Query("SELECT * FROM committees")
    suspend fun getAllCommitteesOnce(): List<CommitteeEntity>

    @Query("SELECT * FROM committees WHERE id = :id")
    suspend fun getCommitteeById(id: Long): CommitteeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommittee(committee: CommitteeEntity): Long

    @Update
    suspend fun updateCommittee(committee: CommitteeEntity)

    @Query("DELETE FROM committees WHERE id = :id")
    suspend fun deleteCommitteeById(id: Long)

    @Query("SELECT * FROM committee_payments ORDER BY timestamp DESC")
    fun observeCommitteePayments(): Flow<List<CommitteePaymentEntity>>

    @Query("SELECT * FROM committee_payments")
    suspend fun getAllCommitteePaymentsOnce(): List<CommitteePaymentEntity>

    @Insert
    suspend fun insertCommitteePayment(payment: CommitteePaymentEntity): Long

    // Recurring
    @Query("SELECT * FROM recurring_rules ORDER BY nextRunMillis ASC")
    fun observeRecurringRules(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE isActive = 1 AND nextRunMillis <= :nowMillis")
    suspend fun getDueRecurringRules(nowMillis: Long): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules")
    suspend fun getAllRecurringOnce(): List<RecurringRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringRule(rule: RecurringRuleEntity): Long

    @Update
    suspend fun updateRecurringRule(rule: RecurringRuleEntity)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteRecurringRule(id: Long)

    // Assets & Liabilities
    @Query("SELECT * FROM assets_liabilities ORDER BY kind ASC, valueMinor DESC")
    fun observeAssetsLiabilities(): Flow<List<AssetLiabilityEntity>>

    @Query("SELECT * FROM assets_liabilities")
    suspend fun getAllAssetsLiabilitiesOnce(): List<AssetLiabilityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssetLiability(item: AssetLiabilityEntity): Long

    @Update
    suspend fun updateAssetLiability(item: AssetLiabilityEntity)

    @Query("DELETE FROM assets_liabilities WHERE id = :id")
    suspend fun deleteAssetLiability(id: Long)
}
