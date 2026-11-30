package com.karelisio.bulle.modules.volet.media

import android.media.AudioAttributes
import android.os.IBinder

/**
 * Routage audio exécuté dans le processus shell de Shizuku (MODIFY_AUDIO_ROUTING accordée au shell) :
 * périphérique de sortie préféré de la stratégie « média » d'Android, comme le sélecteur de sortie
 * du système. Commandes (jamais passées à sh) :
 *  - `bulle-audio prefer <type> <adresse>` : envoie le son des médias vers cet appareil ;
 *  - `bulle-audio clear` : rend le choix au système (dernier appareil connecté).
 * API système atteintes par réflexion (classes masquées du SDK public).
 */
object AudioRouteShell {
    const val PREFIX = "bulle-audio"
    private const val ROLE_OUTPUT = 2 // AudioDeviceAttributes.ROLE_OUTPUT
    private val ADDRESS = Regex("[0-9A-Za-z:_.\\-]*")

    fun intercept(command: String): Pair<Int, String>? {
        val parts = command.trim().split(' ').filter { it.isNotEmpty() }
        if (parts.firstOrNull() != PREFIX) return null
        return try {
            when (parts.getOrNull(1)) {
                "prefer" -> {
                    val type = parts.getOrNull(2)?.toIntOrNull() ?: return -1 to "type manquant"
                    val address = parts.getOrNull(3).orEmpty()
                    if (!ADDRESS.matches(address)) return -1 to "adresse invalide"
                    prefer(type, address)
                }
                "clear" -> clear()
                else -> -1 to "commande inconnue"
            }
        } catch (t: Throwable) {
            val cause = (t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
            -1 to "${cause.javaClass.simpleName}: ${cause.message}"
        }
    }

    private fun audioService(): Any {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, "audio") as IBinder
        return Class.forName("android.media.IAudioService\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder)!!
    }

    /** Identifiant de la stratégie audio qui couvre l'usage « média ». */
    private fun mediaStrategyId(audio: Any): Int {
        val strategies: List<*> = runCatching {
            Class.forName("android.media.audiopolicy.AudioProductStrategy")
                .getMethod("getAudioProductStrategies").invoke(null) as List<*>
        }.getOrNull() ?: audio.javaClass.methods
            .first { it.parameterTypes.isEmpty() && it.name.endsWith("AudioProductStrategies") }
            .invoke(audio) as List<*>
        val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
        val strategy = strategies.filterNotNull().first {
            it.javaClass.getMethod("supportsAudioAttributes", AudioAttributes::class.java).invoke(it, media) == true
        }
        return strategy.javaClass.getMethod("getId").invoke(strategy) as Int
    }

    private fun prefer(type: Int, address: String): Pair<Int, String> {
        val audio = audioService()
        val id = mediaStrategyId(audio)
        val device = Class.forName("android.media.AudioDeviceAttributes")
            .getConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
            .newInstance(ROLE_OUTPUT, type, address)
        val method = audio.javaClass.methods.first { it.name == "setPreferredDevicesForStrategy" && it.parameterTypes.size == 2 }
        val result = method.invoke(audio, id, listOf(device))
        return if (result == null || result == 0) 0 to "ok (stratégie $id)" else -1 to "refusé ($result)"
    }

    private fun clear(): Pair<Int, String> {
        val audio = audioService()
        val id = mediaStrategyId(audio)
        val method = audio.javaClass.methods.first { it.name == "removePreferredDevicesForStrategy" && it.parameterTypes.size == 1 }
        val result = method.invoke(audio, id)
        return if (result == null || result == 0) 0 to "ok (stratégie $id)" else -1 to "refusé ($result)"
    }
}
