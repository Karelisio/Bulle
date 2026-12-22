package com.karelisio.bulle.core.island

import android.os.SystemClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest

/** Retire les contenus à leur expiration ([IslandContent.expiresAt]), sans scrutation. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T : IslandContent> Flow<List<T>>.withoutExpired(): Flow<List<T>> = transformLatest { list ->
    var alive = list
    while (true) {
        val now = SystemClock.elapsedRealtime()
        alive = alive.filter { (it.expiresAt ?: Long.MAX_VALUE) > now }
        emit(alive)
        val next = alive.mapNotNull { it.expiresAt }.minOrNull() ?: break
        delay((next - now).coerceAtLeast(1))
    }
}
