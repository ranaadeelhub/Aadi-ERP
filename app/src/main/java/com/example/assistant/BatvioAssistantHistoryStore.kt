package com.example.assistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lightweight, 100% offline, profile-isolated chat history & context store for the BATVIO Assistant.
 * Persists messages (including bookmarks, cloud-AI badge, pending/confirmed action cards)
 * and [AssistantConversationContext] per profile inside app-private filesDir.
 */
object BatvioAssistantHistoryStore {
    private const val DIR_NAME = "assistant_history"
    private const val MAX_MESSAGES = 60

    const val PERSONAL_KEY = "personal"
    fun businessKey(businessId: Long): String = "business_$businessId"

    private fun dirFor(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun safeKey(profileKey: String): String =
        profileKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    private fun fileFor(context: Context, profileKey: String): File =
        File(dirFor(context), "${safeKey(profileKey)}.json")

    private fun contextFileFor(context: Context, profileKey: String): File =
        File(dirFor(context), "${safeKey(profileKey)}_context.json")

    fun load(context: Context, profileKey: String): List<AssistantMessage> {
        val file = fileFor(context, profileKey)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val decoded = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    runCatching { decodeMessage(obj) }.getOrNull()?.let { add(it) }
                }
            }
            val seenIds = HashSet<Long>(decoded.size)
            var nextFallbackId = (decoded.maxOfOrNull { it.id } ?: 0L).coerceAtLeast(System.currentTimeMillis()) + 1L
            decoded.map { msg ->
                if (seenIds.add(msg.id)) {
                    msg
                } else {
                    val uniqueId = nextFallbackId++
                    seenIds.add(uniqueId)
                    msg.copy(id = uniqueId)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, profileKey: String, messages: List<AssistantMessage>) {
        runCatching {
            val trimmed = messages.takeLast(MAX_MESSAGES)
            val arr = JSONArray()
            trimmed.forEach { arr.put(encodeMessage(it)) }
            writeAtomic(fileFor(context, profileKey), arr.toString())
        }
    }

    fun loadContext(context: Context, profileKey: String, defaultProfile: AssistantProfileType): AssistantConversationContext {
        val file = contextFileFor(context, profileKey)
        if (!file.exists()) return AssistantConversationContext(lastProfile = defaultProfile)
        return runCatching {
            val o = JSONObject(file.readText(Charsets.UTF_8))
            AssistantConversationContext(
                lastProfile = runCatching { AssistantProfileType.valueOf(o.optString("lastProfile")) }
                    .getOrDefault(defaultProfile),
                lastBusinessId = if (o.has("lastBusinessId") && !o.isNull("lastBusinessId")) o.optLong("lastBusinessId") else null,
                lastIntentKey = o.optString("lastIntentKey").takeIf { it.isNotBlank() },
                lastFocus = runCatching { AssistantQueryFocus.valueOf(o.optString("lastFocus")) }
                    .getOrDefault(AssistantQueryFocus.ALL),
                lastRange = o.optJSONObject("lastRange")?.let { decodeRange(it) },
                lastPreviousRange = o.optJSONObject("lastPreviousRange")?.let { decodeRange(it) },
                lastCategoryId = if (o.has("lastCategoryId") && !o.isNull("lastCategoryId")) o.optLong("lastCategoryId") else null,
                lastCategoryName = o.optString("lastCategoryName").takeIf { it.isNotBlank() },
                lastTopCategoryId = if (o.has("lastTopCategoryId") && !o.isNull("lastTopCategoryId")) o.optLong("lastTopCategoryId") else null,
                lastTopCategoryName = o.optString("lastTopCategoryName").takeIf { it.isNotBlank() },
                lastKeywords = decodeStringList(o.optJSONArray("lastKeywords")),
                lastKeywordLabel = o.optString("lastKeywordLabel").takeIf { it.isNotBlank() },
                lastLanguage = runCatching { AssistantLanguage.valueOf(o.optString("lastLanguage")) }
                    .getOrDefault(AssistantLanguage.ROMAN_URDU),
                turnCount = o.optInt("turnCount", 0),
            )
        }.getOrDefault(AssistantConversationContext(lastProfile = defaultProfile))
    }

    fun saveContext(context: Context, profileKey: String, ctx: AssistantConversationContext) {
        runCatching {
            val o = JSONObject().apply {
                put("lastProfile", ctx.lastProfile.name)
                if (ctx.lastBusinessId != null) put("lastBusinessId", ctx.lastBusinessId)
                put("lastIntentKey", ctx.lastIntentKey.orEmpty())
                put("lastFocus", ctx.lastFocus.name)
                ctx.lastRange?.let { put("lastRange", encodeRange(it)) }
                ctx.lastPreviousRange?.let { put("lastPreviousRange", encodeRange(it)) }
                if (ctx.lastCategoryId != null) put("lastCategoryId", ctx.lastCategoryId)
                put("lastCategoryName", ctx.lastCategoryName.orEmpty())
                if (ctx.lastTopCategoryId != null) put("lastTopCategoryId", ctx.lastTopCategoryId)
                put("lastTopCategoryName", ctx.lastTopCategoryName.orEmpty())
                put("lastKeywords", JSONArray(ctx.lastKeywords))
                put("lastKeywordLabel", ctx.lastKeywordLabel.orEmpty())
                put("lastLanguage", ctx.lastLanguage.name)
                put("turnCount", ctx.turnCount)
            }
            writeAtomic(contextFileFor(context, profileKey), o.toString())
        }
    }

    fun clear(context: Context, profileKey: String) {
        runCatching {
            fileFor(context, profileKey).takeIf { it.exists() }?.delete()
            contextFileFor(context, profileKey).takeIf { it.exists() }?.delete()
        }
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun encodeRange(r: AssistantDateRange) = JSONObject().apply {
        put("startMillis", r.startMillis)
        put("endMillis", r.endMillis)
        put("labelEn", r.labelEn)
        put("labelUr", r.labelUr)
        put("labelRoman", r.labelRoman)
        put("isFuture", r.isFuture)
    }

    private fun decodeRange(o: JSONObject) = AssistantDateRange(
        startMillis = o.optLong("startMillis"),
        endMillis = o.optLong("endMillis"),
        labelEn = o.optString("labelEn"),
        labelUr = o.optString("labelUr"),
        labelRoman = o.optString("labelRoman"),
        isFuture = o.optBoolean("isFuture", false),
    )

    private fun encodeAction(action: AssistantPendingAction): JSONObject = JSONObject().apply {
        when (action) {
            is AssistantPendingAction.AddTransaction -> {
                put("kind", "ADD_TX")
                put("typeName", action.typeName)
                put("amountMinor", action.amountMinor)
                put("accountId", action.accountId)
                put("accountName", action.accountName)
                if (action.categoryId != null) put("categoryId", action.categoryId)
                put("categoryName", action.categoryName)
                put("note", action.note)
                put("currencyCode", action.currencyCode)
            }
            is AssistantPendingAction.SetBudget -> {
                put("kind", "SET_BUDGET")
                put("isOverall", action.isOverall)
                if (action.targetId != null) put("targetId", action.targetId)
                put("targetName", action.targetName)
                put("limitMinor", action.limitMinor)
                put("monthKey", action.monthKey)
                put("currencyCode", action.currencyCode)
            }
            is AssistantPendingAction.AddBillReminder -> {
                put("kind", "ADD_BILL")
                put("title", action.title)
                put("billType", action.billType)
                put("amountMinor", action.amountMinor)
                put("dueDateMillis", action.dueDateMillis)
                put("currencyCode", action.currencyCode)
            }
        }
    }

    private fun decodeAction(o: JSONObject): AssistantPendingAction? = when (o.optString("kind")) {
        "ADD_TX" -> AssistantPendingAction.AddTransaction(
            typeName = o.optString("typeName", "EXPENSE"),
            amountMinor = o.optLong("amountMinor"),
            accountId = o.optLong("accountId"),
            accountName = o.optString("accountName"),
            categoryId = if (o.has("categoryId") && !o.isNull("categoryId")) o.optLong("categoryId") else null,
            categoryName = o.optString("categoryName"),
            note = o.optString("note"),
            currencyCode = o.optString("currencyCode", "PKR"),
        )
        "SET_BUDGET" -> AssistantPendingAction.SetBudget(
            isOverall = o.optBoolean("isOverall", true),
            targetId = if (o.has("targetId") && !o.isNull("targetId")) o.optLong("targetId") else null,
            targetName = o.optString("targetName"),
            limitMinor = o.optLong("limitMinor"),
            monthKey = o.optString("monthKey"),
            currencyCode = o.optString("currencyCode", "PKR"),
        )
        "ADD_BILL" -> AssistantPendingAction.AddBillReminder(
            title = o.optString("title"),
            billType = o.optString("billType", "OTHER"),
            amountMinor = o.optLong("amountMinor"),
            dueDateMillis = o.optLong("dueDateMillis"),
            currencyCode = o.optString("currencyCode", "PKR"),
        )
        else -> null
    }

    private fun encodeMessage(msg: AssistantMessage): JSONObject = JSONObject().apply {
        put("id", msg.id)
        put("isUser", msg.isUser)
        put("text", msg.text)
        put("timestamp", msg.timestamp)
        put("title", msg.title)
        put("note", msg.note)
        put("profileBadge", msg.profileBadge)
        put("noDataFound", msg.noDataFound)
        put("showViewAllAction", msg.showViewAllAction)
        put("responseLanguage", msg.responseLanguage.name)
        put("isBookmarked", msg.isBookmarked)
        put("isCloudAi", msg.isCloudAi)
        put("offerCloudAiPrompt", msg.offerCloudAiPrompt.orEmpty())
        put("actionStatus", msg.actionStatus.name)
        msg.pendingAction?.let { put("pendingAction", encodeAction(it)) }

        put("summaryLines", JSONArray().apply {
            msg.summaryLines.forEach { line ->
                put(JSONObject().apply {
                    put("label", line.label)
                    put("valueText", line.valueText)
                    put("tone", line.tone.name)
                })
            }
        })

        put("chartBars", JSONArray().apply {
            msg.chartBars.forEach { bar ->
                put(JSONObject().apply {
                    put("label", bar.label)
                    put("valueText", bar.valueText)
                    put("fraction", if (bar.fraction.isFinite()) bar.fraction.coerceIn(0f, 1f).toDouble() else 0.0)
                    put("tone", bar.tone.name)
                })
            }
        })

        put("relatedTransactions", JSONArray().apply {
            msg.relatedTransactions.forEach { tx ->
                put(JSONObject().apply {
                    put("dateLabel", tx.dateLabel)
                    put("description", tx.description)
                    put("accountName", tx.accountName)
                    put("categoryName", tx.categoryName)
                    put("amountFormatted", tx.amountFormatted)
                    put("isIncome", tx.isIncome)
                    put("isTransfer", tx.isTransfer)
                    put("referenceTag", tx.referenceTag)
                })
            }
        })

        put("clarificationOptions", JSONArray(msg.clarificationOptions))
        put("followUpSuggestions", JSONArray(msg.followUpSuggestions))
    }

    private fun decodeMessage(obj: JSONObject): AssistantMessage {
        val summaryLines = mutableListOf<AssistantSummaryLine>()
        obj.optJSONArray("summaryLines")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                summaryLines.add(
                    AssistantSummaryLine(
                        label = o.optString("label"),
                        valueText = o.optString("valueText"),
                        tone = runCatching { AssistantTone.valueOf(o.optString("tone")) }
                            .getOrDefault(AssistantTone.NEUTRAL),
                    )
                )
            }
        }

        val chartBars = mutableListOf<AssistantChartBar>()
        obj.optJSONArray("chartBars")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                chartBars.add(
                    AssistantChartBar(
                        label = o.optString("label"),
                        valueText = o.optString("valueText"),
                        fraction = o.optDouble("fraction", 0.0).let { if (it.isFinite()) it.toFloat().coerceIn(0f, 1f) else 0f },
                        tone = runCatching { AssistantTone.valueOf(o.optString("tone")) }
                            .getOrDefault(AssistantTone.EXPENSE),
                    )
                )
            }
        }

        val related = mutableListOf<AssistantRelatedTx>()
        obj.optJSONArray("relatedTransactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                related.add(
                    AssistantRelatedTx(
                        transaction = null,
                        dateLabel = o.optString("dateLabel"),
                        description = o.optString("description"),
                        accountName = o.optString("accountName"),
                        categoryName = o.optString("categoryName"),
                        amountFormatted = o.optString("amountFormatted"),
                        isIncome = o.optBoolean("isIncome", false),
                        isTransfer = o.optBoolean("isTransfer", false),
                        referenceTag = o.optString("referenceTag"),
                    )
                )
            }
        }

        return AssistantMessage(
            id = obj.optLong("id", System.currentTimeMillis()),
            isUser = obj.optBoolean("isUser", false),
            text = obj.optString("text"),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            title = obj.optString("title"),
            summaryLines = summaryLines,
            chartBars = chartBars,
            relatedTransactions = related,
            clarificationOptions = decodeStringList(obj.optJSONArray("clarificationOptions")),
            followUpSuggestions = decodeStringList(obj.optJSONArray("followUpSuggestions")),
            noDataFound = obj.optBoolean("noDataFound", false),
            showViewAllAction = obj.optBoolean("showViewAllAction", false),
            note = obj.optString("note"),
            profileBadge = obj.optString("profileBadge"),
            responseLanguage = runCatching { AssistantLanguage.valueOf(obj.optString("responseLanguage")) }
                .getOrDefault(AssistantLanguage.ROMAN_URDU),
            isBookmarked = obj.optBoolean("isBookmarked", false),
            isCloudAi = obj.optBoolean("isCloudAi", false),
            offerCloudAiPrompt = obj.optString("offerCloudAiPrompt").takeIf { it.isNotBlank() },
            pendingAction = obj.optJSONObject("pendingAction")?.let { decodeAction(it) },
            actionStatus = runCatching { AssistantActionStatus.valueOf(obj.optString("actionStatus")) }
                .getOrDefault(AssistantActionStatus.PENDING),
        )
    }

    private fun decodeStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val v = arr.optString(i)
                if (v.isNotBlank()) add(v)
            }
        }
    }
}
