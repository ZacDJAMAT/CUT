package com.saturne.cut.ui.components.battle

import kotlin.math.max
import kotlin.math.min

/*
 * Logique d'affichage PURE (aucun import Android) : testable en JVM.
 * Aucune règle de jeu ici : on ne fait que présenter des valeurs déjà calculées par le moteur.
 */

/** Rectangle en pixels, indépendant de Compose pour rester testable. */
data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float, slop: Float = 0f): Boolean =
        x >= left - slop && x <= right + slop && y >= top - slop && y <= bottom + slop

    fun distanceTo(x: Float, y: Float): Float {
        val dx = max(max(left - x, x - right), 0f)
        val dy = max(max(top - y, y - bottom), 0f)
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}

// --- Jauge de PV --------------------------------------------------------------------------

enum class HealthGaugeState { FULL, HURT, CRITICAL, FLOP }

/** État de la jauge : la couleur n'est jamais seule, la forme/le texte suivent (voir BattleCard). */
fun healthGaugeState(pv: Int, pvMax: Int): HealthGaugeState = when {
    pv <= 0 -> HealthGaugeState.FLOP
    pv >= pvMax -> HealthGaugeState.FULL
    pv * 3 <= pvMax -> HealthGaugeState.CRITICAL
    else -> HealthGaugeState.HURT
}

fun healthFraction(pv: Int, pvMax: Int): Float =
    if (pvMax <= 0) 0f else (pv.toFloat() / pvMax).coerceIn(0f, 1f)

// --- Salle ---------------------------------------------------------------------------------

enum class RoomLead { MINE, THEIRS, TIED }

/** Le total de PV décide de la capture (CineClap/04-design/direction-et-ux.md). */
fun roomLead(mine: Int, theirs: Int): RoomLead = when {
    mine > theirs -> RoomLead.MINE
    mine < theirs -> RoomLead.THEIRS
    else -> RoomLead.TIED
}

const val SEATS_PER_SIDE = 4

fun roomStatusText(revealed: Boolean, revealTurn: Int, filledMine: Int): String = when {
    !revealed -> "Révélée au tour $revealTurn"
    filledMine >= SEATS_PER_SIDE -> "Pleine"
    else -> (SEATS_PER_SIDE - filledMine).let { if (it == 1) "1 place libre" else "$it places libres" }
}

// --- Libellés ------------------------------------------------------------------------------

enum class TurnAct { PREPARATION, COMBAT, LAST_DAY }

fun actLabel(act: TurnAct): String = when (act) {
    TurnAct.PREPARATION -> "Acte I"
    TurnAct.COMBAT -> "Acte II"
    TurnAct.LAST_DAY -> "Dernier jour"
}

fun personBonusText(bonus: PersonBonusUi, onBoard: Boolean): String {
    val stat = if (bonus.stat == StatKind.ATK) "ATK" else "PV"
    if (!bonus.active) return "Bonus désactivé"
    return if (onBoard) "+${bonus.amount} $stat ×${bonus.multiplier}" else "+${bonus.amount} $stat à vos films de la salle"
}

/** Pastille de bonus sur une carte du plateau : le multiplicateur seul (le « +n » est dans la pastille de stat). */
fun personMultiplierText(bonus: PersonBonusUi): String = if (bonus.active) "×${bonus.multiplier}" else "×0"

fun cardDescription(card: CardFaceUi): String = buildString {
    append(card.title).append(", ").append(card.kind.label).append(", ").append(card.rarity.label)
    append(", coût ").append(card.cost)
    if (card.isPerson) {
        card.personBonus?.let { append(", ").append(personBonusText(it, onBoard = false).replace("à vos films", "à tous vos films")).append(", multiplicateur ×").append(it.multiplier) }
    } else {
        append(", attaque ").append(card.atk)
        append(", vie ").append(card.pv).append(" sur ").append(card.pvMax)
    }
    when (card.status) {
        CardStatus.FLOP -> append(", flop")
        CardStatus.PENDING -> append(", posée, en attente")
        CardStatus.ALIVE -> Unit
    }
}

