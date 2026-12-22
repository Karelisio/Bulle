package com.karelisio.bulle.island

/** Repère une oscillation : [limit] bascules ou plus en [windowMs] (logique pure, testée). */
internal class FlapGuard(private val limit: Int, private val windowMs: Long) {
    private val flips = ArrayDeque<Long>()

    /** Compte une bascule à l'instant [now] ; vrai si cela oscille. */
    fun isFlapping(now: Long): Boolean {
        flips.addLast(now)
        while (now - flips.first() > windowMs) flips.removeFirst()
        return flips.size >= limit
    }

    fun clear() = flips.clear()
}
