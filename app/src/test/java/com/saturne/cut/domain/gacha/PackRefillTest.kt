package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.PackRefill.FULL_WINDOW_MS
import com.saturne.cut.domain.gacha.PackRefill.MAX_STOCK
import com.saturne.cut.domain.gacha.PackRefill.REFILL_INTERVAL_MS
import com.saturne.cut.domain.gacha.model.PackStock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PackRefillTest {
    private val now = 1_800_000_000_000L

    @Test fun `rythme choisi un pack toutes les 10 minutes, 5 au plus, plein en 50 minutes`() {
        assertEquals(5, MAX_STOCK)
        assertEquals(10 * 60 * 1000L, REFILL_INTERVAL_MS)
        assertEquals(50 * 60 * 1000L, FULL_WINDOW_MS)
    }

    @Test fun `sans ancre le stock est plein, sans prochain pack`() {
        assertEquals(PackStock.Limited(MAX_STOCK, null), PackRefill.stockAt(null, now))
    }

    @Test fun `une ancre tres ancienne ne cumule pas au dela du plafond`() {
        assertEquals(PackStock.Limited(MAX_STOCK, null), PackRefill.stockAt(now - 100 * FULL_WINDOW_MS, now))
    }

    @Test fun `ancre a l'instant stock vide, prochain pack dans un intervalle`() {
        val stock = PackRefill.stockAt(now, now)
        assertEquals(PackStock.Limited(0, now + REFILL_INTERVAL_MS), stock)
        assertFalse(stock.canOpen)
    }

    @Test fun `un pack de plus a chaque intervalle, exactement a l'echeance`() {
        val anchor = now - 2 * REFILL_INTERVAL_MS - 1
        assertEquals(PackStock.Limited(2, anchor + 3 * REFILL_INTERVAL_MS), PackRefill.stockAt(anchor, now))
        assertEquals(2, PackRefill.stockAt(anchor, anchor + 3 * REFILL_INTERVAL_MS - 1).available)
        assertEquals(3, PackRefill.stockAt(anchor, anchor + 3 * REFILL_INTERVAL_MS).available)
    }

    @Test fun `horloge reculee zero pack, prochain dans un intervalle au plus, jamais negatif`() {
        val stock = PackRefill.stockAt(now + 3 * FULL_WINDOW_MS, now)
        assertEquals(PackStock.Limited(0, now + REFILL_INTERVAL_MS), stock)
        assertNull(PackRefill.afterOpening(now + 3 * FULL_WINDOW_MS, now))
    }

    @Test fun `ouvrir depuis un stock plein laisse 4 packs et le prochain dans un intervalle`() {
        val anchor = PackRefill.afterOpening(null, now)
        assertEquals(PackStock.Limited(MAX_STOCK - 1, now + REFILL_INTERVAL_MS), PackRefill.stockAt(anchor, now))
    }

    @Test fun `ouvrir avance l'ancre d'un intervalle`() {
        val anchor = now - 3 * REFILL_INTERVAL_MS
        assertEquals(anchor + REFILL_INTERVAL_MS, PackRefill.afterOpening(anchor, now))
    }

    @Test fun `stock vide l'ouverture est refusee`() {
        assertNull(PackRefill.afterOpening(now, now))
        assertNull(PackRefill.afterOpening(now - REFILL_INTERVAL_MS + 1, now))
    }

    @Test fun `cinq ouvertures d'affilee vident le stock, la sixieme est refusee`() {
        var anchor: Long? = null
        repeat(MAX_STOCK) { anchor = PackRefill.afterOpening(anchor, now) }
        assertEquals(PackStock.Limited(0, now + REFILL_INTERVAL_MS), PackRefill.stockAt(anchor, now))
        assertNull(PackRefill.afterOpening(anchor, now))
    }

    @Test fun `ouvertures au hasard jamais plus d'un pack par intervalle en moyenne, ancre jamais dans le futur`() {
        val random = Random(42)
        var anchor: Long? = null
        var clock = now
        var opened = 0
        repeat(5_000) {
            clock += random.nextLong(0, 3 * REFILL_INTERVAL_MS)
            val stock = PackRefill.stockAt(anchor, clock)
            assertTrue(stock.available in 0..MAX_STOCK)
            val next = PackRefill.afterOpening(anchor, clock)
            assertEquals(stock.canOpen, next != null)
            if (next != null) {
                assertTrue(next <= clock)
                anchor?.let { assertTrue(next >= it + REFILL_INTERVAL_MS) }
                anchor = next
                opened++
            }
        }
        assertTrue(opened <= MAX_STOCK + (clock - now) / REFILL_INTERVAL_MS)
    }

    @Test fun `ouvrir plusieurs packs avance l'ancre d'autant d'intervalles`() {
        val anchor = now - 3 * REFILL_INTERVAL_MS
        assertEquals(anchor + 3 * REFILL_INTERVAL_MS, PackRefill.afterOpening(anchor, now, count = 3))
        assertEquals(PackStock.Limited(0, now + REFILL_INTERVAL_MS), PackRefill.stockAt(anchor + 3 * REFILL_INTERVAL_MS, now))
    }

    @Test fun `ouvrir plus de packs que le stock est refuse sans rien retirer`() {
        assertNull(PackRefill.afterOpening(now - 3 * REFILL_INTERVAL_MS, now, count = 4))
        assertNull(PackRefill.afterOpening(null, now, count = MAX_STOCK + 1))
    }

    @Test fun `tout le stock plein d'un coup laisse un stock vide`() {
        val anchor = PackRefill.afterOpening(null, now, count = MAX_STOCK)
        assertEquals(now, anchor)
        assertEquals(0, PackRefill.stockAt(anchor, now).available)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `ouvrir zero pack est une erreur`() {
        PackRefill.afterOpening(null, now, count = 0)
    }
}
