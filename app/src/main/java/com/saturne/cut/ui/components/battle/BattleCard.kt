package com.saturne.cut.ui.components.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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

private val ScrimBrush = Brush.verticalGradient(
    listOf(
        Color.Transparent,
        Color.Black.copy(alpha = 0.5f),
        Color.Black.copy(alpha = 0.88f),
    )
)

/** Dimensions internes par taille de carte adaptées au style Marvel Snap. */
private class CardMetrics(
    val corner: Dp,
    val border: Dp,
    val costBadge: Dp,
    val atkBadge: Dp,
    val pvBadge: Dp,
    val popoutOffset: Dp,
    val titleSp: Float,
    val smallSp: Float,
    val stampSp: Float,
    val inset: Dp,
)

private fun metricsFor(size: CardSize) = when (size) {
    CardSize.HAND -> CardMetrics(
        corner = 8.dp, border = 2.dp, costBadge = 24.dp, atkBadge = 24.dp, pvBadge = 24.dp,
        popoutOffset = 4.dp, titleSp = 9.5f, smallSp = 8f, stampSp = 17f, inset = 3.dp,
    )
    CardSize.BOARD -> CardMetrics(
        corner = 5.dp, border = 1.5.dp, costBadge = 16.dp, atkBadge = 16.dp, pvBadge = 16.dp,
        popoutOffset = 2.5.dp, titleSp = 7f, smallSp = 6f, stampSp = 11f, inset = 2.dp,
    )
    CardSize.DETAIL -> CardMetrics(
        corner = 12.dp, border = 3.dp, costBadge = 38.dp, atkBadge = 38.dp, pvBadge = 38.dp,
        popoutOffset = 6.dp, titleSp = 15f, smallSp = 11f, stampSp = 30f, inset = 6.dp,
    )
}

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
    tooExpensive: Boolean = false,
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
        tooExpensive -> BattleColors.InvalidDrop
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
 * - Haut-gauche (pop-out 3D) : COÛT en énergie (badge bleu néon).
 * - Haut-droite (pop-out 3D) : ATTAQUE (badge ambre) ou BONUS RÉALISATEUR (badge vert +?).
 * - Bas de la carte (pop-out 3D) : POINTS DE VIE (badge vert biseauté, rouge si dégâts).
 * - Pied : Titre du film/série en bandeau cinéma 2 lignes adaptatif.
 */
