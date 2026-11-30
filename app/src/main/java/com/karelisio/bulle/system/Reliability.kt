package com.karelisio.bulle.system

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.karelisio.bulle.island.IslandAccessibilityService
import java.util.concurrent.TimeUnit

/** Tout ce qui garde l'île en vie : service de maintien, surveillance, réactivation. */
object Reliability {

    private const val TAG = "Reliability"
    private const val REBIND_DELAY_MS = 800L
    private const val WATCHDOG = "bulle-watchdog"

    fun accessibilityComponent(context: Context) =
        ComponentName(context, IslandAccessibilityService::class.java)

    /** Le service est-il coché dans les réglages d'accessibilité ? */
    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        val me = accessibilityComponent(context)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    /** WRITE_SECURE_SETTINGS accordée via adb ? */
    fun canWriteSecureSettings(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /**
     * Réactive le service d'accessibilité (nécessite WRITE_SECURE_SETTINGS).
     * Avec [forceRebind], le retire puis le remet pour forcer le système à le relier.
     */
    fun reenableAccessibility(context: Context, forceRebind: Boolean = false): Boolean {
        if (!canWriteSecureSettings(context)) return false
        return try {
            val cr = context.contentResolver
            val key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            val me = accessibilityComponent(context)
            val others = Settings.Secure.getString(cr, key).orEmpty()
                .split(':')
                .filter { it.isNotBlank() && ComponentName.unflattenFromString(it) != me }
            val enable = {
                runCatching {
                    Settings.Secure.putString(cr, key, (others + me.flattenToString()).joinToString(":"))
                    Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                }.onFailure { Log.w(TAG, "Réactivation refusée", it) }
            }
            if (forceRebind) {
                // Retrait puis remise différée : deux écritures immédiates peuvent être fusionnées
                // par l'observateur du système, qui ne relierait alors jamais le service.
                Settings.Secure.putString(cr, key, others.joinToString(":"))
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ enable() }, REBIND_DELAY_MS)
            } else {
                enable()
            }
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Réactivation refusée", e)
            false
        }
    }

    /**
     * Comme [reenableAccessibility], mais attend la seconde écriture de la reliaison forcée :
     * l'appelant (receiver en goAsync, worker) ne rend la main qu'une fois le service recoché.
     * Sinon, un processus gelé ou tué pendant le délai laissait l'accessibilité décochée.
     */
    suspend fun reenableAccessibilityAwait(context: Context, forceRebind: Boolean = false): Boolean {
        if (!forceRebind) return reenableAccessibility(context)
        if (!canWriteSecureSettings(context)) return false
        return try {
            val cr = context.contentResolver
            val key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            val me = accessibilityComponent(context)
            val others = Settings.Secure.getString(cr, key).orEmpty()
                .split(':')
                .filter { it.isNotBlank() && ComponentName.unflattenFromString(it) != me }
            Settings.Secure.putString(cr, key, others.joinToString(":"))
            try {
                kotlinx.coroutines.delay(REBIND_DELAY_MS)
            } finally {
                // Même annulé, on remet le service : ne jamais le laisser décoché.
                Settings.Secure.putString(cr, key, (others + me.flattenToString()).joinToString(":"))
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            }
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Réactivation refusée", e)
            false
        }
    }

    /**
     * Un module de Bulle a-t-il besoin du service d'accessibilité ? Sinon (tout coupé dans Bulle),
     * la surveillance ne le recoche pas : l'utilisateur l'a peut-être décoché volontairement.
     */
    suspend fun serviceWanted(context: Context): Boolean {
        val s = runCatching { com.karelisio.bulle.core.settings.SettingsRepository.current(context) }.getOrNull()
            ?: return true
        return s.islandEnabled || s.volet.enabled || s.halo.enabled || s.edges.enabled || s.standby.enabled
    }

    /** Démarre le service de maintien et programme la surveillance. Idempotent. */
    fun ensureRunning(context: Context) {
        KeepAliveService.start(context)
        scheduleWatchdog(context)
    }

    fun scheduleWatchdog(context: Context) {
        val request = PeriodicWorkRequestBuilder<WatchdogWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WATCHDOG, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
