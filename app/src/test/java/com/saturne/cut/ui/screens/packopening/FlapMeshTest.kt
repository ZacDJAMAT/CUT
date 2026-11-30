package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.ui.screens.packopening.components.sealed.FLAP_MESH_COLS
import com.saturne.cut.ui.screens.packopening.components.sealed.FLAP_MESH_ROWS
import com.saturne.cut.ui.screens.packopening.components.sealed.FlapMesh
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FlapMeshTest {

    private val mesh = FlapMesh(width = WIDTH, lineY = LINE_Y, curlLiftPx = 10f)

    /** Grille au repos, calculée indépendamment du maillage : celle sur laquelle `drawBitmapMesh` répartit l'image. */
    private val flatGrid = FloatArray(VERTEX_COUNT * 2).also { grid ->
        for (row in 0..FLAP_MESH_ROWS) {
            for (col in 0..FLAP_MESH_COLS) {
                grid[FlapMesh.yIndex(col, row) - 1] = WIDTH * col / FLAP_MESH_COLS
                grid[FlapMesh.yIndex(col, row)] = LINE_Y * row / FLAP_MESH_ROWS
            }
        }
    }

    @Test
    fun arraysHaveTheGridSize() {
        assertEquals(VERTEX_COUNT * 2, mesh.vertices.size)
        assertEquals(VERTEX_COUNT, mesh.colors.size)
    }

    @Test
    fun newMeshIsFlat() {
        assertFlat()
    }

    @Test
    fun atRestTheGridIsFlatWithItsBottomRowOnTheLine() {
        mesh.deform(cut = 0.7f, fromRight = false, flight = 0f)
        mesh.deform(cut = 0f, fromRight = false, flight = 0f)
        assertFlat()
        mesh.deform(cut = 0f, fromRight = true, flight = 0f)
        assertFlat()
    }

    @Test
    fun deformingReusesTheSameArrays() {
        val vertices = mesh.vertices
        val colors = mesh.colors
        mesh.deform(cut = 0.6f, fromRight = true, flight = 0f)
        mesh.deform(cut = 1f, fromRight = true, flight = 0.5f)
        assertSame(vertices, mesh.vertices)
        assertSame(colors, mesh.colors)
    }

    @Test
    fun curlLiftsOnlyTheAlreadyCutSide() {
        mesh.deform(cut = 0.5f, fromRight = false, flight = 0f)
        assertTrue(mesh.vertices[FlapMesh.yIndex(0, FLAP_MESH_ROWS)] < LINE_Y)
        assertEquals(LINE_Y, mesh.vertices[FlapMesh.yIndex(FLAP_MESH_COLS, FLAP_MESH_ROWS)], EPS)
        mesh.deform(cut = 0.5f, fromRight = true, flight = 0f)
        assertTrue(mesh.vertices[FlapMesh.yIndex(FLAP_MESH_COLS, FLAP_MESH_ROWS)] < LINE_Y)
        assertEquals(LINE_Y, mesh.vertices[FlapMesh.yIndex(0, FLAP_MESH_ROWS)], EPS)
    }

    @Test
    fun ribbonTwistsTheFlapOnceItFlies() {
        mesh.deform(cut = 0f, fromRight = false, flight = 0.5f)
        val moved = (0..FLAP_MESH_COLS).any { col ->
            abs(mesh.vertices[FlapMesh.yIndex(col, FLAP_MESH_ROWS)] - LINE_Y) > 1f
        }
        assertTrue(moved)
    }

    private fun assertFlat() {
        assertArrayEquals(flatGrid, mesh.vertices, EPS)
        for (col in 0..FLAP_MESH_COLS) {
            assertEquals(LINE_Y, mesh.vertices[FlapMesh.yIndex(col, FLAP_MESH_ROWS)], EPS)
            assertEquals(0f, mesh.vertices[FlapMesh.yIndex(col, 0)], EPS)
        }
    }

    private companion object {
        const val WIDTH = 270f
        const val LINE_Y = 36f
        const val VERTEX_COUNT = (FLAP_MESH_COLS + 1) * (FLAP_MESH_ROWS + 1)
        const val EPS = 0.001f
    }
}