@Composable
fun BattleCard(
    card: CardFaceUi,
    size: CardSize,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    dragging: Boolean = false,
    rejected: Boolean = false,
    energyAvailable: Int? = null,
    width: Dp = size.widthDp.dp,
    /** Vrai : l'appelant dessine les pastilles lui-même ; la carte n'affiche que le corps. */
    statsOverlay: Boolean = false,
) {
    val m = remember(size) { metricsFor(size) }
    val motion = rememberMotionEnabled()
    val height = width * (size.heightDp / size.widthDp)
    val shape = remember(m.corner) { RoundedCornerShape(m.corner) }
    val palette = remember(card.rarity) { card.rarity.toPalette() }
    val flop = card.status == CardStatus.FLOP
    val pending = card.status == CardStatus.PENDING
    val tooExpensive = energyAvailable != null && card.status == CardStatus.ALIVE && card.cost > energyAvailable && size != CardSize.BOARD
    val description = remember(card, tooExpensive) {
        cardDescription(card) + if (tooExpensive) ", coût supérieur à l'énergie disponible" else ""
    }
    val borderColor = when {
        rejected -> BattleColors.InvalidDrop
        selected || dragging -> Color.White
        else -> palette.background
    }
    val borderWidth = if (selected || dragging || rejected) m.border * 1.8f else m.border

    // Conteneur racine sans clip pour permettre l'effet Pop-out 3D des badges
    Box(
        modifier = modifier
            .size(width, height)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        // --- COUCHE 1 : Corps de la carte (découpé avec coins arrondis) ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(BattleColors.CinemaPetrol),
        ) {
            PosterImage(
                posterPath = card.posterPath,
                title = card.title,
                rarity = card.rarity,
                kind = card.kind,
                displayWidth = width,
                displayHeight = height,
                tmdbSize = size.tmdbSize(),
                modifier = Modifier.fillMaxSize(),
                desaturate = flop || tooExpensive,
            )

            // Dégradé sombre cinématique inférieur pour faire ressortir le titre
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .background(ScrimBrush)
            )

            // Indicateur discret de type de carte (film, acteur, réalisateur)
            if (size != CardSize.BOARD) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 3.dp)
                        .size(16.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(card.kind.icon(), null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(11.dp))
                }
            }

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
                                start = 2.dp,
                                end = 2.dp,
                                top = if (size == CardSize.BOARD) 1.dp else 2.dp,
                                bottom = if (card.showsPv && !flop) (m.popoutOffset + 3.dp) else (if (size == CardSize.BOARD) 1.dp else 2.5.dp),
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

            // Tampon FLOP animé
            if (flop) {
                val stamp = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    if (motion) stamp.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) else stamp.snapTo(1f)
                }
                val stampScale: () -> Float = { 1.9f - 0.9f * stamp.value }
                val stampAlpha: () -> Float = { (stamp.value * 3f).coerceIn(0f, 1f) }
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)))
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

            if (card.hitAmount > 0) HitNumber(card.hitAmount, motion, m.stampSp)

            // Voile sombre subtil opaque si non jouable (sans découpe ni texte parasite)
            if (tooExpensive) {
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
        }

        // --- COUCHE 2 : Pastilles 3D Pop-out (non rognées, débordant de la carte) ---
        if (!statsOverlay) {
            // Pastille COÛT EN ÉNERGIE (Haut-Gauche)
            PopoutStatBadge(
                value = card.cost,
                baseValue = card.costBase,
                type = PopoutBadgeType.COST,
                size = m.costBadge,
                tooExpensive = tooExpensive,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = -m.popoutOffset, y = -m.popoutOffset),
            )

            // Pastille HAUT-DROITE :
            // - Réalisateur : bonus PV en vert (DIRECTOR_BONUS)
            // - Acteur : bonus ATK en ambre (ATK avec isPerson = true)
            // - Film / Série : ATK en ambre
            if (card.kind == CardKind.DIRECTOR) {
                val bonus = card.personBonus?.amount ?: card.atk
                PopoutStatBadge(
                    value = bonus,
                    baseValue = bonus,
                    type = PopoutBadgeType.DIRECTOR_BONUS,
                    size = m.atkBadge,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = m.popoutOffset, y = -m.popoutOffset),
                )
            } else if (card.showsAtk) {
                PopoutStatBadge(
                    value = card.atk,
                    baseValue = card.atkBase,
                    type = PopoutBadgeType.ATK,
                    size = m.atkBadge,
                    isPerson = card.isPerson,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = m.popoutOffset, y = -m.popoutOffset),
                )
            }

            // Pastille POINTS DE VIE (Bas-Centre débordante) pour les Films et Séries
            if (card.showsPv && !flop) {
                PopoutStatBadge(
                    value = card.pv,
                    baseValue = card.pvMax,
                    type = PopoutBadgeType.PV,
                    size = m.pvBadge,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = m.popoutOffset),
                )
            }
        }
    }
}

private fun Modifier.stampBorder(color: Color): Modifier =
    this.then(Modifier.drawWithCache {
        val stroke = Stroke(width = 1.5.dp.toPx())
        val r = CornerRadius(3.dp.toPx())
        onDrawBehind { drawRoundRect(color, style = stroke, cornerRadius = r) }
    })

@Composable
private fun BoxScope.HitNumber(amount: Int, motion: Boolean, sp: Float) {
    val p = remember(amount) { Animatable(0f) }
    LaunchedEffect(amount) { if (motion) p.animateTo(1f, tween(900, easing = LinearOutSlowInEasing)) else p.snapTo(0f) }
    Text(
        "−$amount", color = Color.White, fontSize = sp.sp, fontWeight = FontWeight.Black, maxLines = 1,
        modifier = Modifier.align(Alignment.Center)
            .graphicsLayer {
                translationY = -p.value * 22.dp.toPx()
                alpha = 1f - 0.85f * p.value * p.value
            }
            .background(BattleColors.PvCritical.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp),
    )
}

// --- Aperçus ------------------------------------------------------------------------------------

internal fun previewFace(
    id: String = "p", title: String = "Inception", kind: CardKind = CardKind.MOVIE, rarity: CardRarity = CardRarity.RARE,
    cost: Int = 3, atk: Int = 4, pv: Int = 5, pvMax: Int = 5, status: CardStatus = CardStatus.ALIVE, bonus: PersonBonusUi? = null,
    atkBase: Int = atk, costBase: Int = cost,
) = CardFaceUi(id, title, null, cost, kind, rarity, atk, pv, pvMax, status, bonus, atkBase = atkBase, costBase = costBase)

@Composable
internal fun BattlePreviewSurface(content: @Composable () -> Unit) {
    Box(Modifier.background(BattleColors.Ink).padding(14.dp)) { content() }
}

@Composable
private fun CardStates(size: CardSize) {
    val g = Arrangement.spacedBy(10.dp)
    Column(verticalArrangement = g) {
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
