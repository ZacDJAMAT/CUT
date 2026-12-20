package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.SEAL_TOP_FRACTION
import com.saturne.cut.ui.screens.packopening.components.animations.lerpFloat
import kotlin.math.abs
import kotlin.math.min

/** Taille du sachet, celle de `BoosterPackTemplate`. */
internal val PackWidth = 270.dp
internal val PackHeight = 465.dp

/**
 * Hauteur de la ligne de découpe, en fraction du sachet : pile à la fin de la bande argentée du haut, là où commence
 * l'illustration. On coupe le « dessus » du sachet, pas son dessin.
 */
internal const val CUT_LINE_FRACTION = SEAL_TOP_FRACTION

/**
 * Approché, le sachet grossit au plus de ce facteur (moins sur un écran étroit) et son haut se place à cette fraction
 * de la hauteur de l'écran. Le zoom reste faible pour que la ligne ne touche pas les bords réservés au geste « retour ».
 */
private const val MAX_FOCUS_SCALE = 1.12f
private const val FOCUS_TOP_FRACTION = 0.34f

/** La lampe du projecteur est juste au-dessus de l'écran, en fraction de sa hauteur. */
private const val LAMP_Y_FRACTION = -0.05f

/** En vol, le rabat monte de cette fraction de la hauteur du sachet, et dépasse le bord droit d'une marge (sa rotation). */
private const val FLAP_EXIT_RISE_FRACTION = 0.12f
private const val FLAP_EXIT_OVERSHOOT_FRACTION = 0.25f

/**
 * Écart vertical toléré entre le doigt et la ligne pour commencer, puis pour continuer la découpe. Bien plus large que
 * le trait affiché : un doigt posé un peu trop haut ou trop bas veut quand même couper.
 */
private val CutStartTolerance = 80.dp
private val CutKeepTolerance = 120.dp

/** Android n'accepte que 200 dp de bandes d'exclusion des gestes système par bord. */
private val MaxExclusionHeight = 200.dp

/** Position d'un doigt par rapport à la ligne de découpe. */
internal class CutProbe(
    /** Abscisse le long de la ligne : 0 = bord gauche du sachet, 1 = bord droit (peut en sortir). */
    val xFraction: Float,
    /**
     * Assez près de la ligne pour y commencer une découpe, n'importe où sur sa hauteur, y compris à côté du sachet
     * jusqu'au bord de l'écran ; la zone de départ (près d'un bord, pas au milieu) est vérifiée par [CutTracker].
     */
    val canStart: Boolean,
    /** Encore assez près de la ligne pour continuer la découpe. */
    val isOnLine: Boolean,
)

/**
 * Passage entre l'écran et le sachet, dans un conteneur de taille [container]. [focus] va de 0 (en lévitation) à 1
 * (approché pour la découpe) ; [bob] est le décalage vertical de la lévitation, en pixels. [sideSafePx] est la marge
 * à laisser de chaque côté du sachet approché, hors des zones du geste système « retour ».
 *
 * Le sachet est posé en haut du conteneur (`Alignment.TopCenter`) et placé par [translationY]. Toutes les ordonnées se
 * calculent depuis le haut sur [referenceHeight], une hauteur figée mesurée sans approche : quand la barre de
 * navigation disparaît à l'approche, le conteneur grandit par le bas sans que le sachet, la ligne ou la lampe bougent.
 *
 * [restingBottomInsetPx] : bas du conteneur recouvert au repos (barre des boutons). Seule la position de repos s'en
 * écarte ; l'approche, la ligne de découpe et la lampe n'en dépendent pas.
 */
