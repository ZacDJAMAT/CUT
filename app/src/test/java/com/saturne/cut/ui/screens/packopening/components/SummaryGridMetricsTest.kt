package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryGridMetricsTest {

    private val toleranceDp = 0.01f

    /** Marges haute (4 dp) et basse (8 dp) de la grille, ajoutées à la hauteur d'une carte. */
    private val verticalPaddingDp = 12f

    private fun cardHeight(cellWidthDp: Float) = cellWidthDp / CardDimensions.ASPECT_RATIO

    @Test
    fun portraitPhone_twoColumnsOf158Dp() {
        // 360 − 2 × 16 = 328 dp utiles ; deux colonnes séparées de 12 dp : (328 − 12) / 2 = 158 dp
        val height = summaryMinGridHeight(360.dp)

        assertEquals(cardHeight(158f) + verticalPaddingDp, height.value, toleranceDp)
        // Avec la réserve du bouton (60 + 8 + 16 dp), bien en deçà de la hauteur du bilan sur un téléphone en portrait :
        // le bouton y reste fixé en bas, comme avant
        assertTrue(height.value + 84f < 600f)
    }

    @Test
    fun wideLowWindow_usesWidenedCellsNotMinimumWidth() {
        // Écran partagé 411 dp : 379 dp utiles, toujours deux colonnes, mais élargies à 183,5 dp
        val height = summaryMinGridHeight(411.dp)

        assertEquals(cardHeight(183.5f) + verticalPaddingDp, height.value, toleranceDp)
        // L'ancien calcul (largeur minimale de 140 dp, sans marges) sous-estimait la hauteur d'une carte
        assertTrue(height.value > cardHeight(140f) + verticalPaddingDp + 70f)
    }

    @Test
    fun landscapePhone_fiveColumns() {
        // 800 − 32 = 768 dp utiles ; cinq colonnes : (768 − 4 × 12) / 5 = 144 dp
        assertEquals(cardHeight(144f) + verticalPaddingDp, summaryMinGridHeight(800.dp).value, toleranceDp)
    }

    @Test
    fun narrowWidth_singleColumnTakesAllInnerWidth() {
        // 200 − 32 = 168 dp : une seule colonne, qui prend toute la largeur utile
        assertEquals(cardHeight(168f) + verticalPaddingDp, summaryMinGridHeight(200.dp).value, toleranceDp)
    }

    @Test
    fun widthBelowMinimumCell_stillOneColumn() {
        // 100 − 32 = 68 dp, sous la largeur minimale : GridCells.Adaptive garde une colonne rétrécie
        assertEquals(cardHeight(68f) + verticalPaddingDp, summaryMinGridHeight(100.dp).value, toleranceDp)
    }
}
