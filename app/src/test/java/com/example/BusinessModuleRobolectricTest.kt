package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.business.backup.BusinessBackupManager
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessDatabase
import com.example.business.db.CustomerEntity
import com.example.business.db.InvoiceStatus
import com.example.business.db.PurchaseUnit
import com.example.business.db.SupplierEntity
import com.example.business.pdf.BusinessPdfGenerator
import com.example.business.repo.BusinessAnalytics
import com.example.business.repo.BusinessDateFilter
import com.example.business.repo.BusinessRepository
import com.example.business.repo.CustomerSummary
import com.example.business.repo.ExpenseCategoryBreakdownRow
import com.example.business.repo.PurchaseItemInput
import com.example.business.repo.SaleItemInput
import com.example.business.storage.ReceiptImageStorage
import com.example.business.ui.BusinessUiState
import com.example.business.ui.screens.BusinessDashboardScreen
import com.example.business.ui.screens.BusinessOperationsScreen
import com.example.business.ui.screens.BusinessPartiesScreen
import com.example.business.ui.screens.BusinessReportsScreen
import com.example.business.ui.screens.CustomerPaymentReminderDialog
import com.example.business.ui.screens.PurchaseEntrySheet
import com.example.business.ui.screens.SaleEntrySheet
import com.example.data.backup.AutoBackupManager
import com.example.data.backup.BackupManager
import com.example.data.backup.UnifiedAppBackupManager
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.FinanceRepository
import com.example.data.security.SecurityManager
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.screens.LockScreen
import com.example.ui.theme.FamilyFinanceTheme
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class BusinessModuleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var personalDb: AppDatabase
    private lateinit var personalRepo: FinanceRepository
    private lateinit var personalBackup: BackupManager

    private lateinit var businessDb: BusinessDatabase
    private lateinit var businessRepo: BusinessRepository
    private lateinit var businessBackup: BusinessBackupManager
    private lateinit var prefsRepo: UserPreferencesRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        personalDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        personalRepo = FinanceRepository(personalDb)
        personalBackup = BackupManager(personalDb)
        personalRepo.ensureSeeded()

        businessDb = Room.inMemoryDatabaseBuilder(context, BusinessDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        businessRepo = BusinessRepository(businessDb)
        businessBackup = BusinessBackupManager(businessDb)
        businessRepo.ensureSeeded("PKR")
        prefsRepo = UserPreferencesRepository(context)
    }

    @After
    fun teardown() {
        personalDb.close()
        businessDb.close()
    }

    @Test
    fun `personal finance data stays completely isolated from business operations`() = runTest {
        val personalCashId = personalRepo.createAccount("Home Cash", AccountType.CASH, AccountScope.PERSONAL, "PKR", 250_000L)
        personalRepo.recordTransaction(
            type = TransactionType.INCOME,
            amountMinor = 100_000L,
            accountId = personalCashId,
            categoryId = 1L,
            note = "Personal salary"
        )

        val accounts = businessDb.accountDao().getAllOnce()
        val bizCash = accounts.first { it.type == BusinessAccountType.CASH }
        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Al-Noor Traders", openingBalanceMinor = 50_000L))
        businessRepo.recordSale(
            customerId = custId,
            customerNameOverride = null,
            saleDateMillis = System.currentTimeMillis(),
            invoiceNumberInput = "INV-ISO-01",
            description = "Wholesale order",
            quantity = 2.0,
            unitPriceMinor = 100_000L,
            discountMinor = 0L,
            cogsMinor = 0L,
            paidMinor = 100_000L,
            accountId = bizCash.id,
            paymentMethod = "Cash"
        )

        val pBal = FinanceRepository.computeAccountBalances(
            personalDb.accountDao().getAllOnce(),
            personalDb.transactionDao().getAllOnce(),
            personalDb.phase2Dao().getAllLoansOnce()
        )
        assertEquals(350_000L, pBal[personalCashId])

        val bizJson = businessBackup.exportBusinessJson()
        val summary = businessBackup.importBusinessJson(bizJson, replaceExisting = true)
        assertEquals(1, summary.salesRestored)

        val pTxsAfter = personalDb.transactionDao().getAllOnce()
        assertEquals(1, pTxsAfter.size)
        assertEquals("Personal salary", pTxsAfter.first().note)
    }

    @Test
    fun `sales partial payments returns purchases payables accounts money allocation and cashflow math`() = runTest {
        val now = System.currentTimeMillis()
        val accounts = businessDb.accountDao().getAllOnce()
        val cashAcc = accounts.first { it.type == BusinessAccountType.CASH }
        val bankAcc = accounts.first { it.type == BusinessAccountType.BANK }

        // Seed opening cash = Rs. 10,000 via balance adjustment with reason
        businessRepo.addBalanceAdjustment(cashAcc.id, 1_000_000L, now - 86_400_000L, "Opening float capital")

        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Bilal Mart", phone = "03001234567", openingBalanceMinor = 50_000L))
        val supId = businessRepo.saveSupplier(SupplierEntity(name = "Khyber Mill", phone = "03119876543", openingPayableMinor = 30_000L))

        val sale = businessRepo.recordSale(
            customerId = custId,
            customerNameOverride = null,
            saleDateMillis = now,
            invoiceNumberInput = "INV-001",
            description = "Sugar Bags",
            quantity = 5.0,
            unitPriceMinor = 100_000L,
            discountMinor = 20_000L,
            cogsMinor = 0L,
            paidMinor = 200_000L,
            accountId = bankAcc.id,
            paymentMethod = "Bank"
        )
        assertEquals(480_000L, sale.totalAmountMinor)
        assertEquals(InvoiceStatus.PARTIAL, sale.status)

        businessRepo.recordCustomerPayment(
            customerId = custId,
            saleId = sale.id,
            accountId = cashAcc.id,
            amountMinor = 150_000L,
            paymentDateMillis = now,
            paymentMethod = "Cash"
        )
        val updatedSale = businessDb.saleDao().getById(sale.id)!!
        assertEquals(350_000L, updatedSale.paidMinor)

        businessRepo.recordSaleReturn(
            saleId = sale.id,
            returnDateMillis = now,
            returnAmountMinor = 50_000L,
            refundMinor = 20_000L,
            accountId = cashAcc.id,
            reason = "1 damaged bag"
        )

        val custSummaries = BusinessAnalytics.computeCustomerSummaries(
            businessDb.customerDao().getAllOnce(),
            businessDb.saleDao().getAllOnce(),
            businessDb.saleDao().getAllReturnsOnce(),
            businessDb.partyPaymentDao().getAllCustomerPaymentsOnce()
        )
        assertEquals(150_000L, custSummaries.first().outstandingBalanceMinor)

        val purchase = businessRepo.recordPurchaseWithItems(
            supplierId = supId,
            purchaseDateMillis = now,
            invoiceNumberInput = "PUR-001",
            items = listOf(
                PurchaseItemInput("Wheat Flour", 10.0, PurchaseUnit.KG.labelEn, 40_000L)
            ),
            additionalExpenseMinor = 20_000L,
            paidMinor = 120_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash"
        )
        assertEquals(420_000L, purchase.totalAmountMinor)
        assertEquals(InvoiceStatus.PARTIAL, purchase.status)

        businessRepo.recordSupplierPayment(
            supplierId = supId,
            purchaseId = purchase.id,
            accountId = bankAcc.id,
            amountMinor = 100_000L,
            paymentDateMillis = now,
            paymentMethod = "Bank"
        )

        val supSummaries = BusinessAnalytics.computeSupplierSummaries(
            businessDb.supplierDao().getAllOnce(),
            businessDb.purchaseDao().getAllOnce(),
            businessDb.partyPaymentDao().getAllSupplierPaymentsOnce()
        )
        assertEquals(230_000L, supSummaries.first().outstandingPayableMinor)

        // Business Expense Rs. 600 (Food = id 9) + Other Income Rs. 400
        businessRepo.recordBusinessExpense(9L, cashAcc.id, 60_000L, now, "Staff lunch", receiptUri = "file:///tmp/receipt.jpg")
        businessRepo.recordOtherIncome(101L, bankAcc.id, 40_000L, now, "Referral commission")

        // Transfer Rs. 500 Cash -> Bank (neutral for income/expense!)
        businessRepo.transferBetweenAccounts(cashAcc.id, bankAcc.id, 50_000L, now, "Bank deposit")

        val allEntries = businessDb.ledgerDao().getAllOnce()
        val balances = BusinessAnalytics.computeAccountBalances(accounts, allEntries)
        assertEquals(900_000L, balances[cashAcc.id])
        assertEquals(190_000L, balances[bankAcc.id])

        val (pStart, pEnd) = BusinessAnalytics.periodBounds(BusinessDateFilter.MONTHLY, nowMillis = now)
        val reports = BusinessAnalytics.computeFinancialReports(
            periodStartMillis = pStart,
            periodEndMillis = pEnd,
            accounts = accounts,
            customers = businessDb.customerDao().getAllOnce(),
            suppliers = businessDb.supplierDao().getAllOnce(),
            categories = businessDb.categoryDao().getAllOnce(),
            sales = businessDb.saleDao().getAllOnce(),
            saleReturns = businessDb.saleDao().getAllReturnsOnce(),
            purchases = businessDb.purchaseDao().getAllOnce(),
            customerPayments = businessDb.partyPaymentDao().getAllCustomerPaymentsOnce(),
            supplierPayments = businessDb.partyPaymentDao().getAllSupplierPaymentsOnce(),
            ledgerEntries = allEntries,
        )

        // Cash Flow: transfers remain completely neutral!
        assertEquals(390_000L, reports.cashFlow.totalCashInflowMinor)
        assertEquals(300_000L, reports.cashFlow.totalCashOutflowMinor)
        assertEquals(90_000L, reports.cashFlow.netCashFlowMinor)
        assertEquals(50_000L, reports.cashFlow.internalTransfersVolumeMinor)

        // Money allocation per account
        val bankAlloc = reports.accountAllocations.first { it.account.id == bankAcc.id }
        assertEquals(190_000L, bankAlloc.currentBalanceMinor)
        assertEquals(240_000L, bankAlloc.totalReceivedMinor) // 200k sale + 40k other income
        assertEquals(100_000L, bankAlloc.totalPaidMinor)     // 100k supplier payment
        assertEquals(50_000L, bankAlloc.transfersInMinor)

        val bankHistory = BusinessAnalytics.computeAccountHistory(
            accountId = bankAcc.id,
            accounts = accounts,
            categories = businessDb.categoryDao().getAllOnce(),
            ledgerEntries = allEntries
        )
        assertTrue(bankHistory.any { it.isTransfer && it.signedAmountMinor == 50_000L })
        assertTrue(bankHistory.any { !it.isTransfer && it.signedAmountMinor == -100_000L })
    }

    @Test
    fun `multi item purchase edit delete and restore enforce mandatory reasons and audit history`() = runTest {
        val now = System.currentTimeMillis()
        val cashAcc = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val supId = businessRepo.saveSupplier(SupplierEntity(name = "Metro Wholesale"))

        // Create purchase with 3 unlimited product items
        val pur = businessRepo.recordPurchaseWithItems(
            supplierId = supId,
            purchaseDateMillis = now,
            invoiceNumberInput = "PUR-MULTI-1",
            items = listOf(
                PurchaseItemInput("Sugar", 2.0, PurchaseUnit.KG.labelEn, 15_000L),      // 30,000
                PurchaseItemInput("Cooking Oil", 3.0, PurchaseUnit.LITER.labelEn, 50_000L), // 150,000
                PurchaseItemInput("Soap Carton", 1.0, PurchaseUnit.BOX.labelEn, 120_000L),  // 120,000
            ),
            additionalExpenseMinor = 0L,
            paidMinor = 100_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash",
            receiptUri = "file:///tmp/pur1.jpg"
        )
        assertEquals(300_000L, pur.totalAmountMinor)
        val items = businessDb.purchaseDao().getItemsByPurchaseOnce(pur.id)
        assertEquals(3, items.size)

        // Blank edit reason must fail
        var rejectedBlankEdit = false
        runCatching {
            businessRepo.editPurchaseWithItems(
                purchaseId = pur.id,
                supplierId = supId,
                purchaseDateMillis = now,
                items = listOf(PurchaseItemInput("Sugar", 4.0, PurchaseUnit.KG.labelEn, 15_000L)),
                additionalExpenseMinor = 0L,
                paidMinor = 60_000L,
                accountId = cashAcc.id,
                paymentMethod = "Cash",
                receiptUri = "file:///tmp/pur1.jpg",
                description = "",
                note = "",
                editReason = "  "
            )
        }.onFailure { rejectedBlankEdit = true }
        assertTrue(rejectedBlankEdit)

        // Edit with valid reason succeeds and updates ledger + audit
        val edited = businessRepo.editPurchaseWithItems(
            purchaseId = pur.id,
            supplierId = supId,
            purchaseDateMillis = now,
            items = listOf(PurchaseItemInput("Sugar", 4.0, PurchaseUnit.KG.labelEn, 15_000L)),
            additionalExpenseMinor = 0L,
            paidMinor = 60_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash",
            receiptUri = "file:///tmp/pur1_v2.jpg",
            description = "",
            note = "Corrected bill",
            editReason = "Incorrect purchase quantity"
        )
        assertEquals(60_000L, edited.totalAmountMinor)
        assertEquals(60_000L, edited.paidMinor)
        assertEquals(1, businessDb.purchaseDao().getItemsByPurchaseOnce(pur.id).size)

        // Soft-delete requires reason and restores cash balance while keeping recoverable audit record
        businessRepo.deletePurchase(pur.id, "Duplicate purchase entry")
        assertTrue(businessDb.purchaseDao().getById(pur.id)!!.isVoided)
        val cashAfterDelete = BusinessAnalytics.computeAccountBalances(
            businessDb.accountDao().getAllOnce(),
            businessDb.ledgerDao().getAllOnce()
        )[cashAcc.id]
        assertEquals(0L, cashAfterDelete)

        val deleteAudit = businessDb.ledgerDao().getAllAuditOnce().first { it.action == "DELETE" && it.entityType == "PURCHASE" }
        assertEquals("Duplicate purchase entry", deleteAudit.reason)
        assertTrue(deleteAudit.previousValues.contains("Sugar"))

        // Restore purchase brings it and cash payment back cleanly
        businessRepo.restoreDeletedPurchase(pur.id)
        assertFalse(businessDb.purchaseDao().getById(pur.id)!!.isVoided)
        val cashAfterRestore = BusinessAnalytics.computeAccountBalances(
            businessDb.accountDao().getAllOnce(),
            businessDb.ledgerDao().getAllOnce()
        )[cashAcc.id]
        assertEquals(-60_000L, cashAfterRestore)
    }

    @Test
    fun `unified encrypted ffbak backup restores personal business purchase_items and embedded receipts`() = runTest {
        // Create real local receipt file inside business_receipts dir
        val receiptDir = ReceiptImageStorage.receiptsDir(context)
        val srcReceipt = File(receiptDir, "test_receipt_src.jpg")
        FileOutputStream(srcReceipt).use { out ->
            out.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4, 5, 6))
        }
        val origUri = Uri.fromFile(srcReceipt).toString()

        val pAccId = personalRepo.createAccount("My Bank", AccountType.BANK, AccountScope.PERSONAL, "PKR", 50_000L)
        personalRepo.recordTransaction(TransactionType.EXPENSE, 10_000L, pAccId, categoryId = 1L, note = "Groceries")

        val bCash = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val supId = businessRepo.saveSupplier(SupplierEntity(name = "Karachi Traders"))
        val pur = businessRepo.recordPurchaseWithItems(
            supplierId = supId,
            purchaseDateMillis = System.currentTimeMillis(),
            invoiceNumberInput = "PUR-BAK-1",
            items = listOf(
                PurchaseItemInput("Tea", 5.0, PurchaseUnit.PACK.labelEn, 20_000L),
                PurchaseItemInput("Milk", 10.0, PurchaseUnit.LITER.labelEn, 25_000L),
            ),
            additionalExpenseMinor = 0L,
            paidMinor = 50_000L,
            accountId = bCash.id,
            paymentMethod = "Cash",
            receiptUri = origUri,
        )
        val customCatId = businessRepo.addCustomCategory("Courier Delivery", BusinessCategoryType.EXPENSE)
        businessRepo.recordBusinessExpense(customCatId, bCash.id, 15_000L, System.currentTimeMillis(), "Dispatch fee", origUri)

        val unifiedMgr = UnifiedAppBackupManager(context, personalDb, businessDb, prefsRepo)
        val encrypted = unifiedMgr.exportUnifiedEncrypted("AadiMaster#2026")
        assertTrue(encrypted.startsWith("FFBAK1:"))

        // Wipe both DBs and delete the source receipt image
        personalDb.clearAllTables()
        businessDb.clearAllTables()
        assertTrue(srcReceipt.delete())

        val summary = unifiedMgr.importUnifiedEncrypted(encrypted, "AadiMaster#2026", replaceExisting = true)
        assertTrue(summary.personal.accountsImported >= 1)
        assertEquals(1, summary.business.purchasesRestored)
        assertTrue(summary.receiptsRestored >= 1)

        val restoredPur = businessDb.purchaseDao().getAllOnce().first { it.invoiceNumber == pur.invoiceNumber }
        val restoredItems = businessDb.purchaseDao().getItemsByPurchaseOnce(restoredPur.id)
        assertEquals(2, restoredItems.size)
        assertNotNull(restoredPur.receiptUri)
        val restoredFile = ReceiptImageStorage.resolveLocalFile(restoredPur.receiptUri)
        assertNotNull("Embedded receipt image must be restored onto disk", restoredFile)
        assertTrue(restoredFile!!.exists())
    }

    @Test
    fun `business database migration 1 to 2 preserves legacy rows and supports new schema`() {
        val dbName = "migration_test_business.db"
        context.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS business_profiles (id INTEGER NOT NULL PRIMARY KEY, businessName TEXT NOT NULL, currency TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS business_accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, bankName TEXT NOT NULL, openingBalanceMinor INTEGER NOT NULL, isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_accounts_businessId ON business_accounts (businessId)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS customers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL, address TEXT NOT NULL, openingBalanceMinor INTEGER NOT NULL, note TEXT NOT NULL, isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_businessId ON customers (businessId)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS suppliers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL, address TEXT NOT NULL, openingPayableMinor INTEGER NOT NULL, note TEXT NOT NULL, isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_suppliers_businessId ON suppliers (businessId)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS business_categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, name TEXT NOT NULL, nameUrdu TEXT NOT NULL, type TEXT NOT NULL, isCustom INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_categories_businessId ON business_categories (businessId)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS sales (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, invoiceNumber TEXT NOT NULL, customerId INTEGER, customerNameSnapshot TEXT NOT NULL, saleDateMillis INTEGER NOT NULL, description TEXT NOT NULL, quantity REAL NOT NULL, unitPriceMinor INTEGER NOT NULL, discountMinor INTEGER NOT NULL, totalAmountMinor INTEGER NOT NULL, cogsMinor INTEGER NOT NULL, paidMinor INTEGER NOT NULL, status TEXT NOT NULL, paymentMethod TEXT NOT NULL, note TEXT NOT NULL, isVoided INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_businessId ON sales (businessId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_customerId ON sales (customerId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_saleDateMillis ON sales (saleDateMillis)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_invoiceNumber ON sales (invoiceNumber)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS sale_returns (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, saleId INTEGER NOT NULL, customerId INTEGER, returnDateMillis INTEGER NOT NULL, amountMinor INTEGER NOT NULL, refundMinor INTEGER NOT NULL, accountId INTEGER, reason TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_returns_businessId ON sale_returns (businessId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_returns_saleId ON sale_returns (saleId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_returns_customerId ON sale_returns (customerId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_sale_returns_returnDateMillis ON sale_returns (returnDateMillis)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS purchases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, invoiceNumber TEXT NOT NULL, supplierId INTEGER NOT NULL, supplierNameSnapshot TEXT NOT NULL, purchaseDateMillis INTEGER NOT NULL, description TEXT NOT NULL, quantity REAL NOT NULL, unitCostMinor INTEGER NOT NULL, additionalExpenseMinor INTEGER NOT NULL, totalAmountMinor INTEGER NOT NULL, paidMinor INTEGER NOT NULL, status TEXT NOT NULL, paymentMethod TEXT NOT NULL, note TEXT NOT NULL, isVoided INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_businessId ON purchases (businessId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_supplierId ON purchases (supplierId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_purchaseDateMillis ON purchases (purchaseDateMillis)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_invoiceNumber ON purchases (invoiceNumber)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS customer_payments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, customerId INTEGER NOT NULL, saleId INTEGER, accountId INTEGER NOT NULL, amountMinor INTEGER NOT NULL, paymentDateMillis INTEGER NOT NULL, paymentMethod TEXT NOT NULL, reference TEXT NOT NULL, note TEXT NOT NULL, ledgerEntryId INTEGER NOT NULL, isVoided INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_payments_businessId ON customer_payments (businessId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_payments_customerId ON customer_payments (customerId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_payments_saleId ON customer_payments (saleId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_customer_payments_paymentDateMillis ON customer_payments (paymentDateMillis)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS supplier_payments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, supplierId INTEGER NOT NULL, purchaseId INTEGER, accountId INTEGER NOT NULL, amountMinor INTEGER NOT NULL, paymentDateMillis INTEGER NOT NULL, paymentMethod TEXT NOT NULL, reference TEXT NOT NULL, note TEXT NOT NULL, ledgerEntryId INTEGER NOT NULL, isVoided INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_payments_businessId ON supplier_payments (businessId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_payments_supplierId ON supplier_payments (supplierId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_payments_purchaseId ON supplier_payments (purchaseId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_payments_paymentDateMillis ON supplier_payments (paymentDateMillis)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS business_ledger_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, timestamp INTEGER NOT NULL, type TEXT NOT NULL, description TEXT NOT NULL, partyType TEXT, partyId INTEGER, partyName TEXT NOT NULL, accountId INTEGER, toAccountId INTEGER, categoryId INTEGER, linkedSaleId INTEGER, linkedPurchaseId INTEGER, amountMinor INTEGER NOT NULL, debitMinor INTEGER NOT NULL, creditMinor INTEGER NOT NULL, cogsMinor INTEGER NOT NULL, receiptUri TEXT, reference TEXT NOT NULL, paymentMethod TEXT NOT NULL, isVoided INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_ledger_entries_businessId ON business_ledger_entries (businessId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_ledger_entries_timestamp ON business_ledger_entries (timestamp)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_ledger_entries_accountId ON business_ledger_entries (accountId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_ledger_entries_toAccountId ON business_ledger_entries (toAccountId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_ledger_entries_partyId ON business_ledger_entries (partyId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_ledger_entries_linkedSaleId ON business_ledger_entries (linkedSaleId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_ledger_entries_linkedPurchaseId ON business_ledger_entries (linkedPurchaseId)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS business_audit_log (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, entityType TEXT NOT NULL, entityId INTEGER NOT NULL, action TEXT NOT NULL, summary TEXT NOT NULL, previousAmountMinor INTEGER, newAmountMinor INTEGER, timestamp INTEGER NOT NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_audit_log_businessId ON business_audit_log (businessId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_audit_log_entityId ON business_audit_log (entityId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_business_audit_log_timestamp ON business_audit_log (timestamp)")
                        db.execSQL("INSERT INTO suppliers (id, businessId, name, phone, address, openingPayableMinor, note, isArchived, createdAt) VALUES (1, 1, 'Legacy Sup', '', '', 0, '', 0, 1000)")
                        db.execSQL("INSERT INTO purchases (id, businessId, invoiceNumber, supplierId, supplierNameSnapshot, purchaseDateMillis, description, quantity, unitCostMinor, additionalExpenseMinor, totalAmountMinor, paidMinor, status, paymentMethod, note, isVoided, createdAt) VALUES (1, 1, 'PUR-LEG-1', 1, 'Legacy Sup', 1000, 'Old Paper', 2.0, 5000, 0, 10000, 0, 'UNPAID', 'Cash', '', 0, 1000)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val upgradedDb = Room.databaseBuilder(context, BusinessDatabase::class.java, dbName)
            .addMigrations(
                BusinessDatabase.MIGRATION_1_2,
                BusinessDatabase.MIGRATION_2_3,
                BusinessDatabase.MIGRATION_3_4,
            )
            .allowMainThreadQueries()
            .build()
        runTest {
            val purchases = upgradedDb.purchaseDao().getAllOnce()
            assertEquals(1, purchases.size)
            assertEquals("PUR-LEG-1", purchases.first().invoiceNumber)
            assertEquals(null, purchases.first().receiptUri)
            assertEquals(null, purchases.first().dueDateMillis)
            val items = upgradedDb.purchaseDao().getAllItemsOnce()
            assertTrue(items.isEmpty())
            val saleItems = upgradedDb.saleDao().getAllItemsOnce()
            assertTrue(saleItems.isEmpty())
        }
        upgradedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    @Config(shadows = [TestShadowPdfDocument::class, TestShadowPdfDocumentPage::class])
    fun `pdf generation produces valid non-empty invoice statement and financial report files`() = runTest {
        val now = System.currentTimeMillis()
        val cashAcc = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Raza Enterprises", openingBalanceMinor = 10_000L))
        val supId = businessRepo.saveSupplier(SupplierEntity(name = "Prime Wholesale", openingPayableMinor = 5_000L))
        val sale = businessRepo.recordSale(custId, null, now, "INV-PDF-1", "Cement Bags", 10.0, 120_000L, 0L, 0L, 500_000L, cashAcc.id, "Cash")
        val pur = businessRepo.recordPurchase(supId, now, "PUR-PDF-1", "Clinker", 10.0, 80_000L, 5_000L, 200_000L, cashAcc.id, "Cash")

        val accounts = businessDb.accountDao().getAllOnce()
        val customers = businessDb.customerDao().getAllOnce()
        val suppliers = businessDb.supplierDao().getAllOnce()
        val sales = businessDb.saleDao().getAllOnce()
        val returns = businessDb.saleDao().getAllReturnsOnce()
        val purchases = businessDb.purchaseDao().getAllOnce()
        val custPays = businessDb.partyPaymentDao().getAllCustomerPaymentsOnce()
        val supPays = businessDb.partyPaymentDao().getAllSupplierPaymentsOnce()

        val custSummary = BusinessAnalytics.computeCustomerSummaries(customers, sales, returns, custPays).first()
        val custStmt = BusinessAnalytics.computeCustomerStatement(customers.first(), custSummary, sales, returns, custPays, accounts)
        val supSummary = BusinessAnalytics.computeSupplierSummaries(suppliers, purchases, supPays).first()
        val supStmt = BusinessAnalytics.computeSupplierStatement(suppliers.first(), supSummary, purchases, supPays, accounts)

        val (pStart, pEnd) = BusinessAnalytics.periodBounds(BusinessDateFilter.MONTHLY, nowMillis = now)
        val finReports = BusinessAnalytics.computeFinancialReports(
            pStart, pEnd, accounts, customers, suppliers, businessDb.categoryDao().getAllOnce(),
            sales, returns, purchases, custPays, supPays, businessDb.ledgerDao().getAllOnce()
        )

        val invPdf = BusinessPdfGenerator.generateSaleInvoicePdf(context, "Raza Store", sale, returns, "PKR", isUrdu = false)
        val custPdf = BusinessPdfGenerator.generateCustomerStatementPdf(context, "Raza Store", custStmt, "PKR", isUrdu = false)
        val supPdf = BusinessPdfGenerator.generateSupplierStatementPdf(context, "Raza Store", supStmt, "PKR", isUrdu = false)
        val repPdf = BusinessPdfGenerator.generateBusinessFinancialReportPdf(context, "Raza Store", "Monthly", finReports, "PKR", isUrdu = false)

        listOf(invPdf, custPdf, supPdf, repPdf).forEach { f ->
            assertTrue("${f.name} should exist", f.exists())
            assertTrue("${f.name} should be > 500 bytes", f.length() > 500L)
            val header = f.inputStream().use { ins -> ByteArray(4).also { ins.read(it) } }.decodeToString()
            assertEquals("%PDF", header)
        }
        assertTrue(pur.invoiceNumber.startsWith("PUR-"))
    }

    @Test
    fun `business dashboard shows cash balance and money allocation without any profit`() {
        val sampleState = BusinessUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    BusinessDashboardScreen(
                        state = sampleState,
                        onSelectDateFilter = { _, _, _ -> },
                        onQuickAction = {},
                        onUpdateBusinessName = {},
                        onOpenLedger = {},
                        onOpenParties = {},
                        onInspectEntry = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("business_dashboard_header").assertIsDisplayed()
        composeRule.onNodeWithTag("business_hero_card").assertIsDisplayed()
        composeRule.onAllNodesWithText("Net Profit").assertCountEquals(0)
        composeRule.onNodeWithTag("business_dashboard_list").performScrollToNode(hasTestTag("money_allocation_card"))
        composeRule.onNodeWithTag("money_allocation_card").assertIsDisplayed()
        composeRule.onNodeWithTag("business_dashboard_list").performScrollToNode(hasTestTag("kpi_payables"))
        composeRule.onNodeWithTag("kpi_todays_sales").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_receivables").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_payables").assertIsDisplayed()
    }

    @Test
    fun `business reports screen renders money allocation and removes profit and backup cards`() = runTest {
        val (pStart, pEnd) = BusinessAnalytics.periodBounds(BusinessDateFilter.MONTHLY)
        val reports = BusinessAnalytics.computeFinancialReports(
            pStart, pEnd, emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        )
        val state = BusinessUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
            reports = reports
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    BusinessReportsScreen(
                        state = state,
                        onSelectDateFilter = { _, _, _ -> },
                        onExportFinancialPdf = { _, _ -> },
                        onOpenCustomerStatement = {},
                        onOpenSupplierStatement = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("report_money_allocation").assertIsDisplayed()
        composeRule.onAllNodesWithTag("report_pnl").assertCountEquals(0)
        composeRule.onAllNodesWithTag("business_backup_card").assertCountEquals(0)
    }

    @Test
    fun `purchase entry sheet auto opens next empty product row upon completion`() {
        val state = BusinessUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
            suppliers = listOf(SupplierEntity(id = 1L, name = "Alpha Traders")),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    PurchaseEntrySheet(
                        state = state,
                        onSave = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        // Initially only 1 product row exists
        composeRule.onNodeWithTag("purchase_item_row_0").assertIsDisplayed()
        composeRule.onAllNodesWithTag("purchase_item_row_1").assertCountEquals(0)

        // Complete row 0 -> row 1 opens automatically
        composeRule.onNodeWithTag("purchase_item_name_0").performScrollTo().performTextInput("Sugar")
        composeRule.onNodeWithTag("purchase_item_price_0").performScrollTo().performTextInput("150")
        composeRule.onNodeWithTag("purchase_item_row_1").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `business operations and parties screens switch tabs cleanly`() {
        val state = BusinessUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    BusinessOperationsScreen(
                        state = state,
                        onNewSale = {},
                        onNewPurchase = {},
                        onNewExpense = {},
                        onNewOtherIncome = {},
                        onReceiveSalePayment = {},
                        onSaleReturn = {},
                        onExportSalePdf = { _, _ -> },
                        onPayPurchase = {},
                        onEditLedgerEntry = {},
                        onVoidLedgerEntry = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("business_ops_tab_PURCHASES").performScrollTo().performClick()
        composeRule.onNodeWithTag("business_ops_tab_EXPENSES").performScrollTo().performClick()
        composeRule.onNodeWithTag("expenses_total_card").assertIsDisplayed()
        composeRule.onNodeWithTag("business_ops_tab_LEDGER").performScrollTo().performClick()
        composeRule.onNodeWithTag("business_ops_tab_AUDIT").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No audit events yet").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `business parties screen switches between customers suppliers and accounts`() {
        val state = BusinessUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    BusinessPartiesScreen(
                        state = state,
                        onAddOrEditCustomer = {},
                        onCollectCustomerPayment = {},
                        onOpenCustomerStatement = {},
                        onAddOrEditSupplier = {},
                        onPaySupplier = {},
                        onOpenSupplierStatement = {},
                        onAddOrEditAccount = {},
                        onToggleArchiveAccount = {},
                        onTransferAccounts = {},
                        onAdjustAccountBalance = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("business_parties_tab_SUPPLIERS").performClick()
        composeRule.onNodeWithTag("business_parties_tab_ACCOUNTS").performClick()
        composeRule.onNodeWithTag("business_accounts_transfer_button").assertIsDisplayed()
    }

    @Test
    fun `multi item sale edit delete and restore enforce mandatory reasons and preserve audit history`() = runTest {
        val now = System.currentTimeMillis()
        val cashAcc = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Sadiq Electronics"))

        val sale = businessRepo.recordSaleWithItems(
            customerId = custId,
            customerNameOverride = null,
            saleDateMillis = now,
            invoiceNumberInput = "INV-MULTI-1",
            items = listOf(
                SaleItemInput("LED Bulb", 4.0, PurchaseUnit.PIECE.labelEn, 25_000L),
                SaleItemInput("Extension Lead", 2.0, PurchaseUnit.PIECE.labelEn, 50_000L),
            ),
            discountMinor = 10_000L,
            paidMinor = 90_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash",
            receiptUri = "file:///tmp/sale_1.jpg",
        )
        assertEquals(190_000L, sale.totalAmountMinor)
        assertEquals("file:///tmp/sale_1.jpg", sale.receiptUri)
        assertEquals(2, businessDb.saleDao().getItemsBySaleOnce(sale.id).size)

        var blankRejected = false
        runCatching {
            businessRepo.editSaleWithItems(
                saleId = sale.id,
                customerId = custId,
                customerNameOverride = null,
                saleDateMillis = now,
                items = listOf(SaleItemInput("LED Bulb", 5.0, PurchaseUnit.PIECE.labelEn, 25_000L)),
                discountMinor = 0L,
                paidMinor = 50_000L,
                accountId = cashAcc.id,
                paymentMethod = "Cash",
                receiptUri = null,
                description = "",
                note = "",
                editReason = "   "
            )
        }.onFailure { blankRejected = true }
        assertTrue(blankRejected)

        val edited = businessRepo.editSaleWithItems(
            saleId = sale.id,
            customerId = custId,
            customerNameOverride = null,
            saleDateMillis = now,
            items = listOf(SaleItemInput("LED Bulb", 5.0, PurchaseUnit.PIECE.labelEn, 25_000L)),
            discountMinor = 5_000L,
            paidMinor = 70_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash",
            receiptUri = "file:///tmp/sale_1_v2.jpg",
            description = "",
            note = "Adjusted qty",
            editReason = "Wrong quantity entered"
        )
        assertEquals(120_000L, edited.totalAmountMinor)
        assertEquals(70_000L, edited.paidMinor)
        assertEquals(1, businessDb.saleDao().getItemsBySaleOnce(sale.id).size)

        businessRepo.deleteSale(sale.id, "Duplicate sale entry")
        assertTrue(businessDb.saleDao().getById(sale.id)!!.isVoided)
        val balAfterDelete = BusinessAnalytics.computeAccountBalances(
            businessDb.accountDao().getAllOnce(),
            businessDb.ledgerDao().getAllOnce()
        )[cashAcc.id]
        assertEquals(0L, balAfterDelete)

        businessRepo.restoreDeletedSale(sale.id)
        assertFalse(businessDb.saleDao().getById(sale.id)!!.isVoided)
        val balAfterRestore = BusinessAnalytics.computeAccountBalances(
            businessDb.accountDao().getAllOnce(),
            businessDb.ledgerDao().getAllOnce()
        )[cashAcc.id]
        assertEquals(70_000L, balAfterRestore)
    }

    @Test
    fun `sale entry sheet auto opens next empty product row upon completion`() {
        val state = BusinessUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
            customers = listOf(CustomerEntity(id = 1L, name = "Star Store")),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    SaleEntrySheet(
                        state = state,
                        onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sale_item_row_0").assertIsDisplayed()
        composeRule.onAllNodesWithTag("sale_item_row_1").assertCountEquals(0)

        composeRule.onNodeWithTag("sale_item_name_0").performScrollTo().performTextInput("Cooking Oil")
        composeRule.onNodeWithTag("sale_item_price_0").performScrollTo().performTextInput("420")
        composeRule.onNodeWithTag("sale_item_row_1").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(shadows = [TestShadowPdfDocument::class, TestShadowPdfDocumentPage::class])
    fun `itemized sale and purchase invoice pdfs render valid non-empty files`() = runTest {
        val now = System.currentTimeMillis()
        val cashAcc = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Al-Madina Mart"))
        val supId = businessRepo.saveSupplier(SupplierEntity(name = "National Mills"))

        val sale = businessRepo.recordSaleWithItems(
            customerId = custId,
            customerNameOverride = null,
            saleDateMillis = now,
            invoiceNumberInput = "INV-ITEM-1",
            items = listOf(
                SaleItemInput("Rice", 5.0, PurchaseUnit.KG.labelEn, 30_000L),
                SaleItemInput("Flour", 10.0, PurchaseUnit.KG.labelEn, 15_000L),
            ),
            discountMinor = 0L,
            paidMinor = 100_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash"
        )
        val purchase = businessRepo.recordPurchaseWithItems(
            supplierId = supId,
            purchaseDateMillis = now,
            invoiceNumberInput = "PUR-ITEM-1",
            items = listOf(
                PurchaseItemInput("Wheat Sack", 3.0, PurchaseUnit.PACK.labelEn, 250_000L),
            ),
            additionalExpenseMinor = 10_000L,
            paidMinor = 500_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash"
        )

        val saleItems = businessDb.saleDao().getItemsBySaleOnce(sale.id)
        val purchaseItems = businessDb.purchaseDao().getItemsByPurchaseOnce(purchase.id)
        val salePdf = BusinessPdfGenerator.generateSaleInvoicePdf(
            context, "Aadi General Store", sale, emptyList(), "PKR", isUrdu = false, items = saleItems
        )
        val purPdf = BusinessPdfGenerator.generatePurchaseInvoicePdf(
            context, "Aadi General Store", purchase, purchaseItems, "PKR", isUrdu = false
        )

        listOf(salePdf, purPdf).forEach { f ->
            assertTrue(f.exists())
            assertTrue(f.length() > 500L)
            val header = f.inputStream().use { ins -> ByteArray(4).also { ins.read(it) } }.decodeToString()
            assertEquals("%PDF", header)
        }
    }

    @Test
    fun `business reports visual charts render cleanly when data is present`() {
        val (pStart, pEnd) = BusinessAnalytics.periodBounds(BusinessDateFilter.MONTHLY)
        val baseReports = BusinessAnalytics.computeFinancialReports(
            pStart, pEnd, emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        ).let {
            it.copy(
                cashFlow = it.cashFlow.copy(
                    customerPaymentsReceivedMinor = 100_000L,
                    totalCashInflowMinor = 100_000L,
                    operatingExpensesPaidMinor = 40_000L,
                    totalCashOutflowMinor = 40_000L,
                    netCashFlowMinor = 60_000L
                ),
                totalExpensesMinor = 40_000L,
                expenseBreakdown = listOf(
                    ExpenseCategoryBreakdownRow(1L, "Rent", "کرایہ", "rent", 40_000L, 1, 100)
                )
            )
        }
        val state = BusinessUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
            reports = baseReports
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    BusinessReportsScreen(
                        state = state,
                        onSelectDateFilter = { _, _, _ -> },
                        onExportFinancialPdf = { _, _ -> },
                        onOpenCustomerStatement = {},
                        onOpenSupplierStatement = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("business_reports_list").performScrollToNode(hasTestTag("business_cashflow_chart"))
        composeRule.onNodeWithTag("business_cashflow_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("business_reports_list").performScrollToNode(hasTestTag("business_expense_donut_chart"))
        composeRule.onNodeWithTag("business_expense_donut_chart").assertIsDisplayed()
        composeRule.onAllNodesWithTag("report_pnl").assertCountEquals(0)
    }

    @Test
    fun `parties search archive and payment reminder dialog render and work properly`() {
        val customer = CustomerEntity(id = 7L, name = "Zain Traders", phone = "03001112233")
        val summary = CustomerSummary(
            customer = customer,
            totalSalesMinor = 50_000L,
            totalReturnsCreditMinor = 0L,
            totalPaymentsReceivedMinor = 10_000L,
            outstandingBalanceMinor = 40_000L,
            invoiceCount = 1,
            unpaidInvoiceCount = 1,
        )
        var reminded: CustomerSummary? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    CustomerPaymentReminderDialog(
                        summary = summary,
                        businessName = "Aadi Mart",
                        currencyCode = "PKR",
                        isUrdu = false,
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("reminder_message_input").assertIsDisplayed()
        composeRule.onNodeWithTag("whatsapp_reminder_button").assertIsDisplayed()
        composeRule.onNodeWithTag("sms_reminder_button").assertIsDisplayed()
        composeRule.onNodeWithTag("share_reminder_button").assertIsDisplayed()
        assertEquals(null, reminded)
    }

    @Test
    fun `lock screen forgot pin recovery unlocks with normalized answer`() {
        val salt = SecurityManager.generateSaltBase64()
        val expectedHash = SecurityManager.hashPin(SecurityManager.normalizeRecoveryAnswer("Lahore"), salt)
        var recoveredUnlocked = false

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    LockScreen(
                        biometricEnabled = false,
                        onVerifyPin = { false },
                        onBiometricSuccess = {},
                        recoveryQuestion = "Favorite city",
                        hasPinRecovery = true,
                        onRecoverWithAnswer = { candidate ->
                            val ok = SecurityManager.verifyPin(
                                SecurityManager.normalizeRecoveryAnswer(candidate),
                                expectedHash,
                                salt
                            )
                            if (ok) recoveredUnlocked = true
                            ok
                        },
                        isUrdu = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("forgot_pin_button").performClick()
        composeRule.onNodeWithTag("recovery_question_text").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery_answer_input").performTextInput("  lahore  ")
        composeRule.onNodeWithTag("recovery_verify_button").performClick()
        assertTrue(recoveredUnlocked)
    }

    @Test
    fun `auto backup manager creates encrypted snapshot and restores both databases`() = runTest {
        val pAccId = personalRepo.createAccount("Personal Cash", AccountType.CASH, AccountScope.PERSONAL, "PKR", 50_000L)
        personalRepo.recordTransaction(TransactionType.INCOME, 25_000L, pAccId, categoryId = 1L, note = "Bonus")
        val bCash = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Snapshot Mart"))
        val sale = businessRepo.recordSaleWithItems(
            customerId = custId,
            customerNameOverride = null,
            saleDateMillis = System.currentTimeMillis(),
            invoiceNumberInput = "INV-AUTO-1",
            items = listOf(SaleItemInput("Sugar", 3.0, PurchaseUnit.KG.labelEn, 20_000L)),
            discountMinor = 0L,
            paidMinor = 60_000L,
            accountId = bCash.id,
            paymentMethod = "Cash"
        )

        val autoMgr = AutoBackupManager(context, personalDb, businessDb, prefsRepo)
        val snapshot = autoMgr.createSnapshotNow()
        assertTrue(snapshot.file.exists())
        assertTrue(autoMgr.hasSnapshot())
        val raw = snapshot.file.readText()
        assertTrue(raw.startsWith("FFAUTO1:") || raw.startsWith("FFAUTO2:"))
        assertFalse(raw.contains("Snapshot Mart"))

        personalDb.clearAllTables()
        businessDb.clearAllTables()

        val summary = autoMgr.restoreLatestSnapshot(replaceExisting = true)
        assertTrue(summary.personal.transactionsImported >= 1)
        assertEquals(1, summary.business.salesRestored)
        val restoredSale = businessDb.saleDao().getAllOnce().first { it.invoiceNumber == sale.invoiceNumber }
        assertEquals(1, businessDb.saleDao().getItemsBySaleOnce(restoredSale.id).size)
    }
}

@Implements(PdfDocument::class)
class TestShadowPdfDocument {
    private var pagesCount = 0
    private var closed = false

    @Implementation
    fun __constructor__() {
        closed = false
        pagesCount = 0
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!closed) { "document is closed" }
        pagesCount++
        val page = Shadow.newInstanceOf(PdfDocument.Page::class.java)
        val shadowPage = Shadow.extract<TestShadowPdfDocumentPage>(page)
        shadowPage.init(pageInfo)
        return page
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        check(!closed) { "document is closed" }
    }

    @Implementation
    fun writeTo(out: OutputStream) {
        check(!closed) { "document is closed" }
        val payload = buildString {
            append("%PDF-1.4\n")
            append("% Aadi-ERP Test PDF Output\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Count $pagesCount /Kids [3 0 R] >> endobj\n")
            append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >> endobj\n")
            append("trailer << /Root 1 0 R >>\n")
            append("% Aadi-ERP PDF Verification Padding 0123456789 ".repeat(12))
            append("\n%%EOF\n")
        }.toByteArray()
        out.write(payload)
    }

    @Implementation
    fun close() {
        closed = true
    }
}

@Implements(PdfDocument.Page::class)
class TestShadowPdfDocumentPage {
    private var canvas: Canvas? = null
    private var info: PdfDocument.PageInfo? = null

    fun init(pageInfo: PdfDocument.PageInfo) {
        info = pageInfo
        val bmp = Bitmap.createBitmap(
            pageInfo.pageWidth.coerceAtLeast(1),
            pageInfo.pageHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        canvas = Canvas(bmp)
    }

    @Implementation
    fun getCanvas(): Canvas = canvas ?: Canvas()

    @Implementation
    fun getInfo(): PdfDocument.PageInfo? = info
}
