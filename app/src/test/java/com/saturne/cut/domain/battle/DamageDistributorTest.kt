package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.engine.DamageDistributor
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** CineClap/02-regles/regles-combat.md section 6 : répartition entière de l'ATK. */
class DamageDistributorTest {
    @Test
    fun sevenOnThree_givesThreeTwoTwo() {
        val out = IntArray(3)
        assertEquals(0, DamageDistributor.distribute(7, 3, out))
        assertArrayEquals(intArrayOf(3, 2, 2), out)
    }

    @Test
    fun twoOnThree_givesOneOneZero() {
        val out = IntArray(3)
        DamageDistributor.distribute(2, 3, out)
        assertArrayEquals(intArrayOf(1, 1, 0), out)
    }

    @Test
    fun zeroAtk_givesZeros() {
        val out = intArrayOf(9, 9, 9)
        DamageDistributor.distribute(0, 3, out)
        assertArrayEquals(intArrayOf(0, 0, 0), out)
    }

    @Test
    fun noTarget_everythingIsLost() {
        assertEquals(5, DamageDistributor.distribute(5, 0, IntArray(4)))
    }

    @Test
    fun property_sumReceivedEqualsAtk() {
        val random = Random(42)
        val out = IntArray(4)
        repeat(10_000) {
            val atk = random.nextInt(0, 80)
            val n = random.nextInt(1, 5)
            val lost = DamageDistributor.distribute(atk, n, out)
            assertEquals(0, lost)
            assertEquals(atk, (0 until n).sumOf { out[it] })
            for (i in 1 until n) assertTrue(out[i - 1] >= out[i] && out[i - 1] - out[i] <= 1)
        }
    }
}
