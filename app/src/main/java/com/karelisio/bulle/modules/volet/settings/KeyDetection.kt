package com.karelisio.bulle.modules.volet.settings

import com.karelisio.bulle.modules.volet.qs.SettingChange
import com.karelisio.bulle.modules.volet.qs.SettingKey
import com.karelisio.bulle.modules.volet.qs.SettingsDiff
import com.karelisio.bulle.modules.volet.qs.SettingsTable

/** Relevé des trois tables (`settings list <table>` analysé). */
typealias SettingsSnapshot = Map<SettingsTable, Map<String, String>>

/**
 * Étapes de l'assistant de détection des clés MagicOS (logique pure, testée) :
 * ChooseTile → FirstSnapshot → WaitToggle → SecondSnapshot → Results → ChooseOnValue → Saved,
 * ou Error. L'UI ([KeyDetectionWizard]) affiche l'étape, lance les relevés et enregistre la clé.
 */
sealed interface KeyDetection {
    /** Tuile en cours de détection (null avant son choix). */
    val tileId: String? get() = null

    /** Problème signalé à l'utilisateur (texte choisi par l'UI). */
    enum class Problem {
        /** Un relevé Shizuku a échoué (sortie null). */
        SHIZUKU,
        /** Aucun réglage n'a changé entre les deux relevés. */
        NO_CHANGE,
        /** Clé ajoutée ou supprimée dont l'autre valeur n'est pas « 1 » : rien de fiable à écrire. */
        MISSING_VALUE,
        /** Clé ou valeurs hors du jeu sûr de [SettingKey.putCommand]. */
        UNSAFE_VALUE,
    }

    data object ChooseTile : KeyDetection {
        fun pick(tileId: String): KeyDetection = FirstSnapshot(tileId)
    }

    /** Premier relevé en cours. */
    data class FirstSnapshot(override val tileId: String) : KeyDetection {
        /** [outputs] : sortie brute de `settings list` par table, null en cas d'échec. */
        fun done(outputs: Map<SettingsTable, String?>): KeyDetection =
            parseAll(outputs)?.let { WaitToggle(tileId, it) } ?: Error(tileId, Problem.SHIZUKU)
    }

    /** L'utilisateur bascule la fonction dans les réglages Android. */
    data class WaitToggle(override val tileId: String, val before: SettingsSnapshot) : KeyDetection {
        fun toggled(): KeyDetection = SecondSnapshot(tileId, before)
    }

    /** Second relevé en cours. */
    data class SecondSnapshot(override val tileId: String, val before: SettingsSnapshot) : KeyDetection {
        fun done(outputs: Map<SettingsTable, String?>): KeyDetection {
            val after = parseAll(outputs) ?: return Error(tileId, Problem.SHIZUKU)
            val changes = SettingsTable.entries.flatMap { table ->
                SettingsDiff.diff(table, before[table].orEmpty(), after[table].orEmpty())
            }
            val candidates = SettingsDiff.candidates(changes)
            return if (candidates.isEmpty()) Error(tileId, Problem.NO_CHANGE) else Results(tileId, candidates)
        }
    }

    /** Changements plausibles, le plus probable en tête ; [rejected] : refus du dernier choix. */
    data class Results(
        override val tileId: String,
        val candidates: List<SettingChange>,
        val rejected: Problem? = null,
    ) : KeyDetection {
        fun choose(change: SettingChange): KeyDetection {
            val (before, after) = values(change) ?: return copy(rejected = Problem.MISSING_VALUE)
            val key = SettingKey(change.table, change.key, after, before)
            if (key.putCommand(true) == null || key.putCommand(false) == null) return copy(rejected = Problem.UNSAFE_VALUE)
            return ChooseOnValue(tileId, change, before, after)
        }
    }

    /** Question « la fonction est-elle maintenant activée ? » ; [before]/[after] déjà complétés. */
    data class ChooseOnValue(
        override val tileId: String,
        val change: SettingChange,
        val before: String,
        val after: String,
    ) : KeyDetection {
        /** Activée maintenant : la valeur « après » est celle d'activation ; sinon l'inverse. */
        fun answer(activated: Boolean): Saved = Saved(
            tileId,
            SettingKey(change.table, change.key, on = if (activated) after else before, off = if (activated) before else after),
        )
    }

    /** Clé à enregistrer (TileKeys.save) puis affichée. */
    data class Saved(override val tileId: String, val key: SettingKey) : KeyDetection

    /** Échec ; [tileId] null : avant le choix de la tuile. Réessai : nouveau premier relevé. */
    data class Error(override val tileId: String?, val problem: Problem) : KeyDetection {
        fun retry(): KeyDetection = tileId?.let(::FirstSnapshot) ?: ChooseTile
    }

    companion object {
        /** Commande du relevé d'une table. */
        fun listCommand(table: SettingsTable) = "settings list ${table.shell}"

        /** Null si une table manque ou n'a pas pu être relevée. */
        fun parseAll(outputs: Map<SettingsTable, String?>): SettingsSnapshot? =
            SettingsTable.entries.associateWith { table -> SettingsDiff.parse(outputs[table] ?: return null) }

        /**
         * Valeurs (avant, après) d'un changement ; côté manquant (clé ajoutée ou supprimée) = « 0 »
         * si l'autre vaut « 1 », sinon null (rien de fiable à écrire).
         */
        fun values(change: SettingChange): Pair<String, String>? {
            val before = change.before
            val after = change.after
            return when {
                before != null && after != null -> before to after
                before == null && after == "1" -> "0" to after
                after == null && before == "1" -> before to "0"
                else -> null
            }
        }
    }
}
