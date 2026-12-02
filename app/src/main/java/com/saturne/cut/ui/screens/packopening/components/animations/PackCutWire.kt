package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/*
 * Fil lumineux de la découpe : un filament fin posé sur le bord coupé du corps (juste sous la ligne, pas sur le rabat),
 * du bord de départ jusqu'à la pointe de la découpe. Bien visible sans voler la vedette à l'éclair : un trait d'un dp et
 * demi, un halo cyan et une petite étincelle à la pointe qui grésille faiblement. NEUTRE (blanc et cyan) pour toutes les raretés, il passe la
 * main à l'éclair quand le sachet cède, puis au liseré du bord ouvert, de la même famille de couleurs.
 */

private val WireCore = 1.5.dp
private val WireHalo = 7.dp
private const val WIRE_CORE_ALPHA = 1f
private const val WIRE_HALO_ALPHA = 0.55f

/** Le fil s'allume sur les premiers pourcents de la découpe au lieu d'apparaître d'un coup. */
private const val WIRE_FADE_IN_PROGRESS = 0.04f

/** Étincelle à la pointe : petite lueur ronde, légèrement plus vive que le fil. */
private val SparkRadius = 9.dp
private const val SPARK_ALPHA = 1f

/**
 * Grésillement : deux sinus de fréquences entières sur l'horloge des pointillés (2,4 s), soit environ 10 et 17 Hz,
 * d'amplitude faible. Entières pour que la boucle de l'horloge ne crée pas de saut.
 */
private const val FLICKER_FREQ_A = 23f
private const val FLICKER_FREQ_B = 41f
private const val FLICKER_AMP_A = 0.07f
private const val FLICKER_AMP_B = 0.05f
private const val TWO_PI_F = (2 * PI).toFloat()

/** Le fil n'est qu'à peine visible au bord de départ et se renforce vers la pointe. */
private const val WIRE_TAIL_ALPHA = 0.45f
private const val WIRE_BODY_ALPHA = 0.9f
private const val WIRE_BODY_STOP = 0.7f
private const val HALO_TAIL_ALPHA = 0.2f
private const val HALO_BODY_ALPHA = 0.7f
private const val HALO_BODY_STOP = 0.6f
/** Cœur blanc de l'étincelle, puis bord cyan qui se fond. */
private const val SPARK_CORE_STOP = 0.25f
private const val SPARK_EDGE_STOP = 0.55f
private const val SPARK_EDGE_ALPHA = 0.6f

/*
 * Pinceaux en espace unité (voir UnitSpace.kt) : le long du fil, de 0 (bord de départ) à 1 (pointe), le trait se
 * renforce vers la pointe comme une traînée qui vient d'être tracée.
 */
private val WireCoreBrush = Brush.horizontalGradient(
    0f to Color.White.copy(alpha = WIRE_TAIL_ALPHA), WIRE_BODY_STOP to Color.White.copy(alpha = WIRE_BODY_ALPHA), 1f to Color.White,
    startX = 0f,
    endX = 1f,
)
private val WireHaloBrush = Brush.horizontalGradient(
    0f to RimCyan.copy(alpha = HALO_TAIL_ALPHA), HALO_BODY_STOP to RimCyan.copy(alpha = HALO_BODY_ALPHA), 1f to RimCyan,
    startX = 0f,
    endX = 1f,
)
private val SparkBrush = Brush.radialGradient(
    0f to Color.White, SPARK_CORE_STOP to Color.White, SPARK_EDGE_STOP to RimCyan.copy(alpha = SPARK_EDGE_ALPHA),
    1f to RimCyan.copy(alpha = 0f),
    center = Offset.Zero,
    radius = 1f,
)

/**
 * Fil lumineux de la découpe sur le bord coupé du corps, à l'ordonnée [lineY] : de son bord de départ ([fromRight])
 * jusqu'à la part coupée [progress] (0..1). [alpha] porte son apparition et sa disparition, [flicker] est une horloge
 * en boucle (0..1) qui le fait grésiller légèrement.
 */
internal fun DrawScope.drawCutWire(lineY: Float, progress: Float, fromRight: Boolean, alpha: Float, flicker: Float) {
    val strength = alpha * smoothstep(0f, WIRE_FADE_IN_PROGRESS, progress)
    if (strength <= 0f) return
    val phase = flicker * TWO_PI_F
    val buzz = 1f - FLICKER_AMP_A - FLICKER_AMP_B +
        FLICKER_AMP_A * sin(phase * FLICKER_FREQ_A) + FLICKER_AMP_B * sin(phase * FLICKER_FREQ_B)
    val core = WireCore.toPx()
    // Collé sous la ligne : le fil borde le corps, pas le rabat qui se soulève au-dessus
    val y = lineY + core / 2f
    val startX = if (fromRight) size.width else 0f
    val tipX = if (fromRight) size.width * (1f - progress) else size.width * progress
    alongSpan(startX, tipX, y) {
        drawLine(WireHaloBrush, Offset.Zero, Offset(1f, 0f), WireHalo.toPx(), alpha = WIRE_HALO_ALPHA * strength * buzz, blendMode = BlendMode.Plus)
        drawLine(WireCoreBrush, Offset.Zero, Offset(1f, 0f), core, alpha = WIRE_CORE_ALPHA * strength, blendMode = BlendMode.Plus)
    }
    val spark = SparkRadius.toPx()
    inEllipse(Offset(tipX, y), spark, spark) {
        drawCircle(SparkBrush, 1f, Offset.Zero, alpha = SPARK_ALPHA * strength * buzz, blendMode = BlendMode.Plus)
    }
}