// --- Densité de l'écran -----------------------------------------------------------------

/** COMPACT : petits écrans (hauteur utile faible) ou police agrandie. Main ~140 dp, sièges plus petits, info de salle sur une ligne. */
enum class BattleDensity { COMFORTABLE, COMPACT, TIGHT }

/** Échelle de la main : TIGHT (très petits écrans, ex. 360x640) réduit les cartes à 80 %. */
fun BattleDensity.handScale(): Float = if (this == BattleDensity.TIGHT) 0.8f else 1f

/** Hauteur utile (après barres système) sous laquelle le plateau complet ne tient plus sans écraser l'info de salle. */
const val COMFORTABLE_MIN_HEIGHT_DP = 840f

/** En dessous : mode TIGHT (plateau, main et barres réduits, bandeaux superposés aux salles). Plancher du plateau : 430 dp. */
const val COMPACT_MIN_HEIGHT_DP = 760f

fun battleDensity(availableHeightDp: Float, fontScale: Float): BattleDensity = when {
    availableHeightDp < COMPACT_MIN_HEIGHT_DP -> BattleDensity.TIGHT
    availableHeightDp < COMFORTABLE_MIN_HEIGHT_DP || fontScale > 1.15f -> BattleDensity.COMPACT
    else -> BattleDensity.COMFORTABLE
}

// --- Éventail de la main -----------------------------------------------------------------

data class FanSlot(val index: Int, val leftDp: Float, val rotationDeg: Float, val dropDp: Float)

/**
 * [stacked] : cartes serrées. Chaque carte n'est visible que sur sa bande gauche (largeur [stepDp]) ; ATK et PV sont
 * alors empilés dans cette bande (voir [fanStatRects]) au lieu d'être aux deux coins. [badgeDp] : taille des pastilles.
 */
data class FanLayout(
    val slots: List<FanSlot>,
    val stepDp: Float,
    val totalWidthDp: Float,
    val cardWidthDp: Float,
    val badgeDp: Float,
    val stacked: Boolean,
)

/** Rectangle en dp, relatif au coin haut-gauche de la carte (ou absolu une fois translaté). */
data class DpRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun translate(dx: Float) = DpRect(left + dx, top, right + dx, bottom)
    fun overlaps(o: DpRect, margin: Float = 0f): Boolean =
        left < o.right + margin && o.left < right + margin && top < o.bottom + margin && o.top < bottom + margin
}

data class FanStatRects(val atk: DpRect?, val pv: DpRect?)

const val FAN_STAT_INSET_DP = 3f
const val FAN_BADGE_FULL_DP = 24f
const val FAN_BADGE_TIGHT_DP = 20f
const val FAN_BADGE_GAP_DP = 2f
const val FAN_MIN_STEP_DP = 36f
const val FAN_MIN_CARD_WIDTH_DP = 72f

/**
 * Calcule l'éventail. RÈGLE ABSOLUE : ATK et PV ne sont jamais masqués ni superposés (l'overlay de stats est dessiné
 * au-dessus de toutes les cartes). Deux régimes :
 * - cartes (presque) séparées : ATK en bas à gauche, PV en bas à droite, pastilles pleines ;
 * - cartes qui se chevauchent : ATK et PV empilés dans la bande visible de chaque carte (pas >= pastille + espace).
 * Si le pas tombe sous [FAN_MIN_STEP_DP], la carte rétrécit jusqu'à [FAN_MIN_CARD_WIDTH_DP]. Aucune taille de main n'est figée.
 */
