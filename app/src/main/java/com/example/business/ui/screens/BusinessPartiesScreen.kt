package com.example.business.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.CustomerEntity
import com.example.business.db.SupplierEntity
import com.example.business.repo.BusinessAnalytics
import com.example.business.repo.CustomerSummary
import com.example.business.ui.BusinessUiState
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.MoneyFormat

enum class BusinessPartiesTab {
    CUSTOMERS, SUPPLIERS, ACCOUNTS
}

@Composable
fun BusinessPartiesScreen(
    state: BusinessUiState,
    initialTab: BusinessPartiesTab = BusinessPartiesTab.CUSTOMERS,
    onAddOrEditCustomer: (CustomerEntity?) -> Unit,
    onCollectCustomerPayment: (CustomerEntity) -> Unit,
    onOpenCustomerStatement: (CustomerEntity) -> Unit,
    onAddOrEditSupplier: (SupplierEntity?) -> Unit,
    onPaySupplier: (SupplierEntity) -> Unit,
    onOpenSupplierStatement: (SupplierEntity) -> Unit,
    onAddOrEditAccount: (BusinessAccountEntity?) -> Unit,
    onToggleArchiveAccount: (BusinessAccountEntity) -> Unit,
    onTransferAccounts: () -> Unit,
    onAdjustAccountBalance: (BusinessAccountEntity) -> Unit,
    onOpenAccountHistory: (BusinessAccountEntity) -> Unit = {},
    onToggleArchiveCustomer: (CustomerEntity) -> Unit = {},
    onToggleArchiveSupplier: (SupplierEntity) -> Unit = {},
    onRemindCustomer: (CustomerSummary) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val fin = LocalFinanceColors.current
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu

    var currentTab by remember(initialTab) { mutableStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    val q = searchQuery.trim()

    val allocationsById = remember(state.accounts, state.unifiedLedger, state.accountBalances, state.reports) {
        val list = state.reports?.accountAllocations ?: BusinessAnalytics.computeAccountAllocations(
            state.accounts,
            state.unifiedLedger.map { it.entry },
            state.accountBalances
        )
        list.associateBy { it.account.id }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("business_parties_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bStr.navParties,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = {
                            when (currentTab) {
                                BusinessPartiesTab.CUSTOMERS -> onAddOrEditCustomer(null)
                                BusinessPartiesTab.SUPPLIERS -> onAddOrEditSupplier(null)
                                BusinessPartiesTab.ACCOUNTS -> onAddOrEditAccount(null)
                            }
                        },
                        modifier = Modifier.testTag("business_parties_add_button")
                    ) {
                        Icon(
                            if (currentTab == BusinessPartiesTab.ACCOUNTS) Icons.Outlined.Add else Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when (currentTab) {
                                BusinessPartiesTab.CUSTOMERS -> bStr.addCustomer
                                BusinessPartiesTab.SUPPLIERS -> bStr.addSupplier
                                BusinessPartiesTab.ACCOUNTS -> strings.addAccount
                            }
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillChip(
                        label = bStr.tabCustomers,
                        selected = currentTab == BusinessPartiesTab.CUSTOMERS,
                        onClick = { currentTab = BusinessPartiesTab.CUSTOMERS },
                        modifier = Modifier.testTag("business_parties_tab_CUSTOMERS")
                    )
                    GlassPillChip(
                        label = bStr.tabSuppliers,
                        selected = currentTab == BusinessPartiesTab.SUPPLIERS,
                        onClick = { currentTab = BusinessPartiesTab.SUPPLIERS },
                        modifier = Modifier.testTag("business_parties_tab_SUPPLIERS")
                    )
                    GlassPillChip(
                        label = bStr.tabAccounts,
                        selected = currentTab == BusinessPartiesTab.ACCOUNTS,
                        onClick = { currentTab = BusinessPartiesTab.ACCOUNTS },
                        modifier = Modifier.testTag("business_parties_tab_ACCOUNTS")
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchHint) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).testTag("business_parties_search")
                    )
                    GlassPillChip(
                        label = if (isUrdu) "محفوظ شدہ" else "Archived",
                        selected = showArchived,
                        onClick = { showArchived = !showArchived },
                        modifier = Modifier.testTag("business_parties_show_archived")
                    )
                }
            }

            when (currentTab) {
                BusinessPartiesTab.CUSTOMERS -> {
                    val list = state.customerSummaries.filter { summary ->
                        val matchesArchive = showArchived || !summary.customer.isArchived
                        val matchesQuery = q.isBlank() ||
                            summary.customer.name.contains(q, true) ||
                            summary.customer.phone.contains(q, true) ||
                            summary.customer.address.contains(q, true)
                        matchesArchive && matchesQuery
                    }
                    item {
                        val overdueRec = state.dueReminders.count { it.isReceivable && it.isOverdue }
                        GlassCard(cornerRadius = 16.dp, contentPadding = 12.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(if (isUrdu) "کل وصول طلب رقم" else "Total Receivables", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(MoneyFormat.format(state.dashboard.customerReceivablesMinor, currency), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold), color = fin.warning)
                                }
                                if (overdueRec > 0) {
                                    Text(if (isUrdu) "$overdueRec زائد المعیاد" else "$overdueRec Overdue", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fin.expense)
                                }
                            }
                        }
                    }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = if (isUrdu) "ابھی کوئی کسٹمر نہیں" else "No customers yet",
                                subtitle = if (isUrdu) {
                                    "ادھار فروخت، جزوی وصولی اور PDF کھاتہ اسٹیٹمنٹ کے لیے کسٹمر شامل کریں۔"
                                } else {
                                    "Add customers to track credit sales, partial payments, and PDF statements."
                                }
                            )
                        }
                    } else {
                        items(list.distinctBy { it.customer.id }, key = { "cust_${it.customer.id}" }) { summary ->
                            val c = summary.customer
                            GlassCard(
                                cornerRadius = 18.dp,
                                contentPadding = 14.dp,
                                secondary = c.isArchived,
                                modifier = Modifier.testTag("customer_card_${c.id}")
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = c.name + (if (c.isArchived) (if (isUrdu) " (محفوظ شدہ)" else " (Archived)") else ""),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (c.phone.isNotBlank() || c.address.isNotBlank()) {
                                            Text(
                                                text = listOf(c.phone, c.address).filter { it.isNotBlank() }.joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            MoneyFormat.format(summary.outstandingBalanceMinor, currency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                            color = if (summary.outstandingBalanceMinor > 0L) fin.warning else fin.income
                                        )
                                        Text(
                                            text = if (summary.outstandingBalanceMinor > 0L) {
                                                if (isUrdu) "وصول طلب" else "Receivable"
                                            } else {
                                                if (isUrdu) "بے باق" else "Settled"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isUrdu) {
                                        "ابتدائی: ${MoneyFormat.format(c.openingBalanceMinor, currency)} • فروخت: ${MoneyFormat.format(summary.totalSalesMinor, currency)} • وصول: ${MoneyFormat.format(summary.totalPaymentsReceivedMinor, currency)}"
                                    } else {
                                        "Opening: ${MoneyFormat.format(c.openingBalanceMinor, currency)} • Sales: ${MoneyFormat.format(summary.totalSalesMinor, currency)} • Paid: ${MoneyFormat.format(summary.totalPaymentsReceivedMinor, currency)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { onCollectCustomerPayment(c) },
                                        modifier = Modifier.weight(1f).testTag("collect_customer_${c.id}")
                                    ) {
                                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(bStr.receivePayment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenCustomerStatement(c) },
                                        modifier = Modifier.weight(1f).testTag("statement_customer_${c.id}")
                                    ) {
                                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(bStr.statementAndPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onAddOrEditCustomer(c) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = if (isUrdu) "کسٹمر ترمیم" else "Edit customer")
                                    }
                                    IconButton(
                                        onClick = { onToggleArchiveCustomer(c) },
                                        modifier = Modifier.testTag("archive_customer_${c.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (c.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                            contentDescription = if (c.isArchived) {
                                                if (isUrdu) "بحال کریں" else "Restore customer"
                                            } else {
                                                if (isUrdu) "آرکائیو کریں" else "Archive customer"
                                            }
                                        )
                                    }
                                }
                                if (summary.outstandingBalanceMinor > 0L && !c.isArchived) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FilledTonalButton(
                                        onClick = { onRemindCustomer(summary) },
                                        modifier = Modifier.fillMaxWidth().testTag("remind_customer_${c.id}")
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (isUrdu) "واٹس ایپ / SMS ادائیگی یاددہانی بھیجیں" else "Send Payment Reminder (WhatsApp / SMS)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                BusinessPartiesTab.SUPPLIERS -> {
                    val list = state.supplierSummaries.filter { summary ->
                        val matchesArchive = showArchived || !summary.supplier.isArchived
                        val matchesQuery = q.isBlank() ||
                            summary.supplier.name.contains(q, true) ||
                            summary.supplier.phone.contains(q, true) ||
                            summary.supplier.address.contains(q, true)
                        matchesArchive && matchesQuery
                    }
                    item {
                        val overduePay = state.dueReminders.count { !it.isReceivable && it.isOverdue }
                        GlassCard(cornerRadius = 16.dp, contentPadding = 12.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(if (isUrdu) "کل واجب الادا رقم" else "Total Payables", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(MoneyFormat.format(state.dashboard.supplierPayablesMinor, currency), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold), color = fin.expense)
                                }
                                if (overduePay > 0) {
                                    Text(if (isUrdu) "$overduePay زائد المعیاد" else "$overduePay Overdue", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fin.expense)
                                }
                            }
                        }
                    }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = if (isUrdu) "ابھی کوئی سپلائر نہیں" else "No suppliers yet",
                                subtitle = if (isUrdu) {
                                    "خریداری، سپلائر ادائیگیاں اور واجب الادا کھاتہ ٹریک کرنے کے لیے سپلائر شامل کریں۔"
                                } else {
                                    "Add suppliers to track purchases, partial supplier payments, and payable ledgers."
                                }
                            )
                        }
                    } else {
                        items(list.distinctBy { it.supplier.id }, key = { "sup_${it.supplier.id}" }) { summary ->
                            val s = summary.supplier
                            GlassCard(
                                cornerRadius = 18.dp,
                                contentPadding = 14.dp,
                                secondary = s.isArchived,
                                modifier = Modifier.testTag("supplier_card_${s.id}")
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = s.name + (if (s.isArchived) (if (isUrdu) " (محفوظ شدہ)" else " (Archived)") else ""),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (s.phone.isNotBlank() || s.address.isNotBlank()) {
                                            Text(
                                                text = listOf(s.phone, s.address).filter { it.isNotBlank() }.joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            MoneyFormat.format(summary.outstandingPayableMinor, currency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                            color = if (summary.outstandingPayableMinor > 0L) fin.expense else fin.income
                                        )
                                        Text(
                                            text = if (summary.outstandingPayableMinor > 0L) {
                                                if (isUrdu) "واجب الادا" else "Payable"
                                            } else {
                                                if (isUrdu) "بے باق" else "Settled"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isUrdu) {
                                        "ابتدائی: ${MoneyFormat.format(s.openingPayableMinor, currency)} • خریداری: ${MoneyFormat.format(summary.totalPurchasesMinor, currency)} • ادائیگی: ${MoneyFormat.format(summary.totalPaymentsMadeMinor, currency)}"
                                    } else {
                                        "Opening: ${MoneyFormat.format(s.openingPayableMinor, currency)} • Purchases: ${MoneyFormat.format(summary.totalPurchasesMinor, currency)} • Paid: ${MoneyFormat.format(summary.totalPaymentsMadeMinor, currency)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { onPaySupplier(s) },
                                        modifier = Modifier.weight(1f).testTag("pay_supplier_${s.id}")
                                    ) {
                                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(bStr.paySupplier, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenSupplierStatement(s) },
                                        modifier = Modifier.weight(1f).testTag("statement_supplier_${s.id}")
                                    ) {
                                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(bStr.statementAndPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onAddOrEditSupplier(s) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = if (isUrdu) "سپلائر ترمیم" else "Edit supplier")
                                    }
                                    IconButton(
                                        onClick = { onToggleArchiveSupplier(s) },
                                        modifier = Modifier.testTag("archive_supplier_${s.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (s.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                            contentDescription = if (s.isArchived) {
                                                if (isUrdu) "بحال کریں" else "Restore supplier"
                                            } else {
                                                if (isUrdu) "آرکائیو کریں" else "Archive supplier"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                BusinessPartiesTab.ACCOUNTS -> {
                    item {
                        GlassCard(cornerRadius = 18.dp, contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (isUrdu) "کل دستیاب کاروباری رقم" else "Available Across Business Accounts",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        MoneyFormat.format(state.dashboard.totalLiquidBalanceMinor, currency),
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        if (isUrdu) "اندرونی منتقلی آمدنی یا خرچ میں شمار نہیں ہوتی" else "Transfers between accounts never count as income or expense",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = onTransferAccounts, modifier = Modifier.testTag("business_accounts_transfer_button")) {
                                    Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(bStr.quickTransfer)
                                }
                            }
                        }
                    }

                    val filteredAccounts = state.accounts.filter { acc ->
                        val matchesArchive = showArchived || !acc.isArchived
                        val matchesQuery = q.isBlank() ||
                            acc.name.contains(q, true) ||
                            acc.bankName.contains(q, true) ||
                            acc.type.labelEn.contains(q, true)
                        matchesArchive && matchesQuery
                    }

                    items(filteredAccounts.distinctBy { it.id }, key = { "biz_acc_${it.id}" }) { acc ->
                        val alloc = allocationsById[acc.id]
                        val bal = alloc?.currentBalanceMinor ?: state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                        val received = alloc?.totalReceivedMinor ?: 0L
                        val paid = alloc?.totalPaidMinor ?: 0L

                        GlassCard(
                            cornerRadius = 18.dp,
                            contentPadding = 14.dp,
                            secondary = acc.isArchived,
                            onClick = { onOpenAccountHistory(acc) },
                            modifier = Modifier.testTag("business_account_card_${acc.id}")
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(acc.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = (if (isUrdu) acc.type.labelUr else acc.type.labelEn) +
                                                (if (acc.bankName.isNotBlank()) " • ${acc.bankName}" else "") +
                                                (if (acc.isArchived) (if (isUrdu) " (محفوظ شدہ)" else " (Archived)") else ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = MoneyFormat.format(bal, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = if (bal >= 0L) fin.income else fin.expense
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = (if (isUrdu) "موصول: " else "Received: ") + MoneyFormat.format(received, currency) +
                                    (if (isUrdu) " • ادائیگی/خرچ: " else " • Paid: ") + MoneyFormat.format(paid, currency),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = { onOpenAccountHistory(acc) },
                                    modifier = Modifier.weight(1f).testTag("business_account_history_${acc.id}")
                                ) {
                                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isUrdu) "ہسٹری" else "History", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(onClick = { onAdjustAccountBalance(acc) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(bStr.quickAdjustment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onAddOrEditAccount(acc) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = if (isUrdu) "اکاؤنٹ ترمیم" else "Edit business account")
                                }
                                IconButton(onClick = { onToggleArchiveAccount(acc) }) {
                                    Icon(
                                        imageVector = if (acc.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                        contentDescription = if (acc.isArchived) {
                                            if (isUrdu) "بحال کریں" else "Restore account"
                                        } else {
                                            if (isUrdu) "آرکائیو کریں" else "Archive account"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
