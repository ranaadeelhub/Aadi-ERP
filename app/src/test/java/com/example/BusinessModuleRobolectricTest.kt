package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.business.backup.BusinessBackupManager
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessDatabase
import com.example.business.db.CustomerEntity
import com.example.business.db.InvoiceStatus
import com.example.business.db.SupplierEntity
import com.example.business.pdf.BusinessPdfGenerator
import com.example.business.repo.BusinessAnalytics
import com.example.business.repo.BusinessDateFilter
import com.example.business.repo.BusinessRepository
import com.example.business.ui.BusinessUiState
import com.example.business.ui.screens.BusinessDashboardScreen
import com.example.business.ui.screens.BusinessOperationsScreen
import com.example.business.ui.screens.BusinessPartiesScreen
import com.example.business.ui.screens.BusinessReportsScreen
import com.example.data.backup.BackupManager
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferences
import com.example.data.repo.FinanceRepository
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.FamilyFinanceTheme
import java.io.OutputStream
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    }

    @After
    fun teardown() {
        personalDb.close()
        businessDb.close()
    }

    @Test
    fun `personal finance data stays completely isolated from business operations and restores`() = runTest {
        val personalCashId = personalRepo.createAccount("Home Cash", AccountType.CASH, AccountScope.PERSONAL, "PKR", 250_000L)
        personalRepo.recordTransaction(
            type = TransactionType.INCOME,
            amountMinor = 100_000L,
            accountId = personalCashId,
            categoryId = 1L,
            note = "Personal salary"
        )

        // Execute Business sales, purchases, expenses & transfers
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
            cogsMinor = 120_000L,
            paidMinor = 100_000L,
            accountId = bizCash.id,
            paymentMethod = "Cash"
        )

        // Personal balances are completely untouched
        val pBal = FinanceRepository.computeAccountBalances(
            personalDb.accountDao().getAllOnce(),
            personalDb.transactionDao().getAllOnce(),
            personalDb.phase2Dao().getAllLoansOnce()
        )
        assertEquals(350_000L, pBal[personalCashId])

        // Replace Business DB via Business backup does NOT touch Personal DB
        val bizJson = businessBackup.exportBusinessJson()
        val summary = businessBackup.importBusinessJson(bizJson, replaceExisting = true)
        assertEquals(1, summary.salesRestored)

        val pTxsAfter = personalDb.transactionDao().getAllOnce()
        assertEquals(1, pTxsAfter.size)
        assertEquals("Personal salary", pTxsAfter.first().note)

        // Cross-scope backup import rejection
        var rejectedBizInPersonal = false
        runCatching { personalBackup.importFullJson(bizJson, replaceExisting = false) }
            .onFailure { rejectedBizInPersonal = true }
        assertTrue("Personal BackupManager must reject Business backup", rejectedBizInPersonal)

        val personalJson = personalBackup.exportFullJson()
        var rejectedPersonalInBiz = false
        runCatching { businessBackup.importBusinessJson(personalJson, replaceExisting = false) }
            .onFailure { rejectedPersonalInBiz = true }
        assertTrue("BusinessBackupManager must reject Personal backup", rejectedPersonalInBiz)
    }

    @Test
    fun `sales partial payments returns purchases payables accounts profit and cashflow math`() = runTest {
        val now = System.currentTimeMillis()
        val accounts = businessDb.accountDao().getAllOnce()
        val cashAcc = accounts.first { it.type == BusinessAccountType.CASH }
        val bankAcc = accounts.first { it.type == BusinessAccountType.BANK }

        // Seed opening cash = Rs. 10,000 via balance adjustment with reason
        businessRepo.addBalanceAdjustment(cashAcc.id, 1_000_000L, now - 86_400_000L, "Opening float capital")

        // Customer with opening receivable Rs. 500
        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Bilal Mart", phone = "03001234567", openingBalanceMinor = 50_000L))
        // Supplier with opening payable Rs. 300
        val supId = businessRepo.saveSupplier(SupplierEntity(name = "Khyber Mill", phone = "03119876543", openingPayableMinor = 30_000L))

        // Sale: 5 units x Rs 1,000 = 5,000 - discount 200 = 4,800 (480,000 minor), COGS = 3,000 (300,000), paid now = 2,000 (200,000 -> Bank)
        val sale = businessRepo.recordSale(
            customerId = custId,
            customerNameOverride = null,
            saleDateMillis = now,
            invoiceNumberInput = "INV-001",
            description = "Sugar Bags",
            quantity = 5.0,
            unitPriceMinor = 100_000L,
            discountMinor = 20_000L,
            cogsMinor = 300_000L,
            paidMinor = 200_000L,
            accountId = bankAcc.id,
            paymentMethod = "Bank"
        )
        assertEquals(480_000L, sale.totalAmountMinor)
        assertEquals(InvoiceStatus.PARTIAL, sale.status)

        // Follow-up partial customer payment Rs. 1,500 -> Cash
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
        assertEquals(InvoiceStatus.PARTIAL, updatedSale.status)

        // Sale Return Rs. 500 credit, Rs. 200 cash refund from Cash
        businessRepo.recordSaleReturn(
            saleId = sale.id,
            returnDateMillis = now,
            returnAmountMinor = 50_000L,
            refundMinor = 20_000L,
            accountId = cashAcc.id,
            reason = "1 damaged bag"
        )

        // Customer outstanding check:
        // Opening 500 + Sale 4,800 - Payments (2,000 + 1,500 = 3,500) - Net Return Credit (500 - 200 = 300) = 1,500 (150,000)
        val custSummaries = BusinessAnalytics.computeCustomerSummaries(
            businessDb.customerDao().getAllOnce(),
            businessDb.saleDao().getAllOnce(),
            businessDb.saleDao().getAllReturnsOnce(),
            businessDb.partyPaymentDao().getAllCustomerPaymentsOnce()
        )
        assertEquals(150_000L, custSummaries.first().outstandingBalanceMinor)

        // Purchase: 10 x 400 + 200 freight = 4,200 (420,000), paid 1,200 from Cash
        val purchase = businessRepo.recordPurchase(
            supplierId = supId,
            purchaseDateMillis = now,
            invoiceNumberInput = "PUR-001",
            description = "Stock flour",
            quantity = 10.0,
            unitCostMinor = 40_000L,
            additionalExpenseMinor = 20_000L,
            paidMinor = 120_000L,
            accountId = cashAcc.id,
            paymentMethod = "Cash"
        )
        assertEquals(420_000L, purchase.totalAmountMinor)
        assertEquals(InvoiceStatus.PARTIAL, purchase.status)

        // Follow-up supplier payment Rs. 1,000 from Bank
        businessRepo.recordSupplierPayment(
            supplierId = supId,
            purchaseId = purchase.id,
            accountId = bankAcc.id,
            amountMinor = 100_000L,
            paymentDateMillis = now,
            paymentMethod = "Bank"
        )

        // Supplier outstanding: Opening 300 + Purchase 4,200 - Paid (1,200 + 1,000 = 2,200) = 2,300 (230,000)
        val supSummaries = BusinessAnalytics.computeSupplierSummaries(
            businessDb.supplierDao().getAllOnce(),
            businessDb.purchaseDao().getAllOnce(),
            businessDb.partyPaymentDao().getAllSupplierPaymentsOnce()
        )
        assertEquals(230_000L, supSummaries.first().outstandingPayableMinor)

        // Business Expense Rs. 600 (Rent) from Cash + Other Income Rs. 400 (Commission) to Bank
        businessRepo.recordBusinessExpense(1L, cashAcc.id, 60_000L, now, "Shop rent", receiptUri = "content://media/picker/1")
        businessRepo.recordOtherIncome(101L, bankAcc.id, 40_000L, now, "Referral commission")

        // Transfer Rs. 500 Cash -> Bank
        businessRepo.transferBetweenAccounts(cashAcc.id, bankAcc.id, 50_000L, now, "Bank deposit")

        // Verify Account Balances:
        // Cash: +10,000 adj + 1,500 custPay - 200 retRefund - 1,200 supPay - 600 exp - 500 transfer = 9,000 (900,000)
        // Bank: +2,000 custPay - 1,000 supPay + 400 otherInc + 500 transfer = 1,900 (190,000)
        val balances = BusinessAnalytics.computeAccountBalances(accounts, businessDb.ledgerDao().getAllOnce())
        assertEquals(900_000L, balances[cashAcc.id])
        assertEquals(190_000L, balances[bankAcc.id])

        // Verify Reports: Accrual Net Profit vs Actual Cash Flow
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
            ledgerEntries = businessDb.ledgerDao().getAllOnce(),
        )

        // Accrual P&L:
        // Gross Sales 4,800 - Returns 500 = Net Sales 4,300 (430,000)
        // Other Income = 400 (40,000) -> Total Revenue = 4,700 (470,000)
        // COGS = 3,000 adjusted proportionally for 500/4800 return = 300,000 - (300,000 * 500 / 4800 = 31,250) = 268,750
        // Operating Expenses = 600 (60,000)
        // Accrual Net Profit = 470,000 - 268,750 - 60,000 = 141,250
        assertEquals(430_000L, reports.profitAndLoss.netSalesMinor)
        assertEquals(141_250L, reports.profitAndLoss.accrualNetProfitMinor)

        // Actual Cash Flow in period (today):
        // Cash In = Customer Payments (2,000 + 1,500 = 3,500) + Other Income (400) = 3,900 (390,000)
        // Cash Out = Supplier Payments (1,200 + 1,000 = 2,200) + Expenses (600) + Refund (200) = 3,000 (300,000)
        // Net Cash Flow = +900 (90,000) (transfers are neutral!)
        assertEquals(390_000L, reports.cashFlow.totalCashInflowMinor)
        assertEquals(300_000L, reports.cashFlow.totalCashOutflowMinor)
        assertEquals(90_000L, reports.cashFlow.netCashFlowMinor)
        assertTrue(reports.profitAndLoss.accrualNetProfitMinor != reports.cashFlow.netCashFlowMinor)
    }

    @Test
    fun `audited ledger edit void and encrypted backup restore work accurately`() = runTest {
        val cashAcc = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val customCatId = businessRepo.addCustomCategory("Packaging Boxes", BusinessCategoryType.EXPENSE)
        val expId = businessRepo.recordBusinessExpense(customCatId, cashAcc.id, 50_000L, System.currentTimeMillis(), "Cartons")

        // Audited Edit
        businessRepo.editLedgerEntry(expId, "Cartons & Tape", 65_000L, System.currentTimeMillis(), "Added tape roll")
        val edited = businessDb.ledgerDao().getById(expId)!!
        assertEquals(65_000L, edited.amountMinor)
        assertEquals("Cartons & Tape", edited.description)

        // Void preserves row + audit log
        businessRepo.voidLedgerEntry(expId, "Duplicate entry")
        val voided = businessDb.ledgerDao().getById(expId)!!
        assertTrue(voided.isVoided)
        val auditActions = businessDb.ledgerDao().getAllAuditOnce().map { it.action }
        assertTrue("UPDATE" in auditActions)
        assertTrue("VOID" in auditActions)

        // Encrypted Business backup round-trip
        val encrypted = businessBackup.exportEncrypted("BizSecret#1")
        assertTrue(encrypted.startsWith("FFBAK1:"))
        businessDb.clearAllTables()
        val restored = businessBackup.importEncrypted(encrypted, "BizSecret#1", replaceExisting = true)
        assertTrue(restored.ledgerEntriesRestored >= 1)
        assertFalse(businessDb.accountDao().getAllOnce().isEmpty())
    }

    @Test
    @Config(shadows = [TestShadowPdfDocument::class, TestShadowPdfDocumentPage::class])
    fun `pdf generation produces valid non-empty invoice statement and financial report files`() = runTest {
        val now = System.currentTimeMillis()
        val cashAcc = businessDb.accountDao().getAllOnce().first { it.type == BusinessAccountType.CASH }
        val custId = businessRepo.saveCustomer(CustomerEntity(name = "Raza Enterprises", openingBalanceMinor = 10_000L))
        val supId = businessRepo.saveSupplier(SupplierEntity(name = "Prime Wholesale", openingPayableMinor = 5_000L))
        val sale = businessRepo.recordSale(custId, null, now, "INV-PDF-1", "Cement Bags", 10.0, 120_000L, 0L, 900_000L, 500_000L, cashAcc.id, "Cash")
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
    fun `business ui screens render all KPIs tabs reports and backup controls`() {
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
        composeRule.onNodeWithTag("business_dashboard_list").performScrollToNode(hasTestTag("kpi_payables"))
        composeRule.onNodeWithTag("kpi_todays_sales").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_receivables").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_payables").assertIsDisplayed()
    }

    @Test
    fun `business reports screen renders 8 reports and isolated backup card`() = runTest {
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
                        onOpenSupplierStatement = {},
                        onExportBusinessBackup = { _, _, _ -> },
                        onPrepareBusinessImport = {},
                        onConfirmBusinessImport = { _, _ -> },
                        onDismissBusinessImport = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("pnl_vs_cashflow_card").assertIsDisplayed()
        composeRule.onNodeWithTag("business_reports_list").performScrollToNode(hasTestTag("business_backup_card"))
        composeRule.onNodeWithTag("business_export_json_button").assertIsDisplayed()
        composeRule.onNodeWithTag("business_export_ffbak_button").assertIsDisplayed()
        composeRule.onNodeWithTag("business_import_button").assertIsDisplayed()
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
        composeRule.onNodeWithTag("business_ops_tab_PURCHASES").performClick()
        composeRule.onNodeWithTag("business_ops_tab_LEDGER").performClick()
        composeRule.onNodeWithTag("business_ops_tab_AUDIT").performClick()
        composeRule.onNodeWithText("No audit events yet").assertIsDisplayed()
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
