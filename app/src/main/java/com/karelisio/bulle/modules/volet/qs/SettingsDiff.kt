package com.karelisio.bulle.modules.volet.qs

/** Réglage ajouté (before null), supprimé (after null) ou modifié entre deux relevés. */
data class SettingChange(val table: SettingsTable, val key: String, val before: String?, val after: String?)

/** Comparaison de deux sorties de `settings list <table>` (logique pure, testée). */
object SettingsDiff {
    private val NOISY_KEYS = listOf("time", "timestamp", "last_", "count", "screen_brightness", "uptime", "boot")
    private val TIMESTAMP = Regex("-?\\d{10,}")
    private val BINARY = listOf(setOf("0", "1"), setOf("true", "false"), setOf("on", "off"))
    private const val MAX_VALUE = 64

    /** Lignes `clé=valeur` (la valeur peut contenir `=`) ; lignes vides ou sans `=` ignorées. */
    fun parse(output: String): Map<String, String> = output.lineSequence()
        .mapNotNull { line ->
            val i = line.indexOf('=')
            if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
        }
        .toMap()

    fun diff(table: SettingsTable, before: Map<String, String>, after: Map<String, String>): List<SettingChange> =
        (before.keys + after.keys).sorted().mapNotNull { key ->
            val b = before[key]
            val a = after[key]
            if (a == b) null else SettingChange(table, key, b, a)
        }

    /**
     * Changements plausibles pour une bascule : sans horodatages, clés bruyantes ni valeurs longues,
     * bascules binaires d'abord. Si le filtre écarte tout, la liste brute triée.
     */
    fun candidates(changes: List<SettingChange>): List<SettingChange> {
        val kept = changes.filterNot(::isNoise)
        return (kept.ifEmpty { changes }).sortedBy { !isBinary(it) }
    }

    private fun isNoise(change: SettingChange): Boolean {
        val key = change.key.lowercase()
        val values = listOfNotNull(change.before, change.after)
        return NOISY_KEYS.any { it in key } ||
            values.any { TIMESTAMP.matches(it) || it.length > MAX_VALUE }
    }

    private fun isBinary(change: SettingChange): Boolean {
        val pair = setOf(change.before?.lowercase() ?: return false, change.after?.lowercase() ?: return false)
        return pair in BINARY
    }
}
