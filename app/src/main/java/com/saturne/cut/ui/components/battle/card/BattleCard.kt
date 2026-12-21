package com.saturne.cut.ui.components.battle.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.EffectBox
import com.saturne.cut.ui.components.battle.ElectricFlame
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.HexagonShape
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.cardDescription
import com.saturne.cut.ui.components.battle.effects.ForceField
import com.saturne.cut.ui.components.battle.effects.SHATTER_DONE_MS
import com.saturne.cut.ui.components.battle.effects.desaturate
import com.saturne.cut.ui.components.battle.fixedSp
import com.saturne.cut.ui.components.battle.mythic.IGNITE_MILLIS
import com.saturne.cut.ui.components.battle.mythic.LocalIgniteBlast
import com.saturne.cut.ui.components.battle.mythic.LocalStageSeat
import com.saturne.cut.ui.components.battle.mythic.MythicEmbers
import com.saturne.cut.ui.components.battle.mythic.MythicFlames
import com.saturne.cut.ui.components.battle.mythic.MythicLightning
import com.saturne.cut.ui.components.battle.effects.CROWN_CARD_MILLIS
import com.saturne.cut.ui.components.battle.effects.crownScale
import com.saturne.cut.ui.components.battle.effects.drawCrownFallback
import com.saturne.cut.ui.components.battle.effects.drawCrownFlash
import com.saturne.cut.ui.components.battle.effects.drawCrownSheen
import com.saturne.cut.ui.components.battle.mythic.drawIgnite
import com.saturne.cut.ui.components.battle.mythic.emberCount
import com.saturne.cut.ui.components.battle.mythic.ignitePunch
import com.saturne.cut.ui.components.battle.mythic.rememberMythicTime
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette
enum class PopoutBadgeType { COST, ATK, PV, DIRECTOR_BONUS }

