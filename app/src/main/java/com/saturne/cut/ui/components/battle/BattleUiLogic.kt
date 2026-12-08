package com.saturne.cut.ui.components.battle

import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.PersonBonusUi
import com.saturne.cut.ui.components.battle.card.StickerKind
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

fun roomStatusText(revealed: Boolean, revealTurn: Int, filledMine: Int, seats: Int = SEATS_PER_SIDE): String = when {
    !revealed -> "Révélée au tour $revealTurn"
    filledMine >= seats -> "Pleine"
    else -> (seats - filledMine).let { if (it == 1) "1 place libre" else "$it places libres" }
}

// --- Libellés ------------------------------------------------------------------------------

enum class TurnAct { PREPARATION, COMBAT, LAST_DAY }

/** Un acte : numéro et titre de la bobine d'annonce, phrase qui dit ce qui change, et libellé affiché au-dessus du clap. */
data class ActTitle(val numeral: String, val title: String, val tagline: String, val label: String)

fun actTitle(act: TurnAct): ActTitle = when (act) {
    TurnAct.PREPARATION -> ActTitle("ACTE I", "PRÉPARATION", "Pas de combat : posez vos cartes", "Acte I : Préparation")
    TurnAct.COMBAT -> ActTitle("ACTE II", "LES COMBATS", "Les salles s'affrontent chaque tour", "Acte II : Les combats")
    TurnAct.LAST_DAY -> ActTitle("ACTE III", "BONUS DOUBLÉS", "Ce tour, les bonus des personnes sont doublés", "Acte III : Bonus doublés")
}

fun actLabel(act: TurnAct): String = actTitle(act).label

fun personBonusText(bonus: PersonBonusUi, onBoard: Boolean): String {
    val stat = if (bonus.stat == StatKind.ATK) "ATK" else "PV"
    if (!bonus.active) return "Bonus désactivé"
    return if (onBoard) "+${bonus.amount} $stat ×${bonus.multiplier}" else "+${bonus.amount} $stat à vos films de la salle"
}

/** Pastille de bonus sur une carte du plateau : le multiplicateur seul (le « +n » est dans la pastille de stat). */
fun personMultiplierText(bonus: PersonBonusUi): String = if (bonus.active) "×${bonus.multiplier}" else "×0"

/** Phrase d'accessibilité des autocollants d'une carte : saga et liens de casting qui s'appliquent. */
fun stickersText(stickers: List<StickerKind>): String {
    val saga = stickers.count { it == StickerKind.POPCORN }
    val actors = stickers.count { it == StickerKind.STAR }
    val directors = stickers.count { it == StickerKind.MEGAPHONE }
    return listOfNotNull(
        if (saga > 0) "saga, $saga partenaire${if (saga > 1) "s" else ""} actif${if (saga > 1) "s" else ""}" else null,
        if (actors > 0) "lien de casting avec ${if (actors > 1) "$actors acteurs" else "un acteur"}" else null,
        if (directors > 0) "lien de casting avec ${if (directors > 1) "$directors réalisateurs" else "un réalisateur"}" else null,
    ).joinToString(", ")
}

