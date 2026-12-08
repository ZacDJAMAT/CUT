package com.saturne.cut.ui.components.battle.card

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le désordre des autocollants est stable, borné, et varie d'une carte et d'une position à l'autre. */
class StickersTest {
    @Test fun noiseIsStableAndInRange() {
        for (id in listOf("0", "7", "12", "c4521", "x")) for (i in 0..2) for (salt in 1..3) {
            val n = stickerNoise(id, i, salt)
            assertEquals(n, stickerNoise(id, i, salt), 0f)
            assertTrue("$id/$i/$salt : $n", n in -1f..1f)
        }
    }

    @Test fun noiseVariesAcrossCardsPositionsAndSeeds() {
        val values = (0 until 40).map { stickerNoise(it.toString(), 0, 1) }.toSet()
        assertTrue("au moins 30 valeurs distinctes sur 40 cartes : ${values.size}", values.size >= 30)
        assertTrue(stickerNoise("a", 0, 1) != stickerNoise("a", 1, 1))
        assertTrue(stickerNoise("a", 0, 1) != stickerNoise("a", 0, 2))
    }

    @Test fun noiseSpreadsOverBothSignsLikeADisorder() {
        val all = (0 until 200).map { stickerNoise(it.toString(), 1, 2) }
        assertTrue(all.count { it < 0 } in 60..140)
        assertTrue(all.max() > 0.8f && all.min() < -0.8f)
    }

    @Test fun tiltStaysWithinEighteenDegrees() {
        for (i in 0 until 100) for (k in 0..2) assertTrue(stickerTilt(i.toString(), k) in -18f..18f)
    }
}