/** Pastille 3D débordante (Pop-out) pour le Coût (haut-gauche), l'Attaque / Bonus (haut-droite) ou la Vie (bas-centre). */
@Composable
fun PopoutStatBadge(
    value: Int,
    baseValue: Int,
    type: PopoutBadgeType,
    size: Dp,
    modifier: Modifier = Modifier,
    isPerson: Boolean = false,
) {
    val isBonus = value > baseValue
    val isMalus = value < baseValue

    // Feedback couleur : Vert si bonus (> base), Rouge si malus (< base), Blanc si standard
    val textColor = when (type) {
        PopoutBadgeType.COST -> when {
            value < baseValue -> BattleColors.StatBonus
            value > baseValue -> BattleColors.StatMalus
            else -> Color.White
        }
        PopoutBadgeType.ATK -> when {
            isBonus -> BattleColors.StatBonus
            isMalus -> BattleColors.StatMalus
            else -> Color.White
        }
        PopoutBadgeType.PV -> when {
            isBonus -> BattleColors.StatBonus
            isMalus -> BattleColors.StatMalus
            else -> Color.White
        }
        PopoutBadgeType.DIRECTOR_BONUS -> Color.White
    }

    val brush = when (type) {
        PopoutBadgeType.COST -> Brush.radialGradient(
            colors = listOf(
                BattleColors.EnergyGlow,
                BattleColors.Energy,
                BattleColors.EnergyDeep,
            )
        )
        PopoutBadgeType.ATK -> Brush.radialGradient(
            colors = listOf(
                BattleColors.CinemaAmberGlow,
                BattleColors.Atk,
                Color(0xFF5A2508),
            )
        )
        PopoutBadgeType.PV, PopoutBadgeType.DIRECTOR_BONUS -> Brush.radialGradient(
            colors = listOf(
                Color(0xFF5DF298),
                BattleColors.Pv,
                Color(0xFF0F4223),
            )
        )
    }

    val shape = if (type == PopoutBadgeType.COST) HexagonShape else CutCornerShape(26)
    val borderColor = when {
        type == PopoutBadgeType.PV && isMalus -> BattleColors.StatMalus
        type == PopoutBadgeType.PV && isBonus -> BattleColors.StatBonus
        type != PopoutBadgeType.DIRECTOR_BONUS && isBonus -> BattleColors.StatBonus
        type != PopoutBadgeType.DIRECTOR_BONUS && isMalus -> BattleColors.StatMalus
        else -> Color.White.copy(alpha = 0.9f)
    }

    val contentDesc = when (type) {
        PopoutBadgeType.COST -> "Coût $value"
        PopoutBadgeType.ATK -> "Attaque $value"
        PopoutBadgeType.PV -> "Points de vie $value"
        PopoutBadgeType.DIRECTOR_BONUS -> "Bonus réalisateur +$value PV"
    }
    val displayStr = when {
        type == PopoutBadgeType.DIRECTOR_BONUS -> "+$value"
        isPerson && type == PopoutBadgeType.ATK -> "+$value"
        else -> value.toString()
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) { contentDescription = contentDesc }
            .background(brush, shape)
            .border(1.2.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = displayStr,
            color = textColor,
            fontSize = fixedSp(size * (if (displayStr.length > 2) 0.38f else 0.52f)),
            fontWeight = FontWeight.Black,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}
/**
 * Carte de combat inspirée de Marvel Snap & adaptée à l'univers cinéma CUT :
 * - Haut-gauche (pop-out 3D) : COÛT en énergie (badge bleu).
 * - Haut-centre (pop-out 3D) : POINTS DE VIE (badge vert).
 * - Haut-droite (pop-out 3D) : ATTAQUE (badge orange) ou BONUS RÉALISATEUR (badge vert +?).
 * - Pied : Titre du film/série en bandeau cinéma 2 lignes adaptatif.
 */
@Composable
fun BattleCard(
    card: CardFaceUi,
    size: CardSize,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    dragging: Boolean = false,
    energyAvailable: Int? = null,
    width: Dp = size.widthDp.dp,
    /** Vrai : l'appelant dessine les pastilles lui-même ; la carte n'affiche que le corps. */
    statsOverlay: Boolean = false,
    /** Hors combat (construction de deck) : la carte est grisée comme une carte injouable, et ce texte dit pourquoi. */
    unavailable: String? = null,
    /** Faux : les éclairs d'une mythique sont figés. La construction de deck les anime alors que le reste de la carte ne bouge pas. */
    lightningMotion: Boolean = rememberMotionEnabled(),
    /** Faux : pas d'éclairs, même sur une mythique (carte pas encore acquise). */
    lightning: Boolean = true,
    /** Faux : carte flop grisée et voilée sans son tampon (Remake : le tampon s'arrache à part). */
    flopStamp: Boolean = true,
    /** Faux : le tampon est déjà en place, sans retomber (Doublure : l'affiche recomposée avant d'être arrachée). */
    stampSlam: Boolean = true,
) {
    val m = remember(size) { metricsFor(size) }
    val motion = rememberMotionEnabled()
    val height = width * (size.heightDp / size.widthDp)
    val shape = remember(m.corner) { RoundedCornerShape(m.corner) }
    val palette = remember(card.rarity) { card.rarity.toPalette() }
    // Jeu mortel : la carte éclate au tir du laser puis reparaît en flop classique (tampon compris), sans attendre l'image suivante
    var shattered by remember(card.eliminatedAtMs) { mutableStateOf(false) }
    LaunchedEffect(card.eliminatedAtMs, motion) {
        if (card.eliminatedAtMs > 0 && motion) {
            delay((card.eliminatedAtMs + SHATTER_DONE_MS).toLong())
            shattered = true
        }
    }
    val flop = card.status == CardStatus.FLOP || shattered || (card.eliminatedAtMs > 0 && !motion)
    val pending = card.status == CardStatus.PENDING
    val tooExpensive = energyAvailable != null && size != CardSize.BOARD && card.costsMoreThan(energyAvailable)
    val greyed = tooExpensive || unavailable != null
    val description = remember(card, tooExpensive, unavailable) {
        if (card.hidden) "Carte adverse cachée"
        else cardDescription(card) + (unavailable?.let { ", $it" } ?: if (tooExpensive) ", coût supérieur à l'énergie disponible" else "")
    }
    val borderColor = when {
        selected || dragging -> Color.White
        else -> palette.background
    }
    val borderWidth = if (selected || dragging) m.border * 1.8f else m.border
    // Arrivée par capacité : un jeton surgit, une carte déplacée glisse depuis la salle d'où elle vient
    val arriving = card.spawned || card.movedFrom != 0
    val entry = remember(card.spawned, card.movedFrom) { Animatable(if (motion && arriving) 0f else 1f) }
    LaunchedEffect(card.spawned, card.movedFrom) {
        if (motion && arriving) entry.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }
    val slideDp = ENTRY_SLIDE_DP_PER_ROOM
    // Stats touchées par un effet : l'ancienne valeur reste affichée jusqu'à l'arrivée de l'onde ou de la vague, puis la nouvelle apparaît
    val hasPendingStats = motion && (card.atkBefore != null || card.pvBefore != null)
    val statsKey = listOf(card.atk, card.pv, card.atkBefore, card.pvBefore, card.statsDelayMillis)
    val statsLanded = remember(statsKey) { mutableStateOf(!hasPendingStats) }
    LaunchedEffect(statsKey) {
        if (hasPendingStats) {
            delay(card.statsDelayMillis.toLong())
            statsLanded.value = true
        }
    }
    val shownAtk = if (statsLanded.value) card.atk else card.atkBefore ?: card.atk
    val shownPv = if (statsLanded.value) card.pv else card.pvBefore ?: card.pv
    // Mythique dont le pouvoir agit (révélation, annonce de la capacité, ou effet permanent dont la condition est remplie) : flammes et braises.
    // Elles s'éteignent en fondu dès que le pouvoir cesse ; jamais en main, jamais cachée.
    val powerOn = card.rarity == CardRarity.MYTHIC && card.status != CardStatus.PENDING && !card.hidden && size != CardSize.DETAIL &&
        (card.powerActive || card.igniting || card.spotlight)
    val auraStrength by animateFloatAsState(if (powerOn) 1f else 0f, tween(if (motion) AURA_FADE_MILLIS else 0), label = "auraStrength")
    val aura = auraStrength > 0f
    val auraTime = rememberMythicTime(aura, motion)
    // Chaque carte a ses propres flammes : la graine décale le bruit d'une carte à l'autre
    val auraSeed = remember(card.id) { (card.id.hashCode() and 0xFFFF) / 65535f }
    // Révélation d'une mythique : embrasement (la carte gonfle brièvement), et onde de choc plein écran quand l'écran en fournit une.
    // Une légendaire est sacrée (Coronation.kt) : elle s'élève, claque, et un anneau couronne doré traverse l'écran.
    val igniting = card.igniting && motion
    val crown = igniting && card.rarity == CardRarity.LEGENDARY
    val igniteT = remember(card.id, igniting) { Animatable(if (igniting) 0f else 1f) }
    LaunchedEffect(card.id, igniting) { if (igniting) igniteT.animateTo(1f, tween(if (crown) CROWN_CARD_MILLIS else IGNITE_MILLIS, easing = LinearEasing)) }
    val blast = LocalIgniteBlast.current
    val shaderBlast = (if (crown) blast?.crownOk else blast?.shaderOk) == true
    var blastCenter by remember { mutableStateOf(Offset.Unspecified) }
    var blastRadius by remember { mutableStateOf(0f) }
    LaunchedEffect(card.id, igniting) {
        if (igniting && blast != null && shaderBlast) {
            snapshotFlow { blastCenter }.first { it.isSpecified }
            if (crown) blast.fireCrown(blastCenter, blastRadius) else blast.fire(blastCenter)
        }
    }

    val stageSeat = LocalStageSeat.current
    // Conteneur racine sans clip pour permettre l'effet Pop-out 3D des badges
    Box(
        modifier = modifier
            .size(width, height)
            .onGloballyPositioned {
                if (igniting) {
                    blastRadius = it.size.height / 2f
                    blastCenter = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
                }
            }
            // Carte présentée : elle annonce sa place et laisse son siège vide (la présentation la dessine)
            .then(if (card.onStage && stageSeat != null) Modifier.onGloballyPositioned { stageSeat.report(card.id, it) } else Modifier)
            .then(if (card.onStage || card.inFlight) Modifier.graphicsLayer { alpha = 0f } else Modifier)
            .graphicsLayer {
                val t = entry.value
                if (t < 1f) {
                    if (card.spawned) { scaleX = 0.2f + 0.8f * t; scaleY = scaleX; alpha = (t * 3f).coerceIn(0f, 1f) }
                    translationX = (1f - t) * card.movedFrom * slideDp.dp.toPx()
                }
                val punch = when {
                    igniteT.value >= 1f -> 1f
                    crown -> crownScale(igniteT.value)
                    else -> ignitePunch(igniteT.value)
                }
                if (punch != 1f) { scaleX *= punch; scaleY *= punch }
            }
            .then(if (greyed) Modifier.greyscale() else Modifier)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        // Flammes de l'aura : derrière la carte, elles débordent autour d'elle (surtout vers le haut)
        if (aura) MythicFlames(auraSeed, m.corner, auraTime, Modifier.matchParentSize().graphicsLayer { alpha = auraStrength })

        // --- COUCHE 1 : Corps de la carte (découpé avec coins arrondis) ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(BattleColors.CinemaPetrol),
        ) {
            if (card.figurine) {
                // Figurine : le stormtrooper sur un fond d'espace, au lieu d'une affiche
                FigurinePoster(Modifier.fillMaxSize())
            } else if (card.navet) {
                // Navet : le logo des Razzie Awards sur fond or, au lieu d'une affiche
                NavetPoster(Modifier.fillMaxSize())
            } else {
                PosterImage(
                    posterPath = card.posterPath,
                    title = card.title,
                    rarity = card.rarity,
                    kind = card.kind,
                    displayWidth = width,
                    displayHeight = height,
                    tmdbSize = size.tmdbSize(),
                    modifier = Modifier.fillMaxSize(),
                    desaturate = flop || greyed,
                )
            }

            // Dégradé sombre cinématique inférieur pour faire ressortir le titre
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .background(ScrimBrush)
            )

            // Pied de la carte : Titre cinématographique adaptatif sur 2 lignes
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (m.titleSp > 0f) {
                    val charCount = card.title.length
                    val adaptiveTitleSize = when {
                        charCount > 24 -> (m.titleSp * 0.78f).sp
                        charCount > 16 -> (m.titleSp * 0.88f).sp
                        else -> m.titleSp.sp
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        BattleColors.CinemaPetrol.copy(alpha = 0.95f),
                                    )
                                )
                            )
                            .padding(
                                start = m.inset,
                                end = m.inset,
                                top = if (size == CardSize.BOARD) 2.dp else 3.dp,
                                bottom = if (size == CardSize.BOARD) 2.dp else 3.5.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = card.title.uppercase(),
                            color = Color.White,
                            fontSize = adaptiveTitleSize,
                            lineHeight = (adaptiveTitleSize.value * 1.15f).sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            StickerStack(card.stickers, card.id, m.stickerSize, m.stickerBottom, m.inset)

            // Tampon FLOP animé
            if (flop) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)))
            if (flop && flopStamp) {
                val stamp = remember { Animatable(if (stampSlam) 0f else 1f) }
                LaunchedEffect(Unit) {
                    if (motion) stamp.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) else stamp.snapTo(1f)
                }
                val stampScale: () -> Float = { 1.9f - 0.9f * stamp.value }
                val stampAlpha: () -> Float = { (stamp.value * 3f).coerceIn(0f, 1f) }
                Text(
                    "FLOP", color = BattleColors.PvCritical, fontSize = m.stampSp.sp, fontWeight = FontWeight.Black, maxLines = 1,
                    modifier = Modifier.align(Alignment.Center)
                        .graphicsLayer { scaleX = stampScale(); scaleY = stampScale(); alpha = stampAlpha() }
                        .rotate(-18f)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                        .stampBorder(BattleColors.PvCritical)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }

            if (card.hitAmount > 0) {
                HitFlash(card.hitAmount, motion)
                HitNumber(card.hitAmount, motion, m.stampSp)
            }
            if (card.frozen) FrostOverlay(motion, m.corner, card.id.hashCode())
            if (card.eliminatedAtMs > 0 && motion) EliminationOverlay(card.eliminatedAtMs, card.id.hashCode(), Modifier.matchParentSize())
            if (card.boostAtk != 0 || card.boostPv != 0) BoostNumbers(card.boostAtk, card.boostPv, card.boostDelayMillis, motion, m.stampSp)

            // Voile sombre subtil opaque si non jouable (sans découpe ni texte parasite)
            if (greyed) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.28f)))
            }

            // Bordure par-dessus l'affiche
            Box(
                Modifier.matchParentSize().drawWithCache {
                    val stroke = Stroke(
                        width = borderWidth.toPx(),
                        pathEffect = if (pending) PathEffect.dashPathEffect(floatArrayOf(10f, 7f)) else null,
                    )
                    val inset = borderWidth.toPx() / 2f
                    val radius = CornerRadius(m.corner.toPx() - inset)
                    onDrawBehind {
                        drawRoundRect(
                            color = if (pending) palette.accent else borderColor,
                            style = stroke,
                            cornerRadius = radius,
                            topLeft = Offset(inset, inset),
                            size = Size(this.size.width - 2 * inset, this.size.height - 2 * inset),
                        )
                    }
                },
            )
            if (card.spotlight) SpotlightHalo(motion, m.corner, m.border)
            // Reflet doré du sacre, découpé avec le corps de la carte
            if (crown) Box(Modifier.matchParentSize().drawBehind { drawCrownSheen(igniteT.value) })
        }
        // Braises de l'aura, devant la carte
        if (aura && motion) MythicEmbers(auraSeed, emberCount(size), auraTime, Modifier.matchParentSize().graphicsLayer { alpha = auraStrength })
        // Mythique visible et en vie : les éclairs rubis du jeu à collectionner, sous les pastilles pour qu'elles restent lisibles
        if (lightning && card.rarity == CardRarity.MYTHIC && !card.hidden && !flop) {
            MythicLightning(auraSeed, m.corner, lightningMotion, Modifier.matchParentSize())
        }
        // Embrasement de la révélation : flash, ondes de choc et braises, dessinés bien au-delà de la carte
        if (igniting) Box(
            Modifier.matchParentSize().drawBehind {
                if (crown) {
                    drawCrownFlash(igniteT.value, m.corner)
                    if (!shaderBlast) drawCrownFallback(igniteT.value)
                }
                else if (igniteT.value < 1f) drawIgnite(igniteT.value, m.corner, full = !shaderBlast)
            },
        )
        // Sans pellicule : le champ de force de la carte, dessiné un peu au-delà de ses bords
        if (card.shielded) ForceField(motion, m.corner, card.shieldDelayMillis, Modifier.matchParentSize())
        // Anneau rouge qui s'élargit autour d'un jeton qui surgit ou d'une carte qui arrive (dessiné hors du clip de la carte)
        if (arriving && motion) Box(
            Modifier.matchParentSize().drawBehind {
                val t = entry.value
                if (t < 1f) drawCircle(
                    BattleColors.MythicGlow.copy(alpha = (1f - t) * 0.9f), radius = this.size.maxDimension * (0.35f + 0.85f * t),
                    style = Stroke(3.dp.toPx() * (1f - t) + 1.dp.toPx()),
                )
            },
        )

        // --- COUCHE 2 : Pastilles 3D Pop-out (non rognées, débordant de la carte) ---
        if (!statsOverlay) {
            // Pastille COÛT EN ÉNERGIE (Haut-Gauche), absente sur le plateau (BOARD)
            if (size != CardSize.BOARD) EffectBox(
                size = m.costBadge,
                flame = ElectricFlame,
                lightning = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = -m.popoutOffset, y = -m.popoutOffset * 1.5f)
                    .tiltTowardCenter(dx = -1f, dy = -1f),
            ) {
                HexBadge(
                    value = card.cost.toString(),
                    color = BattleColors.Energy,
                    contentDescription = "Coût ${card.cost}",
                    size = m.costBadge,
                    shape = CircleShape,
                )
            }

            // Pastille HAUT-DROITE :
            // - Réalisateur : bonus PV en vert (DIRECTOR_BONUS)
            // - Acteur : bonus ATK en ambre (ATK avec isPerson = true)
            // - Film / Série : ATK en ambre
            if (card.hidden) {
                // Carte cachée : aucune statistique
            } else if (card.kind == CardKind.DIRECTOR) {
                // Bonus total (base × multiplicateur) : il double au dernier jour et la pastille le montre, en vert au-dessus de la base
                val bonus = card.personBonus?.let { if (it.active) it.amount * it.multiplier else 0 } ?: card.atk
                StatBadge(
                    kind = StatKind.PV,
                    value = bonus,
                    plus = true,
                    textColor = personStatColor(card.personBonus, bonus),
                    size = m.atkBadge,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = m.popoutOffset, y = -m.popoutOffset * 1.5f)
                        .tiltTowardCenter(dx = 1f, dy = -1f),
                )
            } else if (card.showsAtk) {
                StatBadge(
                    kind = StatKind.ATK,
                    value = shownAtk,
                    plus = card.isPerson,
                    textColor = if (card.isPerson) personStatColor(card.personBonus, shownAtk) else statTextColor(shownAtk, card.atkBase),
                    size = m.atkBadge,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = m.popoutOffset, y = -m.popoutOffset * 1.5f)
                        .tiltTowardCenter(dx = 1f, dy = -1f),
                )
            }

            // Pastille POINTS DE VIE pour les Films et Séries : Haut-Centre, Haut-Gauche sur le plateau (BOARD)
            if (card.showsPv && !flop && !card.hidden) {
                StatBadge(
                    kind = StatKind.PV,
                    value = shownPv,
                    size = m.pvBadge,
                    textColor = statTextColor(shownPv, card.pvBase),
                    modifier = Modifier
                        .align(if (size == CardSize.BOARD) Alignment.TopStart else Alignment.TopCenter)
                        .offset(x = if (size == CardSize.BOARD) -m.popoutOffset else 0.dp, y = -m.popoutOffset * 1.5f)
                        .tiltTowardCenter(dx = if (size == CardSize.BOARD) -1f else 0f, dy = -1f),
                )
            }
        }
    }
}

