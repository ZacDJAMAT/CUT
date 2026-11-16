package com.saturne.cut.ui.components.battle

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** Hexagone « pointe en haut ». Objet unique : aucune allocation par composable. */
object HexagonShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(hexagonPath(size.width, size.height))
}

/** Octogone régulier (8 faces), coins coupés à environ 29 % de la taille. Objet unique : aucune allocation par composable. */
object OctagonShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val cx = w * 0.29f
        val cy = h * 0.29f
        val path = Path().apply {
            moveTo(cx, 0f); lineTo(w - cx, 0f); lineTo(w, cy); lineTo(w, h - cy)
            lineTo(w - cx, h); lineTo(cx, h); lineTo(0f, h - cy); lineTo(0f, cy)
            close()
        }
        return Outline.Generic(path)
    }
}

fun hexagonPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w / 2f, 0f)
    lineTo(w, h * 0.25f)
    lineTo(w, h * 0.75f)
    lineTo(w / 2f, h)
    lineTo(0f, h * 0.75f)
    lineTo(0f, h * 0.25f)
    close()
}

/** Parallélogramme (boutons et bandeaux obliques). [slantPx] = décalage horizontal des coins. */
class SlantedShape(private val slantPx: Float, private val leaning: Boolean = true) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = slantPx.coerceAtMost(size.width / 3f)
        val p = Path().apply {
            if (leaning) {
                moveTo(s, 0f); lineTo(size.width, 0f); lineTo(size.width - s, size.height); lineTo(0f, size.height)
            } else {
                moveTo(0f, 0f); lineTo(size.width - s, 0f); lineTo(size.width, size.height); lineTo(s, size.height)
            }
            close()
        }
        return Outline.Generic(p)
    }
}
