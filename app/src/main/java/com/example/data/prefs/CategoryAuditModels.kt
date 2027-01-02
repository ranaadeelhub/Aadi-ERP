package com.example.data.prefs

import org.json.JSONArray
import org.json.JSONObject

data class AccountLowBalanceLimit(
    val accountId: Long,
    val thresholdMinor: Long,
    val enabled: Boolean = true,
) {
    companion object {
        fun serializeMap(limits: Map<Long, AccountLowBalanceLimit>): String {
            val arr = JSONArray()
            limits.values.sortedBy { it.accountId }.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("accountId", item.accountId)
                        put("thresholdMinor", item.thresholdMinor)
                        put("enabled", item.enabled)
                    },
                )
            }
            return arr.toString()
        }

        fun deserializeMap(raw: String?): Map<Long, AccountLowBalanceLimit> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val arr = JSONArray(raw)
                buildMap {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optLong("accountId", 0L)
                        if (id <= 0L) continue
                        val threshold = obj.optLong("thresholdMinor", 0L).coerceAtLeast(0L)
                        val enabled = obj.optBoolean("enabled", true)
                        put(id, AccountLowBalanceLimit(accountId = id, thresholdMinor = threshold, enabled = enabled))
                    }
                }
            }.getOrDefault(emptyMap())
        }
    }
}

data class CategoryAuditRecord(
    val id: String,
    val categoryId: Long,
    val action: String, // "EDITED", "HIDDEN", "RESTORED", "REVERTED"
    val previousName: String,
    val previousNameUrdu: String,
    val newName: String,
    val newNameUrdu: String,
    val reason: String,
    val timestampMillis: Long,
    val isCustom: Boolean,
) {
    companion object {
        private const val MAX_RECORDS = 150

        fun serializeList(records: List<CategoryAuditRecord>): String {
            val arr = JSONArray()
            records.take(MAX_RECORDS).forEach { rec ->
                arr.put(
                    JSONObject().apply {
                        put("id", rec.id)
                        put("categoryId", rec.categoryId)
                        put("action", rec.action)
                        put("previousName", rec.previousName)
                        put("previousNameUrdu", rec.previousNameUrdu)
                        put("newName", rec.newName)
                        put("newNameUrdu", rec.newNameUrdu)
                        put("reason", rec.reason)
                        put("timestampMillis", rec.timestampMillis)
                        put("isCustom", rec.isCustom)
                    },
                )
            }
            return arr.toString()
        }

        fun deserializeList(raw: String?): List<CategoryAuditRecord> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "").ifBlank { continue }
                        val catId = obj.optLong("categoryId", 0L)
                        if (catId <= 0L) continue
                        add(
                            CategoryAuditRecord(
                                id = id,
                                categoryId = catId,
                                action = obj.optString("action", "EDITED"),
                                previousName = obj.optString("previousName", ""),
                                previousNameUrdu = obj.optString("previousNameUrdu", ""),
                                newName = obj.optString("newName", ""),
                                newNameUrdu = obj.optString("newNameUrdu", ""),
                                reason = obj.optString("reason", ""),
                                timestampMillis = obj.optLong("timestampMillis", 0L),
                                isCustom = obj.optBoolean("isCustom", false),
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

object PrefCollectionCodec {
    fun serializeStringSet(values: Set<String>): String {
        val arr = JSONArray()
        values.sorted().forEach { arr.put(it) }
        return arr.toString()
    }

    fun deserializeStringSet(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun serializeLongSet(values: Set<Long>): String {
        val arr = JSONArray()
        values.sorted().forEach { arr.put(it) }
        return arr.toString()
    }

    fun deserializeLongSet(raw: String?): Set<Long> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optLong(i, 0L)
                    if (v > 0L) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }
}
