package com.saturne.cut.ui.screens.battle

/**
 * Légalité d'une pose (carte, salle) pendant le survol d'un glisser, appelée à chaque image : cache à correspondance directe,
 * sans boxing ni allocation. Une collision recalcule simplement. À vider dès que la situation change.
 */
internal class PlacementCache {
    private val keys = IntArray(SIZE) { EMPTY }
    private val values = BooleanArray(SIZE)

    fun clear() = keys.fill(EMPTY)

    /** Résultat connu pour (carte [instanceId], salle [roomIndex]), sinon [compute] et le garde. */
    inline fun getOrPut(instanceId: Int, roomIndex: Int, compute: () -> Boolean): Boolean {
        val key = instanceId * ROOM_SLOTS + roomIndex
        val slot = key and (SIZE - 1)
        if (keyAt(slot) == key) return valueAt(slot)
        return compute().also { store(slot, key, it) }
    }

    @PublishedApi internal fun keyAt(slot: Int): Int = keys[slot]
    @PublishedApi internal fun valueAt(slot: Int): Boolean = values[slot]
    @PublishedApi internal fun store(slot: Int, key: Int, value: Boolean) {
        keys[slot] = key
        values[slot] = value
    }

    @PublishedApi internal companion object {
        const val SIZE = 64
        const val ROOM_SLOTS = 16
        const val EMPTY = -1
    }
}