/** Couleur d'une stat de personne : vert si elle dépasse sa valeur d'origine (bonus multiplié), rouge si elle est en dessous (Film Muet), blanc sinon. */
private fun personStatColor(bonus: PersonBonusUi?, value: Int): Color =
    if (bonus == null) Color.White else statTextColor(value, bonus.amount)

/** Angle maximal d'inclinaison d'une pastille, atteint dans les coins de la carte. */
/** Durée de l'extinction des flammes quand le pouvoir d'une mythique cesse. */
private const val AURA_FADE_MILLIS = 600
private const val TILT_DEGREES = 16f

/**
 * Incline une pastille pour qu'elle fasse face au centre de la carte, comme une pièce posée dessus.
 * [dx] et [dy] valent entre -1 et 1 : position de la pastille par rapport au centre (gauche = -1, haut = -1).
 */
private fun Modifier.tiltTowardCenter(dx: Float, dy: Float): Modifier = graphicsLayer {
    rotationX = dy * TILT_DEGREES
    rotationY = dx * TILT_DEGREES
    cameraDistance = 20f * density
}

/**
 * Vrai si la carte coûte plus d'énergie que la réserve (carte vivante seulement).
 * Source unique : le grisage de la carte et le blocage du glisser-déposer en dépendent.
 */