internal class PackGeometry(
    private val container: Size,
    private val referenceHeight: Float,
    private val pack: Size,
    sideSafePx: Float,
    private val startTolerancePx: Float,
    private val keepTolerancePx: Float,
    private val maxExclusionHeightPx: Float,
    private val restingBottomInsetPx: Float = 0f,
) {
    /**
     * Centre au repos : au milieu de la place laissée par la barre du bas ; sur un écran trop court, le haut du sachet
     * reste dans le conteneur (comme centré si le sachet est plus haut que lui) et la barre ne couvre que son bas.
     */
    private val restingCenterY: Float =
        maxOf((referenceHeight - restingBottomInsetPx) / 2f, minOf(pack.height, referenceHeight) / 2f)

    /** Sans borne basse : sur un écran très étroit, le sachet rapetisse plutôt que de déborder sur les bords. */
    val focusScale: Float = min(MAX_FOCUS_SCALE, (container.width - 2f * sideSafePx) / pack.width)

    fun scale(focus: Float): Float = lerpFloat(1f, focusScale, focus)

    /** Ordonnée à l'écran du centre du sachet : au-dessus de la barre au repos ([restingCenterY]), plus haut approché. */
    fun centerY(focus: Float, bob: Float): Float {
        val focusedCenter = referenceHeight * FOCUS_TOP_FRACTION + pack.height * focusScale / 2f
        return lerpFloat(restingCenterY, focusedCenter, focus) + bob
    }

    /** Décalage vertical du sachet posé en haut du conteneur (son centre de mise en page est à la mi-hauteur du sachet). */
    fun translationY(focus: Float, bob: Float): Float = centerY(focus, bob) - pack.height / 2f

    /** Ordonnée à l'écran de la ligne de découpe. */
    fun lineScreenY(focus: Float, bob: Float): Float =
        centerY(focus, bob) + (CUT_LINE_FRACTION - 0.5f) * pack.height * scale(focus)

    /** Largeur de l'ouverture à l'écran. */
    fun mouthWidth(focus: Float): Float = pack.width * scale(focus)

    /** Ordonnée du haut de l'instruction : au-dessus du sachet approché. */
    val instructionY: Float get() = referenceHeight * FOCUS_TOP_FRACTION / 2f

    /** Lampe du projecteur, à l'écran : au milieu, juste au-dessus du bord haut. */
    val lamp: Offset get() = Offset(container.width / 2f, referenceHeight * LAMP_Y_FRACTION)

    /** Cible du projecteur : le milieu de l'ouverture du sachet approché, au repos (sans lévitation). */
    val spotTarget: Offset get() = Offset(container.width / 2f, lineScreenY(focus = 1f, bob = 0f))

    /** Distance (dans le repère du sachet) à parcourir pour sortir le sachet par le bas de l'écran. */
    fun exitDistance(focus: Float): Float = container.height / scale(focus)

    /**
     * Trajet complet du rabat jusqu'à sortir par la droite de l'écran, dans le repère du sachet NON mis à l'échelle
     * (celui du `graphicsLayer` du rabat dans `FloatingPack`, que l'échelle du sachet multiplie ensuite) : x vers la
     * droite, y vers le bas (négatif = vers le haut). À multiplier par la progression de `OpeningTimeline.flapFlight`.
     */
    fun flapExit(focus: Float): Offset {
        val s = scale(focus)
        // Le bord gauche du rabat doit passer le bord droit de l'écran : (largeur écran + largeur du sachet) / 2, à l'échelle
        val toRightEdge = (container.width + pack.width * s) / (2f * s)
        return Offset(
            x = toRightEdge + pack.width * FLAP_EXIT_OVERSHOOT_FRACTION,
            y = -pack.height * FLAP_EXIT_RISE_FRACTION,
        )
    }

    /**
     * Bande à soustraire au geste système « retour » pendant la découpe : toute la largeur, centrée sur la ligne du
     * sachet approché, de la hauteur de la tolérance de découpe (bornée à la limite imposée par Android).
     */
    fun exclusionBand(): Rect {
        val lineY = lineScreenY(focus = 1f, bob = 0f)
        val half = min(keepTolerancePx, maxExclusionHeightPx / 2f)
        return Rect(0f, lineY - half, container.width, lineY + half)
    }

    fun contains(point: Offset, focus: Float, bob: Float): Boolean {
        val s = scale(focus)
        return abs(point.x - container.width / 2f) <= pack.width * s / 2f &&
            abs(point.y - centerY(focus, bob)) <= pack.height * s / 2f
    }

    fun probe(point: Offset, focus: Float, bob: Float): CutProbe {
        val width = mouthWidth(focus)
        val xFraction = (point.x - (container.width - width) / 2f) / width
        val distance = abs(point.y - lineScreenY(focus, bob))
        return CutProbe(
            xFraction = xFraction,
            canStart = distance <= startTolerancePx,
            isOnLine = distance <= keepTolerancePx,
        )
    }
}

/**
 * [referenceHeight] : hauteur du conteneur figée sans approche ; [restingBottomInset] : bas recouvert au repos
 * (voir [PackGeometry]).
 */
internal fun Density.packGeometry(container: Size, referenceHeight: Float, sideSafe: Dp, restingBottomInset: Dp) = PackGeometry(
    container = container,
    referenceHeight = referenceHeight,
    pack = Size(PackWidth.toPx(), PackHeight.toPx()),
    sideSafePx = sideSafe.toPx(),
    startTolerancePx = CutStartTolerance.toPx(),
    keepTolerancePx = CutKeepTolerance.toPx(),
    maxExclusionHeightPx = MaxExclusionHeight.toPx(),
    restingBottomInsetPx = restingBottomInset.toPx(),
)