fun fanLayout(
    count: Int,
    availableWidthDp: Float,
    cardWidthDp: Float,
    gapDp: Float = 4f,
    angleStepDeg: Float = 2.5f,
    arcDp: Float = 2.5f,
    minCardWidthDp: Float = FAN_MIN_CARD_WIDTH_DP,
): FanLayout {
    if (count <= 0) return FanLayout(emptyList(), 0f, 0f, cardWidthDp, FAN_BADGE_FULL_DP, false)
    var w = cardWidthDp
    if (count > 1) {
        while (w > minCardWidthDp && (availableWidthDp - w) / (count - 1) < FAN_MIN_STEP_DP &&
            (availableWidthDp - w) / (count - 1) < w - 2 * FAN_STAT_INSET_DP + FAN_BADGE_GAP_DP
        ) w -= 1f
    }
    val natural = if (count == 1) 0f else (availableWidthDp - w) / (count - 1)
    // En dessous de ce pas, le PV d'une carte tomberait sous l'ATK de la suivante : on empile les stats
    val separatedStep = w - 2 * FAN_STAT_INSET_DP + FAN_BADGE_GAP_DP
    val stacked = count > 1 && natural < separatedStep
    val step = if (count == 1) 0f else if (stacked) natural.coerceAtLeast(1f) else min(natural, w + gapDp)
    val total = w + step * (count - 1)
    val start = (availableWidthDp - total) / 2f
    val mid = (count - 1) / 2f
    val slots = List(count) { i ->
        val c = i - mid
        FanSlot(i, start + i * step, (c * angleStepDeg).coerceIn(-12f, 12f), arcDp * c * c)
    }
    return FanLayout(slots, step, total, w, if (stacked) FAN_BADGE_TIGHT_DP else FAN_BADGE_FULL_DP, stacked)
}

/** Position des pastilles ATK/PV d'une carte de l'éventail, relative à son coin haut-gauche. Source unique pour le dessin et les tests. */
fun fanStatRects(layout: FanLayout, cardHeightDp: Float, showsAtk: Boolean, showsPv: Boolean): FanStatRects {
    val b = layout.badgeDp
    val inset = FAN_STAT_INSET_DP
    val bottom = cardHeightDp - inset
    val low = DpRect(inset, bottom - b, inset + b, bottom)
    if (layout.stacked) {
        val high = DpRect(inset, bottom - 2 * b - FAN_BADGE_GAP_DP, inset + b, bottom - b - FAN_BADGE_GAP_DP)
        return FanStatRects(
            atk = if (showsAtk) low else null,
            pv = if (!showsPv) null else if (showsAtk) high else low,
        )
    }
    val right = DpRect(layout.cardWidthDp - inset - b, bottom - b, layout.cardWidthDp - inset, bottom)
    return FanStatRects(atk = if (showsAtk) low else null, pv = if (showsPv) right else null)
}

// --- Zone de dépôt -------------------------------------------------------------------------

/**
 * Salle sous le point (x, y) en pixels racine. [slop] élargit les zones pour un doigt imprécis :
 * on retient alors la salle la plus proche. Les salles non mesurées (null) sont ignorées.
 */
fun resolveDropRoom(x: Float, y: Float, rooms: List<Bounds?>, slop: Float = 0f): Int? {
    var best: Int? = null
    var bestDist = Float.MAX_VALUE
    for (i in rooms.indices) {
        val b = rooms[i] ?: continue
        if (!b.contains(x, y, slop)) continue
        val d = b.distanceTo(x, y)
        if (d < bestDist) { bestDist = d; best = i }
    }
    return best
}

/** Initiales de l'image de remplacement : 2 lettres max, premières lettres des mots significatifs. */
fun posterInitials(title: String): String {
    val words = title.trim().split(Regex("\\s+")).filter { w -> w.any { it.isLetterOrDigit() } }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].filter { it.isLetterOrDigit() }.take(2)
        else -> words.take(2).joinToString("") { w -> w.first { it.isLetterOrDigit() }.toString() }
    }.uppercase()
}