internal fun CardFaceUi.costsMoreThan(energy: Int): Boolean = status == CardStatus.ALIVE && (playCost ?: cost) > energy

/** Grise tout le contenu, corps et pastilles de stats compris, en passant par une couche hors écran (les pastilles débordent de la carte, d'où la marge). */
private fun Modifier.greyscale(): Modifier = this.drawWithContent {
    val grey = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-size.width * 0.2f, -size.height * 0.2f, size.width * 1.2f, size.height * 1.2f), grey)
        drawContent()
        canvas.restore()
    }
}

/** Chiffre vert si la stat dépasse sa référence (bonus), rouge si elle est en dessous (dégâts ou malus), blanc sinon. */
private fun statTextColor(value: Int, reference: Int): Color = when {
    value > reference -> BattleColors.StatBonus
    value < reference -> BattleColors.StatMalus
    else -> Color.White
}

private fun Modifier.stampBorder(color: Color): Modifier =
    this.then(Modifier.drawWithCache {
        val stroke = Stroke(width = 1.5.dp.toPx())
        val r = CornerRadius(3.dp.toPx())
        onDrawBehind { drawRoundRect(color, style = stroke, cornerRadius = r) }
    })

@Composable
private fun CardStates(size: CardSize) {
    val g = Arrangement.spacedBy(10.dp)
    Column(verticalArrangement = g) {
        Row(horizontalArrangement = g) {
            BattleCard(previewFace(atk = 7, atkBase = 4), size)
            BattleCard(previewFace(atk = 2, atkBase = 4, title = "Le Parrain"), size)
            BattleCard(previewFace(pv = 8, pvMax = 5, title = "Dune"), size)
            BattleCard(previewFace(pv = 2, pvMax = 5, title = "Dune"), size)
        }
        Row(horizontalArrangement = g) {
            BattleCard(previewFace(), size)
            BattleCard(previewFace(pv = 3, atk = 6, atkBase = 4, rarity = CardRarity.EPIC), size)
            BattleCard(previewFace(pv = 1, atk = 2, atkBase = 4, rarity = CardRarity.LEGENDARY, title = "Le Parrain"), size)
            BattleCard(previewFace(status = CardStatus.FLOP, pv = 0, rarity = CardRarity.COMMON), size)
        }
        Row(horizontalArrangement = g) {
            BattleCard(previewFace(status = CardStatus.PENDING, rarity = CardRarity.MYTHIC), size)
            BattleCard(previewFace(), size, selected = true)
            BattleCard(previewFace(cost = 6, costBase = 4), size, energyAvailable = 2)
            BattleCard(previewFace(kind = CardKind.ACTOR, title = "Marion Cotillard", rarity = CardRarity.EPIC, bonus = PersonBonusUi(3, 2)), size)
        }
        Row(horizontalArrangement = g) {
            BattleCard(previewFace(kind = CardKind.DIRECTOR, title = "Christopher Nolan", rarity = CardRarity.LEGENDARY, bonus = PersonBonusUi(3, 2)), size)
            BattleCard(previewFace(kind = CardKind.DIRECTOR, title = "Denis Villeneuve", rarity = CardRarity.RARE, pv = 2), size)
        }
    }
}

