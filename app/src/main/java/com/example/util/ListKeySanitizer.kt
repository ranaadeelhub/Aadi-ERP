package com.example.util

/**
 * Guarantees unique, stable LazyColumn/LazyRow item keys even if a database query,
 * pagination join, or cloud snapshot temporarily emits duplicate IDs.
 *
 * Unique items preserve their exact stable semantic key (e.g. "tx_2").
 * If a duplicate key is encountered within the same list, a deterministic suffix
 * ("_dup_1", "_dup_2", ...) is appended so Compose never crashes with
 * IllegalArgumentException: Key "X" was already used.
 */
data class KeyedListItem<T>(
    val stableKey: String,
    val value: T,
)

fun <T> List<T>.withUniqueStableKeys(prefix: String, rawId: (T) -> String): List<KeyedListItem<T>> {
    if (isEmpty()) return emptyList()
    val seenCounts = HashMap<String, Int>(size)
    return map { item ->
        val cleanId = rawId(item).trim().ifBlank { "empty" }
        val baseKey = "${prefix}_$cleanId"
        val count = seenCounts[baseKey] ?: 0
        seenCounts[baseKey] = count + 1
        val finalKey = if (count == 0) baseKey else "${baseKey}_dup_$count"
        KeyedListItem(stableKey = finalKey, value = item)
    }
}

fun <T> List<T>.deduplicateByStableId(idSelector: (T) -> Long): List<T> {
    if (size <= 1) return this
    val seen = HashSet<Long>(size)
    return filter { seen.add(idSelector(it)) }
}

/**
 * Computes a collision-free key for an item at [index] inside a LazyColumn/LazyRow
 * using a semantic [prefix] and [rawId] while falling back gracefully for blank IDs.
 */
fun indexedStableKey(prefix: String, rawId: String, index: Int): String {
    val cleanId = rawId.trim()
    return if (cleanId.isNotEmpty()) "${prefix}_${cleanId}_$index" else "${prefix}_idx_$index"
}
