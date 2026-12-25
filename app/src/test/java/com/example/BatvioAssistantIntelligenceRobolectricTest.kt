package com.example

import com.example.assistant.AssistantBusinessSnapshot
import com.example.assistant.AssistantConversationContext
import com.example.assistant.AssistantLanguage
import com.example.assistant.AssistantLedgerSnapshot
import com.example.assistant.AssistantProfileType
import com.example.assistant.BatvioSmartAssistantEngine
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessCategoryEntity
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.CustomerEntity
import com.example.business.db.InvoiceStatus
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.db.SupplierEntity
import com.example.business.repo.CustomerSummary
import com.example.business.repo.SupplierSummary
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.BudgetEntity
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.util.DateFormatUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioAssistantIntelligenceRobolectricTest {

    private val nowMillis: Long = Calendar.getInstance().apply {
        set(2026, Calendar.MAY, 15, 14, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val lastMonthMillis: Long = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.MONTH, -1)
        set(Calendar.DAY_OF_MONTH, 10)
    }.timeInMillis

    private fun buildPersonalSnapshot(): AssistantLedgerSnapshot {
        val monthKey = DateFormatUtil.monthKey(nowMillis)
        val cash = AccountEntity(
            id = 1, name = "Cash Wallet", type = AccountType.CASH, scope = AccountScope.PERSONAL,
            currency = "PKR", openingBalanceMinor = 20_000_00L
        )
        val bank = AccountEntity(
            id = 2, name = "Meezan Bank", type = AccountType.BANK, scope = AccountScope.PERSONAL,
            currency = "PKR", openingBalanceMinor = 80_000_00L
        )
        val jc = AccountEntity(
            id = 3, name = "JazzCash", type = AccountType.JAZZCASH, scope = AccountScope.PERSONAL,
            currency = "PKR", openingBalanceMinor = 5_000_00L
        )
        val ep = AccountEntity(
            id = 4, name = "Easypaisa", type = AccountType.EASYPAISA, scope = AccountScope.PERSONAL,
            currency = "PKR", openingBalanceMinor = 3_000_00L
        )
        val cats = listOf(
            CategoryEntity(id = 10, name = "Food", nameUrdu = "کھانا", type = CategoryType.EXPENSE),
            CategoryEntity(id = 11, name = "Transport", nameUrdu = "ٹرانسپورٹ", type = CategoryType.EXPENSE),
            CategoryEntity(id = 12, name = "Shopping", nameUrdu = "خریداری", type = CategoryType.EXPENSE),
            CategoryEntity(id = 13, name = "Salary", nameUrdu = "تنخواہ", type = CategoryType.INCOME),
        )
        val txs = listOf(
            // Today income: Rs. 15,000
            TransactionEntity(id = 1, type = TransactionType.INCOME, amountMinor = 15_000_00L, accountId = 2, categoryId = 13, note = "Client payment", timestamp = nowMillis),
            // This month expenses: Food = 8,000 (2 tx), Transport = 5,000, Shopping = 7,000 => total = 20,000
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amountMinor = 5_000_00L, accountId = 1, categoryId = 10, note = "Dinner", timestamp = nowMillis),
            TransactionEntity(id = 3, type = TransactionType.EXPENSE, amountMinor = 3_000_00L, accountId = 1, categoryId = 10, note = "Lunch", timestamp = nowMillis - 86_400_000L),
            TransactionEntity(id = 4, type = TransactionType.EXPENSE, amountMinor = 5_000_00L, accountId = 2, categoryId = 11, note = "Fuel & ride", timestamp = nowMillis),
            TransactionEntity(id = 5, type = TransactionType.EXPENSE, amountMinor = 7_000_00L, accountId = 2, categoryId = 12, note = "Clothes", timestamp = nowMillis),
            // Internal transfer: Rs. 10,000 (MUST NOT count as income or expense!)
            TransactionEntity(id = 6, type = TransactionType.TRANSFER, amountMinor = 10_000_00L, accountId = 2, toAccountId = 1, note = "ATM withdraw", timestamp = nowMillis),
            // Last month income: 12,000, expense: 14,000
            TransactionEntity(id = 7, type = TransactionType.INCOME, amountMinor = 12_000_00L, accountId = 2, categoryId = 13, note = "Old salary", timestamp = lastMonthMillis),
            TransactionEntity(id = 8, type = TransactionType.EXPENSE, amountMinor = 14_000_00L, accountId = 1, categoryId = 10, note = "Last month food", timestamp = lastMonthMillis),
        )
        val budgets = listOf(
            BudgetEntity(id = 1, monthKey = monthKey, scope = BudgetScope.OVERALL, targetId = null, limitMinor = 30_000_00L),
            BudgetEntity(id = 2, monthKey = monthKey, scope = BudgetScope.CATEGORY, targetId = 10L, limitMinor = 10_000_00L),
        )
        return AssistantLedgerSnapshot(
            accounts = listOf(cash, bank, jc, ep),
            transactions = txs,
            categories = cats,
            members = listOf(FamilyMemberEntity(id = 1, name = "Usman", relationship = "Brother")),
            splits = emptyList(),
            loans = emptyList(),
            repayments = emptyList(),
            defaultCurrencyCode = "PKR",
            nowMillis = nowMillis,
            budgets = budgets,
            currentMonthKey = monthKey,
            profileName = "Personal Finance",
        )
    }

    private fun buildBusinessSnapshot(): AssistantLedgerSnapshot {
        val bizId = 1L
        val cashAcc = BusinessAccountEntity(id = 10, businessId = bizId, name = "Shop Cash", type = BusinessAccountType.CASH)
        val bankAcc = BusinessAccountEntity(id = 11, businessId = bizId, name = "HBL Business", type = BusinessAccountType.BANK)
        val cust1 = CustomerEntity(id = 1, businessId = bizId, name = "Bilal Traders")
        val sup1 = SupplierEntity(id = 1, businessId = bizId, name = "Metro Wholesale")
        val catRent = BusinessCategoryEntity(id = 20, businessId = bizId, name = "Rent", nameUrdu = "کرایہ", type = BusinessCategoryType.EXPENSE)

        val sales = listOf(
            SaleEntity(id = 1, businessId = bizId, invoiceNumber = "INV-1", customerId = 1, customerNameSnapshot = "Bilal Traders", saleDateMillis = nowMillis, description = "Goods", quantity = 1.0, unitPriceMinor = 50_000_00L, totalAmountMinor = 50_000_00L, paidMinor = 30_000_00L, status = InvoiceStatus.PARTIAL),
            SaleEntity(id = 2, businessId = bizId, invoiceNumber = "INV-0", customerId = 1, customerNameSnapshot = "Bilal Traders", saleDateMillis = lastMonthMillis, description = "Old Goods", quantity = 1.0, unitPriceMinor = 40_000_00L, totalAmountMinor = 40_000_00L, paidMinor = 40_000_00L, status = InvoiceStatus.PAID),
        )
        val purchases = listOf(
            PurchaseEntity(id = 1, businessId = bizId, invoiceNumber = "PUR-1", supplierId = 1, supplierNameSnapshot = "Metro Wholesale", purchaseDateMillis = nowMillis, description = "Stock", quantity = 1.0, unitCostMinor = 25_000_00L, totalAmountMinor = 25_000_00L, paidMinor = 15_000_00L, status = InvoiceStatus.PARTIAL, receiptUri = "content://receipts/pur1.jpg"),
        )
        val ledger = listOf(
            BusinessLedgerEntryEntity(id = 1, businessId = bizId, timestamp = nowMillis, type = BusinessLedgerType.BUSINESS_EXPENSE, description = "Shop rent", accountId = 10, categoryId = 20, amountMinor = 10_000_00L),
        )
        val biz = AssistantBusinessSnapshot(
            businessId = bizId,
            businessName = "Alpha Mart",
            currencyCode = "PKR",
            accounts = listOf(cashAcc, bankAcc),
            accountBalances = mapOf(10L to 40_000_00L, 11L to 120_000_00L),
            customers = listOf(cust1),
            customerSummaries = listOf(CustomerSummary(cust1, 90_000_00L, 0L, 70_000_00L, 20_000_00L, 2, 1)),
            suppliers = listOf(sup1),
            supplierSummaries = listOf(SupplierSummary(sup1, 25_000_00L, 15_000_00L, 10_000_00L, 1, 1)),
            categories = listOf(catRent),
            sales = sales,
            purchases = purchases,
            customerPayments = emptyList(),
            supplierPayments = emptyList(),
            ledgerEntries = ledger,
            nowMillis = nowMillis,
        )
        return AssistantLedgerSnapshot(
            accounts = emptyList(),
            transactions = emptyList(),
            categories = emptyList(),
            members = emptyList(),
            splits = emptyList(),
            loans = emptyList(),
            repayments = emptyList(),
            defaultCurrencyCode = "PKR",
            nowMillis = nowMillis,
            profileName = "Business • Alpha Mart",
            businessSnapshot = biz,
        )
    }

    private fun hasUrduOrDevanagari(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' || it in '\u0900'..'\u097F' }

    @Test
    fun `all 10 required queries return accurate real data in Roman English without Urdu or Hindi script`() {
        val personal = buildPersonalSnapshot()
        val business = buildBusinessSnapshot()

        // 1. Aj meri kitni income hui?
        val r1 = BatvioSmartAssistantEngine.answerWithContext("Aj meri kitni income hui?", personal, isUrdu = true, AssistantConversationContext())
        assertTrue(r1.message.text.contains("15,000") || r1.message.summaryLines.any { it.valueText.contains("15,000") })
        assertFalse(r1.message.text.contains("25,000")) // transfer excluded
        assertFalse(hasUrduOrDevanagari(r1.message.text))
        assertEquals(AssistantLanguage.ROMAN_URDU, r1.message.responseLanguage)

        // 2. Is month mere total expenses kitne hain?
        val r2 = BatvioSmartAssistantEngine.answerWithContext("Is month mere total expenses kitne hain?", personal, isUrdu = true, r1.updatedContext)
        assertTrue(r2.message.text.contains("20,000") || r2.message.summaryLines.any { it.valueText.contains("20,000") })
        assertTrue(r2.message.text.contains("Food"))
        assertFalse(hasUrduOrDevanagari(r2.message.text))

        // 3. Mere cash aur bank account mein kitne paise hain?
        val r3 = BatvioSmartAssistantEngine.answerWithContext("Mere cash aur bank account mein kitne paise hain?", personal, isUrdu = true, r2.updatedContext)
        assertTrue(r3.message.summaryLines.any { it.label.contains("Cash Wallet") })
        assertTrue(r3.message.summaryLines.any { it.label.contains("Meezan Bank") })
        assertFalse(r3.message.summaryLines.any { it.label.contains("JazzCash") })
        assertFalse(hasUrduOrDevanagari(r3.message.text))

        // 4. Sab se zyada expense kis category mein hua?
        val r4 = BatvioSmartAssistantEngine.answerWithContext("Sab se zyada expense kis category mein hua?", personal, isUrdu = true, r2.updatedContext)
        assertTrue(r4.message.text.contains("Food"))
        assertTrue(r4.message.text.contains("8,000"))
        assertEquals("Food", r4.updatedContext.lastTopCategoryName)

        // 5. Us category ki complete transaction detail batao. (follow-up!)
        val r5 = BatvioSmartAssistantEngine.answerWithContext("Us category ki complete transaction detail batao.", personal, isUrdu = true, r4.updatedContext)
        assertTrue(r5.message.title.contains("Food"))
        assertEquals(2, r5.message.relatedTransactions.size) // Dinner & Lunch
        assertFalse(hasUrduOrDevanagari(r5.message.text))

        // 6. Pichle month aur is month ki income compare karo.
        val r6 = BatvioSmartAssistantEngine.answerWithContext("Pichle month aur is month ki income compare karo.", personal, isUrdu = true, r5.updatedContext)
        assertTrue(r6.message.summaryLines.any { it.valueText.contains("15,000") })
        assertTrue(r6.message.summaryLines.any { it.valueText.contains("12,000") })
        assertTrue(r6.message.summaryLines.any { it.valueText.contains("3,000") })

        // 7. Mere customers ke total kitne paise lene hain? (Business isolated!)
        val r7 = BatvioSmartAssistantEngine.answerWithContext("Mere customers ke total kitne paise lene hain?", business, isUrdu = true, AssistantConversationContext(lastProfile = AssistantProfileType.BUSINESS), activeProfile = AssistantProfileType.BUSINESS)
        assertTrue(r7.message.text.contains("20,000"))
        assertTrue(r7.message.text.contains("Bilal Traders"))
        assertFalse(hasUrduOrDevanagari(r7.message.text))

        // 8. Suppliers ko kitni payment deni baqi hai? (Business isolated!)
        val r8 = BatvioSmartAssistantEngine.answerWithContext("Suppliers ko kitni payment deni baqi hai?", business, isUrdu = true, r7.updatedContext, activeProfile = AssistantProfileType.BUSINESS)
        assertTrue(r8.message.text.contains("10,000"))
        assertTrue(r8.message.text.contains("Metro Wholesale"))

        // 9. Meri monthly budget ki remaining amount kitni hai?
        val r9 = BatvioSmartAssistantEngine.answerWithContext("Meri monthly budget ki remaining amount kitni hai?", personal, isUrdu = true, r6.updatedContext)
        assertTrue(r9.message.text.contains("30,000"))
        assertTrue(r9.message.text.contains("20,000"))
        assertTrue(r9.message.text.contains("10,000")) // remaining budget!

        // 10. Is report ko aur detail se samjhao. (follow-up expansion!)
        val r10 = BatvioSmartAssistantEngine.answerWithContext("Is report ko aur detail se samjhao.", personal, isUrdu = true, r6.updatedContext)
        assertTrue(r10.message.text.contains("Calculation breakdown"))
        assertFalse(hasUrduOrDevanagari(r10.message.text))
    }

    @Test
    fun `multi-turn follow-up conversation works smoothly without repeating full question`() {
        val personal = buildPersonalSnapshot()

        val t1 = BatvioSmartAssistantEngine.answerWithContext("Is month meri total income kitni hai?", personal, isUrdu = true, AssistantConversationContext())
        assertTrue(t1.message.text.contains("15,000"))

        val t2 = BatvioSmartAssistantEngine.answerWithContext("Aur expenses?", personal, isUrdu = true, t1.updatedContext)
        assertTrue(t2.message.text.contains("20,000"))

        val t3 = BatvioSmartAssistantEngine.answerWithContext("Dono ka difference batao.", personal, isUrdu = true, t2.updatedContext)
        assertTrue(t3.message.text.contains("5,000")) // 15,000 - 20,000 = -5,000

        val t4 = BatvioSmartAssistantEngine.answerWithContext("Ab pichle month se compare karo.", personal, isUrdu = true, t3.updatedContext)
        assertTrue(t4.message.summaryLines.any { it.valueText.contains("14,000") })

        val t5 = BatvioSmartAssistantEngine.answerWithContext("Aur detail se samjhao.", personal, isUrdu = true, t4.updatedContext)
        assertTrue(t5.message.text.contains("Calculation breakdown"))
        assertNotNull(t5.message.title)
    }

    @Test
    fun `typo tolerance and unclear queries clarify gently without dead-end error`() {
        val personal = buildPersonalSnapshot()

        // Heavy typos in Roman Urdu/English
        val typoReply = BatvioSmartAssistantEngine.answerWithContext("Is mnth mere expences ktni hain?", personal, isUrdu = true, AssistantConversationContext())
        assertTrue(typoReply.message.summaryLines.any { it.valueText.contains("20,000") })

        val budgtReply = BatvioSmartAssistantEngine.answerWithContext("mera budgt remianing?", personal, isUrdu = true, typoReply.updatedContext)
        assertTrue(budgtReply.message.text.contains("10,000"))

        // Unclear message gives helpful clarification & preserves context (NOT harsh "Could Not Understand Question")
        val unclear = BatvioSmartAssistantEngine.answerWithContext("hmmm okay?", personal, isUrdu = true, budgtReply.updatedContext)
        assertFalse(unclear.message.title.contains("Could Not Understand"))
        assertTrue(unclear.message.clarificationOptions.isNotEmpty())
        assertEquals("budget_summary", unclear.updatedContext.lastIntentKey)
    }

    @Test
    fun `business purchases receipts and strict profile separation work cleanly`() {
        val business = buildBusinessSnapshot()
        val r = BatvioSmartAssistantEngine.answerWithContext(
            "Purchases aur attached receipts ka status batao",
            business,
            isUrdu = true,
            AssistantConversationContext(lastProfile = AssistantProfileType.BUSINESS),
            activeProfile = AssistantProfileType.BUSINESS,
        )
        assertTrue(r.message.text.contains("1"))
        assertTrue(r.message.summaryLines.any { it.label.contains("Attached Receipts") && it.valueText.contains("1 / 1") })
        assertTrue(r.message.profileBadge.contains("Alpha Mart"))
    }
}
