package com.karelisio.bulle.ui.components

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Icônes d'applis déjà chargées (partagées par le Volet, ses tuiles et ses listes). */
object BitmapCache {
    private val cache = LruCache<String, ImageBitmap>(96)

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

/**
 * Image chargée hors du fil principal (PackageManager, décodage) : immédiate si elle est déjà en
 * cache, sinon affichée dès qu'elle est prête. Évite les saccades à l'ouverture du Volet.
 */
@Composable
fun rememberCachedBitmap(key: String, load: () -> ImageBitmap?): ImageBitmap? {
    val bitmap by produceState(BitmapCache.get(key), key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { runCatching(load).getOrNull() }?.also { BitmapCache.put(key, it) }
        }
    }
    return bitmap
}