/**
 * Piles d'autocollants : aucun, un seul de chaque, deux popcorns, trois, quatre (le quatrième n'est pas affiché), carte en attente de pose,
 * flop (aucun), carte blessée, personne (aucun : les autocollants ne vont que sur le film ou la série qui prend le bonus).
 */
@Composable
private fun StickerStates(size: CardSize) {
    val g = Arrangement.spacedBy(10.dp)
    val popcorn = StickerKind.POPCORN
    val star = StickerKind.STAR
    val mega = StickerKind.MEGAPHONE
    Column(verticalArrangement = g) {
        Row(horizontalArrangement = g) {
            BattleCard(previewFace(title = "Inception"), size)
            BattleCard(previewFace(title = "Batman Forever", atk = 7, atkBase = 4, pv = 14, pvMax = 14, pvBase = 5, stickers = listOf(popcorn)), size)
            BattleCard(previewFace(title = "Batman Forever", atk = 10, atkBase = 4, pv = 23, pvMax = 23, pvBase = 5, stickers = listOf(popcorn, popcorn)), size)
            BattleCard(previewFace(title = "Inception", atk = 10, atkBase = 4, stickers = listOf(star)), size)
        }
        Row(horizontalArrangement = g) {
            BattleCard(previewFace(title = "Inception", pv = 11, pvMax = 11, pvBase = 5, stickers = listOf(mega)), size)
            BattleCard(previewFace(title = "Inception", atk = 10, atkBase = 4, pv = 11, pvMax = 11, pvBase = 5, stickers = listOf(star, mega)), size)
            BattleCard(previewFace(title = "Le Seigneur des anneaux : Le Retour du roi", rarity = CardRarity.LEGENDARY, stickers = listOf(popcorn, star, mega)), size)
            BattleCard(previewFace(title = "Inception", stickers = listOf(popcorn, popcorn, star, mega)), size)
        }
        Row(horizontalArrangement = g) {
            BattleCard(previewFace(status = CardStatus.PENDING, title = "Batman Forever", atk = 7, atkBase = 4, pv = 14, pvMax = 14, pvBase = 5, stickers = listOf(popcorn)), size)
            BattleCard(previewFace(status = CardStatus.FLOP, pv = 0, rarity = CardRarity.COMMON, title = "Batman Forever"), size)
            BattleCard(previewFace(title = "Batman Forever", atk = 7, atkBase = 4, pv = 6, pvMax = 14, pvBase = 5, stickers = listOf(popcorn)), size)
            BattleCard(previewFace(kind = CardKind.ACTOR, title = "Marion Cotillard", rarity = CardRarity.EPIC, bonus = PersonBonusUi(3, 2, StatKind.ATK, true)), size)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 380, name = "Autocollants : cartes BOARD")
@Composable private fun StickerBoardPreview() = BattlePreviewSurface { StickerStates(CardSize.BOARD) }

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 380, fontScale = 1.3f, name = "Autocollants : cartes BOARD, police x1,3")
@Composable private fun StickerBoardBigFontPreview() = BattlePreviewSurface { StickerStates(CardSize.BOARD) }

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 380, name = "Autocollants : cartes DETAIL")
@Composable private fun StickerDetailPreview() = BattlePreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BattleCard(previewFace(title = "Batman Forever", atk = 10, atkBase = 4, pv = 14, pvMax = 14, pvBase = 5, stickers = listOf(StickerKind.POPCORN, StickerKind.STAR)), CardSize.DETAIL)
        BattleCard(previewFace(title = "Inception", pv = 11, pvMax = 11, pvBase = 5, stickers = listOf(StickerKind.MEGAPHONE)), CardSize.DETAIL)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 380, name = "BattleCard HAND")
@Composable private fun BattleCardHandPreview() = BattlePreviewSurface { CardStates(CardSize.HAND) }

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 380, name = "BattleCard BOARD")
@Composable private fun BattleCardBoardPreview() = BattlePreviewSurface { CardStates(CardSize.BOARD) }

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 380, name = "BattleCard DETAIL")
@Composable private fun BattleCardDetailPreview() = BattlePreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BattleCard(previewFace(pv = 2, pvMax = 7, atk = 7, atkBase = 5, rarity = CardRarity.LEGENDARY), CardSize.DETAIL)
        BattleCard(previewFace(kind = CardKind.DIRECTOR, title = "Christopher Nolan", bonus = PersonBonusUi(3, 2)), CardSize.DETAIL)
    }
}
