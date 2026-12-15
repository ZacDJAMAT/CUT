package com.saturne.cut.tools.ai

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.pow

class EloFitTest {
    /** Des scores produits par des notes connues redonnent ces notes, tournoi complet ou non. */
    @Test fun recoversKnownRatings() {
        val truth = doubleArrayOf(1000.0, 1120.0, 1250.0, 1300.0, 1600.0)
        fun p(i: Int, j: Int) = 1 / (1 + 10.0.pow(-(truth[i] - truth[j]) / 400))
        val all = (0 until 5).flatMap { i -> (i + 1 until 5).map { j -> Matchup(j, i, p(j, i), 1000) } }
        val fit = EloFit.fit(5, all)
        for (i in 0 until 5) assertEquals(truth[i], fit[i], 1.0)
        // Sans les duels directs 0-4 et 1-4 : les notes se déduisent par transitivité
        val partial = all.filter { !(it.first == 4 && it.second <= 1) }
        for (i in 0 until 5) assertEquals(truth[i], EloFit.fit(5, partial)[i], 1.0)
    }
}
