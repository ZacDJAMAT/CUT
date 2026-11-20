package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.random.Random

private const val FIRE_PARTICLES = 320
private const val EMBER_COUNT = 90
private const val ASH_FLAKES = 220
private const val FILM_SCRAPS = 26

/**
 * Aspect d'une classe d'étincelles, mesuré image par image sur FireSparks.mp4 (4 700 étincelles suivies sur 115 images) :
 * couleur du pic de luminosité sur fond noir, longueur et épaisseur médianes en pixels de la vidéo (854 × 480).
 * Les plus vives (`core` non nul) ont un cœur jaune-orangé dans un halo orangé ; les autres sont des traînées rouges de plus en plus
 * sombres et fines. Elles sont dessinées en addition (`BlendMode.Plus`) : sur du noir on retrouve exactement ces couleurs.
 */
internal class SparkLook(val color: Color, val core: Color?, val lengthPx: Float, val widthPx: Float)

internal val SparkHot = SparkLook(Color(240, 132, 70), Color(255, 177, 85), lengthPx = 12f, widthPx = 3.2f) // ~8 % des étincelles
internal val SparkOrange = SparkLook(Color(169, 81, 64), null, lengthPx = 7.2f, widthPx = 2.7f) // ~12 %
internal val SparkRed = SparkLook(Color(97, 48, 52), null, lengthPx = 6.7f, widthPx = 2.1f) // ~25 %
internal val SparkDim = SparkLook(Color(51, 31, 35), null, lengthPx = 5f, widthPx = 1.4f) // ~55 %

/** Taille d'un pixel de la vidéo en dp de la pellicule (0,26 reproduirait la taille relative exacte ; un peu plus pour rester lisible). */
internal const val SPARK_DP_PER_VIDEO_PX = 0.4f

/** La traînée (flou de mouvement) vaut au moins la distance parcourue pendant ce temps, en secondes. */
internal const val SPARK_TRAIL_SECONDS = 0.05f
internal const val SPARK_MAX_LENGTH_DP = 14f

/** Particule de feu : naît sur le front, monte en rétrécissant et en passant de l'orange au rouge sombre. */
internal class FireSeed(
    val angle: Float,
    val phase: Float,
    val rate: Float,
    /** Rayon de départ et hauteur de montée, en dp. */
    val size: Float,
    val rise: Float,
    val sway: Float,
    /** Décalage radial relatif : certaines particules naissent un peu en arrière du front, dans la zone incandescente. */
    val inset: Float,
)

internal class EmberSeed(
    val angle: Float,
    val phase: Float,
    val rate: Float,
    val drift: Float,
    val size: Float,
)

/**
 * Cendre (dessinée comme une étincelle) ou morceau de pellicule (`scrap`, une grosse étincelle vive) qui se détache du front de feu,
 * monte puis retombe. Les valeurs aléatoires et leur ordre ne doivent pas changer : ils fixent les positions et les trajectoires.
 */
internal class AshSeed(
    val angle: Float,
    val phase: Float,
    /** Cycles par seconde : la durée de vie est `1 / rate` secondes. */
    val rate: Float,
    val drift: Float,
    val rise: Float,
    /**
     * Taille en dp (module la taille de l'étincelle), variation de longueur, écart de fréquence du scintillement, et tirage qui
     * détermine la classe de luminosité (0 = la plus faible, 1 = la plus vive).
     */
    val size: Float,
    val aspect: Float,
    val spin: Float,
    val tone: Float,
    val scrap: Boolean,
)

internal val ashSeeds = Random(37).let { random ->
    List(ASH_FLAKES) {
        AshSeed(
            angle = random.nextFloat() * 2f * PI.toFloat(),
            phase = random.nextFloat(),
            rate = 0.35f + random.nextFloat() * 0.45f,
            drift = (random.nextFloat() - 0.5f) * 90f,
            rise = 40f + random.nextFloat() * 90f,
            size = 1.6f + random.nextFloat() * 3f,
            aspect = 0.4f + random.nextFloat() * 0.8f,
            spin = (random.nextFloat() - 0.5f) * 720f,
            tone = random.nextFloat(),
            scrap = false,
        )
    } + List(FILM_SCRAPS) {
        AshSeed(
            angle = random.nextFloat() * 2f * PI.toFloat(),
            phase = random.nextFloat(),
            rate = 0.2f + random.nextFloat() * 0.2f,
            drift = (random.nextFloat() - 0.5f) * 60f,
            rise = 10f + random.nextFloat() * 50f,
            size = 6f + random.nextFloat() * 8f,
            aspect = 0.5f + random.nextFloat() * 0.5f,
            spin = (random.nextFloat() - 0.5f) * 420f,
            tone = random.nextFloat(),
            scrap = true,
        )
    }
}

internal val fireSeeds = Random(11).let { random ->
    List(FIRE_PARTICLES) {
        FireSeed(
            angle = random.nextFloat() * 2f * PI.toFloat(),
            phase = random.nextFloat(),
            rate = 0.35f + random.nextFloat() * 0.55f,
            size = 9f + random.nextFloat() * 17f,
            rise = 35f + random.nextFloat() * 80f,
            sway = (random.nextFloat() - 0.5f) * 36f,
            inset = random.nextFloat() * 0.07f,
        )
    }
}

internal val emberSeeds = Random(23).let { random ->
    List(EMBER_COUNT) {
        EmberSeed(
            angle = random.nextFloat() * 2f * PI.toFloat(),
            phase = random.nextFloat(),
            rate = 0.25f + random.nextFloat() * 0.5f,
            drift = (random.nextFloat() - 0.5f) * 70f,
            size = 1.2f + random.nextFloat() * 2.2f,
        )
    }
}
