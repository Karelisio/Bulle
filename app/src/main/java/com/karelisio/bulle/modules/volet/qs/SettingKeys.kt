package com.karelisio.bulle.modules.volet.qs

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Table de réglages, avec son nom pour la commande `settings`. */
enum class SettingsTable(val shell: String) { SYSTEM("system"), SECURE("secure"), GLOBAL("global") }

/** URI observable d'une clé (à part de l'enum, qui reste utilisable en JVM pur). */
fun SettingsTable.uriFor(key: String): Uri = when (this) {
    SettingsTable.SYSTEM -> Settings.System.getUriFor(key)
    SettingsTable.SECURE -> Settings.Secure.getUriFor(key)
    SettingsTable.GLOBAL -> Settings.Global.getUriFor(key)
}

/** Réglage à deux valeurs (souvent non public, détecté par l'assistant). */
data class SettingKey(val table: SettingsTable, val key: String, val on: String, val off: String) {
    /** `settings put …` qui active ou désactive ; null si la clé ou la valeur sortent du jeu sûr. */
    fun putCommand(enable: Boolean): String? {
        val value = if (enable) on else off
        if (!KEY.matches(key) || !VALUE.matches(value)) return null
        return "settings put ${table.shell} $key $value"
    }

    private companion object {
        val VALUE = Regex("[A-Za-z0-9_.-]+")
    }
}

/** Clés acceptées dans une commande `settings` (jeu sûr, sans caractère interprété par sh). */
private val KEY = Regex("[A-Za-z0-9_.:-]+")

/**
 * Valeur d'un réglage : lecture directe, sinon via Shizuku (les clés non publiques lèvent
 * pour targetSdk ≥ 31) ; null si absente ou illisible.
 */
suspend fun readSetting(context: Context, table: SettingsTable, key: String): String? {
    val resolver = context.contentResolver
    runCatching {
        when (table) {
            SettingsTable.SYSTEM -> Settings.System.getString(resolver, key)
            SettingsTable.SECURE -> Settings.Secure.getString(resolver, key)
            SettingsTable.GLOBAL -> Settings.Global.getString(resolver, key)
        }
    }.getOrNull()?.let { return it }
    if (!KEY.matches(key) || ShizukuShell.status() != ShizukuStatus.READY) return null
    return ShizukuShell.run(context, "settings get ${table.shell} $key")?.trim()?.takeUnless { it == "null" }
}

/** État d'une tuile pilotée par [key], relu à chaque changement ; illisible = état inconnu. */
fun keyState(context: Context, key: SettingKey): Flow<TileState> = callbackFlow {
    // Relectures en série (la lecture Shizuku est suspendue) : la dernière valeur l'emporte.
    val changes = Channel<Unit>(Channel.CONFLATED)
    launch {
        for (change in changes) {
            val value = readSetting(context, key.table, key.key)
            send(if (value == null) TileState(known = false) else TileState(active = value == key.on))
        }
    }
    changes.trySend(Unit)
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            changes.trySend(Unit)
        }
    }
    context.contentResolver.registerContentObserver(key.table.uriFor(key.key), false, observer)
    awaitClose {
        context.contentResolver.unregisterContentObserver(observer)
        changes.close()
    }
}.distinctUntilChanged()
