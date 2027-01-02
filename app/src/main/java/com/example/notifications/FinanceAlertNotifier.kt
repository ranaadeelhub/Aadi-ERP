package com.example.notifications

import android.content.Context
import com.example.data.db.AccountEntity
import com.example.data.db.BudgetEntity
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.prefs.AccountLowBalanceLimit
import com.example.util.MoneyFormat

sealed interface FinancePhoneAlert {
    val dedupeKey: String
    val notificationId: Int
    val title: String
    val body: String

    data class AccountEmpty(
        override val dedupeKey: String,
        override val notificationId: Int,
        override val title: String,
        override val body: String,
        val accountId: Long,
    ) : FinancePhoneAlert

    data class LowBalance(
        override val dedupeKey: String,
        override val notificationId: Int,
        override val title: String,
        override val body: String,
        val accountId: Long,
    ) : FinancePhoneAlert

    data class BudgetLimit(
        override val dedupeKey: String,
        override val notificationId: Int,
        override val title: String,
        override val body: String,
        val budgetId: Long,
        val percent: Int,
    ) : FinancePhoneAlert
}

data class AlertEvaluationResult(
    val alertsToFire: List<FinancePhoneAlert>,
    val updatedDedupeKeys: Set<String>,
)

object FinanceAlertNotifier {
    /**
     * Pure alert evaluator that checks:
     * 1. Account Empty (balance <= 0)
     * 2. Custom Account Low-Balance Limit (enabled && threshold > 0 && balance in 1..threshold)
     * 3. Monthly Budget Limits (80% warning, 90% urgent warning, 100%+ reached/exceeded)
     *
     * Deduplication keys are stored in DataStore and automatically cleared (re-armed) when
     * an account recovers above its threshold or a new month begins.
     */
    fun evaluateAlerts(
        accounts: List<AccountEntity>,
        accountBalances: Map<Long, Long>,
        lowBalanceLimits: Map<Long, AccountLowBalanceLimit>,
        budgets: List<BudgetEntity>,
        categories: List<CategoryEntity>,
        categorySpendThisMonth: Map<Long, Long>,
        monthKey: String,
        currencyCode: String,
        existingDedupeKeys: Set<String>,
        balanceAlertsEnabled: Boolean,
        budgetAlertsEnabled: Boolean,
        isUrdu: Boolean = false,
        members: List<FamilyMemberEntity> = emptyList(),
        memberSpendThisMonth: Map<Long, Long> = emptyMap(),
    ): AlertEvaluationResult {
        val alerts = mutableListOf<FinancePhoneAlert>()
        val nextKeys = existingDedupeKeys.toMutableSet()
        val categoryById = categories.associateBy { it.id }
        val memberById = members.associateBy { it.id }

        // Prune stale budget keys from previous months so alerts re-arm automatically each month.
        nextKeys.removeAll { key -> key.startsWith("budget_") && !key.endsWith("_$monthKey") }

        val activeAccountIds = accounts.map { it.id }.toSet()
        nextKeys.removeAll { key ->
            if (key.startsWith("acc_empty_")) {
                val id = key.removePrefix("acc_empty_").toLongOrNull()
                id == null || id !in activeAccountIds
            } else if (key.startsWith("acc_low_")) {
                val id = key.removePrefix("acc_low_").substringBefore("_").toLongOrNull()
                id == null || id !in activeAccountIds
            } else {
                false
            }
        }

        if (balanceAlertsEnabled) {
            accounts.forEach { account ->
                val balance = accountBalances[account.id] ?: account.openingBalanceMinor
                val accName = account.name
                val emptyKey = "acc_empty_${account.id}"
                val limit = lowBalanceLimits[account.id]

                // Clear stale low-balance keys if limit changed or disabled
                nextKeys.removeAll { key ->
                    key.startsWith("acc_low_${account.id}_") &&
                        (limit == null || !limit.enabled || key != "acc_low_${account.id}_${limit.thresholdMinor}")
                }

                if (balance <= 0L) {
                    if (emptyKey !in nextKeys) {
                        val formattedBal = MoneyFormat.format(balance, currencyCode)
                        val title = if (isUrdu) "اکاؤنٹ خالی ہو گیا: $accName" else "Account Empty: $accName"
                        val body = if (isUrdu) {
                            "$accName کا بیلنس $formattedBal ہو گیا ہے۔ مزید اخراجات سے پہلے رقم جمع کریں۔"
                        } else {
                            "$accName has reached $formattedBal. Top up or review recent expenses."
                        }
                        alerts += FinancePhoneAlert.AccountEmpty(
                            dedupeKey = emptyKey,
                            notificationId = 31000 + (account.id % 5000).toInt(),
                            title = title,
                            body = body,
                            accountId = account.id,
                        )
                        nextKeys += emptyKey
                    }
                } else {
                    // Balance recovered above zero → re-arm empty alert
                    nextKeys.remove(emptyKey)

                    if (limit != null && limit.enabled && limit.thresholdMinor > 0L) {
                        val lowKey = "acc_low_${account.id}_${limit.thresholdMinor}"
                        if (balance <= limit.thresholdMinor) {
                            if (lowKey !in nextKeys) {
                                val formattedBal = MoneyFormat.format(balance, currencyCode)
                                val formattedLimit = MoneyFormat.format(limit.thresholdMinor, currencyCode)
                                val title = if (isUrdu) "کم بیلنس الرٹ: $accName" else "Low Balance Alert: $accName"
                                val body = if (isUrdu) {
                                    "$accName میں $formattedBal باقی ہیں (آپ کی حد: $formattedLimit)۔"
                                } else {
                                    "$accName is at $formattedBal, at or below your alert limit of $formattedLimit."
                                }
                                alerts += FinancePhoneAlert.LowBalance(
                                    dedupeKey = lowKey,
                                    notificationId = 36000 + (account.id % 5000).toInt(),
                                    title = title,
                                    body = body,
                                    accountId = account.id,
                                )
                                nextKeys += lowKey
                            }
                        } else {
                            // Balance recovered above custom threshold → re-arm low-balance alert
                            nextKeys.remove(lowKey)
                        }
                    }
                }
            }
        }

        if (budgetAlertsEnabled) {
            val totalMonthSpend = categorySpendThisMonth.values.sum()
            budgets.filter { it.monthKey == monthKey && it.limitMinor > 0L }.forEach { budget ->
                val spent = when (budget.scope) {
                    BudgetScope.OVERALL -> totalMonthSpend
                    BudgetScope.CATEGORY -> budget.targetId?.let { categorySpendThisMonth[it] } ?: 0L
                    BudgetScope.MEMBER -> budget.targetId?.let { memberSpendThisMonth[it] } ?: 0L
                }
                val pct = ((spent.toDouble() / budget.limitMinor.toDouble()) * 100.0).toInt()
                val catEntity = if (budget.scope == BudgetScope.CATEGORY) budget.targetId?.let { categoryById[it] } else null
                val memberEntity = if (budget.scope == BudgetScope.MEMBER) budget.targetId?.let { memberById[it] } else null
                val catName = when {
                    budget.scope == BudgetScope.OVERALL -> if (isUrdu) "کل ماہانہ بجٹ" else "Overall Budget"
                    budget.scope == BudgetScope.MEMBER -> memberEntity?.name ?: if (isUrdu) "ممبر بجٹ" else "Member Budget"
                    catEntity != null -> if (isUrdu && catEntity.nameUrdu.isNotBlank()) catEntity.nameUrdu else catEntity.name
                    else -> if (isUrdu) "بجٹ" else "Budget"
                }
                val key80 = "budget_80_${budget.id}_$monthKey"
                val key90 = "budget_90_${budget.id}_$monthKey"
                val key100 = "budget_100_${budget.id}_$monthKey"

                // Re-arm levels if spend dropped below them
                if (pct < 100) nextKeys.remove(key100)
                if (pct < 90) nextKeys.remove(key90)
                if (pct < 80) nextKeys.remove(key80)

                val level = when {
                    pct >= 100 -> Triple(100, key100, true)
                    pct >= 90 -> Triple(90, key90, false)
                    pct >= 80 -> Triple(80, key80, false)
                    else -> null
                }

                if (level != null) {
                    val (thresholdPct, activeKey, isExceeded) = level
                    if (activeKey !in nextKeys) {
                        val spentText = MoneyFormat.format(spent, currencyCode)
                        val limitText = MoneyFormat.format(budget.limitMinor, currencyCode)
                        val title = when {
                            isExceeded && isUrdu -> "بجٹ حد پوری ہو گئی: $catName"
                            isExceeded -> "Budget Limit Reached: $catName"
                            isUrdu -> "بجٹ الرٹ ($pct%): $catName"
                            else -> "Budget Alert ($pct%): $catName"
                        }
                        val body = if (isUrdu) {
                            "$catName میں $spentText / $limitText ($pct%) خرچ ہو چکا ہے۔"
                        } else {
                            "Spent $spentText of $limitText ($pct%) for $catName."
                        }
                        alerts += FinancePhoneAlert.BudgetLimit(
                            dedupeKey = activeKey,
                            notificationId = 41000 + ((budget.id * 10 + thresholdPct / 10) % 8000).toInt(),
                            title = title,
                            body = body,
                            budgetId = budget.id,
                            percent = pct,
                        )
                        nextKeys += activeKey
                    }
                }
            }
        }

        return AlertEvaluationResult(
            alertsToFire = alerts,
            updatedDedupeKeys = nextKeys,
        )
    }

    fun dispatchAlerts(context: Context, alerts: List<FinancePhoneAlert>) {
        alerts.forEach { alert ->
            when (alert) {
                is FinancePhoneAlert.AccountEmpty -> {
                    LocalNotificationHelper.showAccountEmptyNotification(
                        context = context,
                        id = alert.notificationId,
                        title = alert.title,
                        body = alert.body,
                    )
                }
                is FinancePhoneAlert.LowBalance -> {
                    LocalNotificationHelper.showLowBalanceNotification(
                        context = context,
                        id = alert.notificationId,
                        title = alert.title,
                        body = alert.body,
                    )
                }
                is FinancePhoneAlert.BudgetLimit -> {
                    LocalNotificationHelper.showBudgetLimitNotification(
                        context = context,
                        id = alert.notificationId,
                        title = alert.title,
                        body = alert.body,
                    )
                }
            }
        }
    }
}