fun cardDescription(card: CardFaceUi): String = buildString {
    append(card.title).append(", ").append(card.kind.label).append(", ").append(card.rarity.label)
    append(", coût ").append(card.cost)
    if (card.isPerson) {
        card.personBonus?.let { append(", ").append(personBonusText(it, onBoard = false).replace("à vos films", "à tous vos films")).append(", multiplicateur ×").append(it.multiplier) }
    } else {
        append(", attaque ").append(card.atk)
        append(", vie ").append(card.pv).append(" sur ").append(card.pvMax)
        if (card.stickers.isNotEmpty()) append(", ").append(stickersText(card.stickers))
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

/** En dessous : mode TIGHT (plateau, main et barres réduits). Au seuil, le plateau garde son plancher de 430 dp (BattleLayoutTest). */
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

/** Chute maximale d'une carte de bord sous la carte centrale : l'arc est aplati au besoin pour ne pas dépasser. */
const val FAN_MAX_DROP_DP = 6f

/** Inclinaison maximale d'une carte de l'éventail (pivot en bas au centre). */
const val FAN_MAX_ANGLE_DEG = 8f

/** Marge sous la carte la plus basse, avant la barre du bas. */
const val HAND_BOTTOM_PAD_DP = 2f

/** Marge au-dessus des cartes de la main. */
fun handTopPadDp(density: BattleDensity): Float = if (density == BattleDensity.COMFORTABLE) 8f else 6f

/** Dépénsement vertical d'un coin de carte inclinée de [FAN_MAX_ANGLE_DEG] autour de son pivot en bas au centre. */
fun fanRotationExtentDp(cardWidthDp: Float): Float =
    cardWidthDp / 2f * kotlin.math.sin(Math.toRadians(FAN_MAX_ANGLE_DEG.toDouble())).toFloat()

/** Hauteur de la zone de la main : marge haute, carte, chute de l'arc, inclinaison et marge basse. Constante par densité. */
fun handAreaHeightDp(density: BattleDensity): Float {
    val scale = density.handScale()
    return handTopPadDp(density) + CardSize.HAND.heightDp * scale + FAN_MAX_DROP_DP +
        fanRotationExtentDp(CardSize.HAND.widthDp * scale) + HAND_BOTTOM_PAD_DP
}

/** Bas de la carte la plus basse de l'éventail au repos, en dp depuis le haut de la zone de la main (inclinaison comprise). */
fun fanBottomDp(slot: FanSlot, cardWidthDp: Float, cardHeightDp: Float, topPadDp: Float): Float =
    topPadDp + slot.dropDp + cardHeightDp +
        cardWidthDp / 2f * kotlin.math.sin(Math.toRadians(kotlin.math.abs(slot.rotationDeg).toDouble())).toFloat()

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
    // Arc aplati si besoin : la carte la plus basse ne descend jamais de plus de FAN_MAX_DROP_DP (la main reste dans sa zone)
    val arc = if (mid > 0f) min(arcDp, FAN_MAX_DROP_DP / (mid * mid)) else arcDp
    val slots = List(count) { i ->
        val c = i - mid
        FanSlot(i, start + i * step, (c * angleStepDeg).coerceIn(-FAN_MAX_ANGLE_DEG, FAN_MAX_ANGLE_DEG), arc * c * c)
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

// --- Gabarit d'une salle -----------------------------------------------------------------

/** Espace entre deux sièges d'une grille 2×2 et entre une grille et la stèle. */
const val ROOM_SLOT_GAP_DP = 6f

// --- Loge : cinq sièges disposés comme le 5 d'un dé -----------------------------------------

/** Les places visuelles d'une Loge sont numérotées à partir de cette valeur, pour que les animations les reconnaissent. */
const val LOBBY_SEAT_BASE = 10

/** Place visuelle du centre (les quatre coins sont 0 à 3, dans l'ordre d'une salle à 4 sièges). */
const val LOBBY_CENTER = 4

/** Taille d'une carte de Loge, en fraction d'un siège normal : les cinq tiennent dans la même grille. */
const val LOBBY_CARD_SCALE = 0.72f

/** Place visuelle du siège [index] d'une Loge ; [centerIndex] : siège de la personne au centre (la première arrivée), -1 sans personne. */
fun lobbySeat(centerIndex: Int, index: Int): Int = when {
    index == centerIndex -> LOBBY_CENTER
    centerIndex in 0 until index -> index - 1
    else -> index
}

/**
 * Coin haut gauche (x, y) de la place [place] d'une Loge dans la grille d'une salle ([slotW] x [slotH] : un siège normal ; unités
 * au choix de l'appelant). [mirrored] : grille adverse, retournée comme les grilles à 4 sièges.
 */
fun lobbyOffset(place: Int, slotW: Float, slotH: Float, gap: Float, mirrored: Boolean): Pair<Float, Float> {
    val freeX = 2f * slotW + gap - slotW * LOBBY_CARD_SCALE
    val freeY = 2f * slotH + gap - slotH * LOBBY_CARD_SCALE
    if (place == LOBBY_CENTER) return freeX / 2f to freeY / 2f
    val row = if (mirrored) 1 - place / 2 else place / 2
    return (place % 2) * freeX to row * freeY
}
const val ROOM_SLOT_MIN_WIDTH_DP = 30f
const val ROOM_SLOT_MAX_WIDTH_DP = 58f
const val ROOM_STELA_MAX_DP = 120f
const val ROOM_STELA_MIN_DP = 84f

/** Siège le plus petit pris en compte pour réserver la place de la stèle (hauteur du gabarit minimal). */
const val ROOM_SLOT_FLOOR_DP = 36f

/** Largeur d'un siège de carte, hauteur de la stèle et marge entre la stèle et chaque grille de cartes. */
data class RoomFit(val slotWidthDp: Float, val stelaHeightDp: Float, val stelaGapDp: Float)

private const val ROOM_SLOT_RATIO = 74f / 58f

/** Dépassement des médaillons de score au-dessus et au-dessous de la stèle : la marge doit au moins le couvrir pour qu'ils ne touchent pas les cartes. */
const val ROOM_STELA_BADGE_OVERHANG_DP = 11f

/** Marge entre la stèle et les cartes : les cartes respirent. Réduite en TIGHT, où la place manque. */
fun roomStelaGapDp(density: BattleDensity): Float =
    if (density == BattleDensity.TIGHT) 8f else ROOM_STELA_BADGE_OVERHANG_DP + 3f

/** Marge entre le haut ou le bas du plateau et les salles (barre du haut, bandeaux, main). Toujours présente, même sans place libre. */
fun roomsVerticalMarginDp(density: BattleDensity): Float = if (density == BattleDensity.TIGHT) 6f else 12f

/** Hauteur occupée par une salle : deux grilles 2×2 (deux rangées et un espace chacune), la stèle et sa marge de chaque côté. */
fun roomContentHeightDp(fit: RoomFit): Float =
    4f * fit.slotWidthDp * ROOM_SLOT_RATIO + 2f * ROOM_SLOT_GAP_DP + fit.stelaHeightDp + 2f * fit.stelaGapDp

/**
 * Gabarit d'une salle pour la place disponible. La stèle est prioritaire : elle prend sa hauteur maximale
 * ([ROOM_STELA_MAX_DP]) pour que son texte tienne sur 3 lignes, et les sièges rétrécissent avec le reste de la place.
 * Si même des sièges à [ROOM_SLOT_FLOOR_DP] ne tiennent pas, la stèle cède jusqu'à [ROOM_STELA_MIN_DP].
 * La largeur donne la taille idéale des sièges, plafonnée par la hauteur disponible (au moins [ROOM_SLOT_MIN_WIDTH_DP]).
 * La marge [stelaGapDp] autour de la stèle est conservée.
 */
fun roomFit(tileHeightDp: Float, columnWidthDp: Float, stelaGapDp: Float): RoomFit {
    val widthSlot = ((columnWidthDp - ROOM_SLOT_GAP_DP) / 2f).coerceIn(ROOM_SLOT_MIN_WIDTH_DP, ROOM_SLOT_MAX_WIDTH_DP)
    val fixed = 2f * ROOM_SLOT_GAP_DP + 2f * stelaGapDp
    val gridsAtFloor = 4f * ROOM_SLOT_FLOOR_DP * ROOM_SLOT_RATIO + fixed
    val stela = min(ROOM_STELA_MAX_DP, tileHeightDp - gridsAtFloor).coerceIn(ROOM_STELA_MIN_DP, ROOM_STELA_MAX_DP)
    val heightSlot = (tileHeightDp - stela - fixed) / 4f / ROOM_SLOT_RATIO
    return RoomFit(min(widthSlot, heightSlot).coerceAtLeast(ROOM_SLOT_MIN_WIDTH_DP), stela, stelaGapDp)
}

/** Largeur d'une colonne de salle : marges de 6 dp, espaces de 6 dp entre salles, marge de 2 dp de chaque côté de la salle. */
fun roomColumnWidthDp(screenWidthDp: Float, roomCount: Int): Float =
    (screenWidthDp - 12f - 6f * (roomCount - 1)) / roomCount - 4f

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
