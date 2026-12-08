package com.saturne.cut.ui.screens.tutorial

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import kotlin.math.ceil

/** Interligne de la réplique ; le fondu des bords fait une ligne de haut. */
private const val LINE_HEIGHT_SP = 23

/**
 * La réplique : la partie pas encore tapée est déjà là, transparente, pour que le cadre ne change pas de taille.
 * TalkBack lit toujours la réplique entière, dès qu'elle change. [backToTop] : étape d'action, la consigne ouvre la
 * réplique ; une fois tapée, la réplique revient en haut pour la montrer.
 */
@Composable
internal fun LineText(
    text: String,
    lineKey: Int,
    typewriter: Typewriter,
    backToTop: Boolean,
    motion: Boolean,
    modifier: Modifier = Modifier,
) {
    val shown = typewriter.shown.coerceAtMost(text.length)
    val styled = buildAnnotatedString {
        append(text.substring(0, shown))
        withStyle(SpanStyle(color = Color.Transparent)) { append(text.substring(shown)) }
    }
    val scroll = remember(lineKey) { ScrollState(0) }
    var layout by remember(lineKey) { mutableStateOf<TextLayoutResult?>(null) }
    // Grande police, petit écran : la réplique défile avec la machine à écrire, la ligne en cours reste visible. Le haut
    // visible tombe toujours sur le haut d'une ligne : aucune ligne coupée en deux
    LaunchedEffect(shown, layout) {
        val result = layout ?: return@LaunchedEffect
        if (typewriter.done || shown == 0) return@LaunchedEffect
        val bottom = result.getLineBottom(result.getLineForOffset(shown - 1))
        val target = lineTopAtOrBelow(result, bottom - scroll.viewportSize)
        if (target > scroll.value) scroll.scrollTo(target)
    }
    // Le cadre grandit (dictaphone replacé, place libérée) : le défilement, ramené à sa nouvelle limite, ne tombe plus
    // sur un haut de ligne. Il remonte au haut de la ligne coupée, qui redevient entière
    LaunchedEffect(scroll.maxValue, layout) {
        val result = layout ?: return@LaunchedEffect
        val aligned = lineTopAtOrAbove(result, scroll.value)
        if (aligned != scroll.value) scroll.scrollTo(aligned)
    }
    LaunchedEffect(lineKey, typewriter.done, backToTop) {
        if (!backToTop || !typewriter.done || scroll.value == 0) return@LaunchedEffect
        if (motion) scroll.animateScrollTo(0) else scroll.scrollTo(0)
    }
    val fade = with(LocalDensity.current) { LINE_HEIGHT_SP.sp.toPx() }
    Box(
        modifier
            .fillMaxWidth()
            // Le fondu est un masque sur le texte, pas un dégradé peint par-dessus : pas de bande sombre sur le fond
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val top = scroll.canScrollBackward
                // Pendant la frappe, le bas n'est que du texte encore transparent : rien à signaler, et la ligne tapée
                // (en bas) reste nette
                val bottom = scroll.canScrollForward && typewriter.done
                if (!top && !bottom || size.height <= 0f) return@drawWithContent
                val edge = (fade / size.height).coerceAtMost(0.5f)
                drawRect(
                    Brush.verticalGradient(
                        0f to if (top) Color.Transparent else Color.Black,
                        edge to Color.Black,
                        1f - edge to Color.Black,
                        1f to if (bottom) Color.Transparent else Color.Black,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { typewriter.complete() }
            // Avant le défilement : le nœud lu par TalkBack a les bornes de la fenêtre visible, pas celles du texte défilé
            // (qui débordaient sous les boutons). La réplique entière est dans sa description : rien à faire défiler
            .clearAndSetSemantics {
                contentDescription = text
                liveRegion = LiveRegionMode.Polite
            }
            .verticalScroll(scroll),
    ) {
        Text(styled, color = BattleColors.OnDark, fontSize = 16.sp, lineHeight = LINE_HEIGHT_SP.sp, onTextLayout = { layout = it })
    }
}

/** Haut de la première ligne qui commence à [y] ou plus bas (en pixels). */
private fun lineTopAtOrBelow(layout: TextLayoutResult, y: Float): Int {
    if (y <= 0f) return 0
    val line = layout.getLineForVerticalPosition(y)
    val top = layout.getLineTop(line)
    val aligned = if (top < y && line + 1 < layout.lineCount) layout.getLineTop(line + 1) else top
    return ceil(aligned).toInt()
}

/** Haut de la ligne qui contient [y] (en pixels) : la ligne coupée en haut redevient entière. */
private fun lineTopAtOrAbove(layout: TextLayoutResult, y: Int): Int =
    if (y <= 0) 0 else ceil(layout.getLineTop(layout.getLineForVerticalPosition(y.toFloat()))).toInt()
