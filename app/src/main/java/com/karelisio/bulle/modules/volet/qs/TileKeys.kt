package com.karelisio.bulle.modules.volet.qs

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** Clés de réglages détectées par l'assistant, une par tuile (format `table|key|on|off`). */
object TileKeys {
    private const val PREFS = "qs_detected_keys"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(context: Context, tileId: String): SettingKey? = prefs(context).getString(tileId, null)?.let(::decode)

    fun save(context: Context, tileId: String, key: SettingKey) {
        prefs(context).edit { putString(tileId, encode(key)) }
    }

    fun clear(context: Context, tileId: String) {
        prefs(context).edit { remove(tileId) }
    }

    /** Clé de la tuile, réémise à chaque enregistrement ou effacement. */
    fun flow(context: Context, tileId: String): Flow<SettingKey?> = callbackFlow {
        val prefs = prefs(context)
        trySend(get(context, tileId))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            // changed null : préférences vidées (clear()).
            if (changed == null || changed == tileId) trySend(get(context, tileId))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun encode(key: SettingKey): String = listOf(key.table.shell, key.key, key.on, key.off).joinToString("|")

    /** Null si la chaîne est mal formée (nombre de champs, table inconnue, champ vide). */
    fun decode(raw: String): SettingKey? {
        val parts = raw.split('|')
        if (parts.size != 4 || parts.any { it.isEmpty() }) return null
        val table = SettingsTable.entries.firstOrNull { it.shell == parts[0] } ?: return null
        return SettingKey(table, parts[1], parts[2], parts[3])
    }
}

/** Tuile pilotée par une clé de réglage que l'assistant de détection peut fournir. */
interface DetectableTile : QsTile {
    /** Clé utilisée sans détection (AOSP), ou null. */
    val defaultKey: SettingKey?
}

/** Clé effective : celle détectée par l'assistant, sinon [DetectableTile.defaultKey]. */
fun DetectableTile.effectiveKey(context: Context): SettingKey? = TileKeys.get(context, id) ?: defaultKey

/**
 * Base des tuiles à clé détectée : toucher = `settings put` via Shizuku (sans clé ni Shizuku,
 * ToggleChooser ouvre la page système) ; état relu sur la clé effective, inconnu sans clé.
 */
abstract class KeyTile : DetectableTile {
    override fun shizukuCommand(context: Context, enable: Boolean): String? =
        effectiveKey(context)?.putCommand(enable)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(context: Context): Flow<TileState> =
        TileKeys.flow(context, id).flatMapLatest { detected ->
            val key = detected ?: defaultKey
            if (key == null) flowOf(TileState(known = false)) else keyState(context, key)
        }
}
