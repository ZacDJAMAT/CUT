package com.saturne.cut.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.R
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryFilmStripOverlay
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LoopingRawVideo
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelCenterOffsetY
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelHeight
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelWidth
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.rememberFilmReelScroll
import com.saturne.cut.ui.theme.RarityPalette
import com.saturne.cut.ui.theme.toPalette

/**
 * Composant principal représentant une carte du jeu CUT.
 * Supporte le mode portrait (Ticket de cinéma),
 * ainsi que l'inclinaison 3D interactive au toucher.
 */
@Composable
fun CutCard(
    card: CutCardModel,
    modifier: Modifier = Modifier,
    legendary: LegendaryRevealState? = null,
    /** Ouverture (0..1) d'une fenêtre transparente à la place de la bobine, pour voir la pellicule derrière la carte. */
    windowCutout: (() -> Float)? = null,
) {
    val palette = remember(card.rarity) { card.rarity.toPalette() }

    val cardModifier = modifier
            .width(240.dp)
            .aspectRatio(240f / 436f)


    Box(
        modifier = cardModifier
            .then(
                if (windowCutout == null) Modifier else Modifier
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val open = windowCutout()
                        if (open > 0f) {
                            val w = ReelWidth.toPx()
                            val h = ReelHeight.toPx()
                            drawRoundRect(
                                color = Color.Black.copy(alpha = open),
                                topLeft = Offset((size.width - w) / 2f, size.height / 2f + ReelCenterOffsetY.toPx() - h / 2f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(4.dp.toPx()),
                                blendMode = BlendMode.DstOut
                            )
                        }
                    }
            )
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(palette.background)
            .padding(4.dp)
    ) {
        StandardCardContent(card = card, palette = palette, legendary = legendary)

    }
}

// =========================================================================
// 1. MODE STANDARD : DESIGN "TICKET DE CINÉMA" (PORTRAIT)
// =========================================================================
@Composable
private fun StandardCardContent(
    card: CutCardModel,
    palette: RarityPalette,
    legendary: LegendaryRevealState? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(9.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // En-tête (Catégorie + Année + Rareté)
        CardHeader(card = card, palette = palette, legendary = legendary)

        // Titre & Record Mythique
        Box(modifier = Modifier.fadeVisible(legendary == null || legendary.finished)) {
            CardTitleBlock(card = card, palette = palette)
        }

        // Bloc Pellicule (Perforations + Affiche 2:3)
        FilmReelSection(
            imageUrl = card.imageUrl,
            contentDescription = card.name,
            accentColor = palette.accent,
            legendary = legendary,
            modifier = Modifier.fillMaxWidth()
        )

        // Talon du ticket détachable (Stub) avec encoches et métadonnées
        TicketStubSection(
            card = card,
            palette = palette,
            legendary = legendary,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

// =========================================================================
// SOUS-COMPOSANTS MODULAIRES (BONNES PRATIQUES)
// =========================================================================

@Composable
private fun CardHeader(
    card: CutCardModel,
    palette: RarityPalette,
    modifier: Modifier = Modifier,
    legendary: LegendaryRevealState? = null
) {
    val showKind = legendary == null || legendary.revealedItems.isNotEmpty()
    val showYear = legendary == null || legendary.revealedItems.size >= 2
    val showRarity = legendary == null || legendary.finished
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Catégorie + Année
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = card.kind.label.uppercase(),
                color = palette.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.fadeVisible(showKind)
            )
            if (!card.kind.isPerson && !card.subtitle.isNullOrBlank()) {
                Text(
                    text = " · ${card.subtitle}",
                    color = palette.accent.copy(alpha = 0.7f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fadeVisible(showYear)
                )
            }
        }

        // Losange lumineux + Rareté
        Row(
            modifier = Modifier.fadeVisible(showRarity),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .rotate(45f)
                    .background(palette.accent)
            )
            Text(
                text = card.rarity.label.uppercase(),
                color = palette.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

/**
 * Titre qui réduit sa police jusqu'à tenir en entier dans la zone prévue (≈ 2 lignes à 14 sp),
 * pour que la taille de la carte ne change pas quel que soit le titre. En dernier recours
 * (police au plancher, 3 lignes), le texte est tronqué par « … ».
 */
@Composable
private fun AutoSizeTitle(text: String) {
    var fontSize by remember(text) { mutableStateOf(TITLE_MAX_SP) }
    var fits by remember(text) { mutableStateOf(false) }

    Text(
        text = text,
        color = Color(0xFFF4F2EE),
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Serif, // Équivalent Georgia / Times New Roman
        textAlign = TextAlign.Center,
        maxLines = TITLE_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        lineHeight = (fontSize * TITLE_LINE_HEIGHT_RATIO).sp,
        onTextLayout = { layout ->
            val tooBig = layout.hasVisualOverflow ||
                layout.lineCount * fontSize * TITLE_LINE_HEIGHT_RATIO > TITLE_HEIGHT_BUDGET_SP
            if (tooBig && fontSize > TITLE_MIN_SP) {
                fontSize = (fontSize - TITLE_STEP_SP).coerceAtLeast(TITLE_MIN_SP)
            } else {
                fits = true
            }
        },
        // Masque les passes de mesure intermédiaires pour éviter un clignotement.
        modifier = Modifier.drawWithContent { if (fits) drawContent() }
    )
}

private const val TITLE_MAX_SP = 14f
private const val TITLE_MIN_SP = 8f
private const val TITLE_STEP_SP = 0.5f
private const val TITLE_MAX_LINES = 3
private const val TITLE_LINE_HEIGHT_RATIO = 1.15f
private const val TITLE_HEIGHT_BUDGET_SP = 36f

@Composable
private fun CardTitleBlock(
    card: CutCardModel,
    palette: RarityPalette,
    compact: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (compact) 24.dp else 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AutoSizeTitle(text = card.name)

        // Badge de record si la carte est un Mythe
        if (!card.mythRecord.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = "Record",
                    tint = palette.accent,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = card.mythRecord,
                    color = palette.accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FilmReelSection(
    imageUrl: String?,
    contentDescription: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    legendary: LegendaryRevealState? = null
) {
    // Les bords de la bobine défilent pendant la révélation légendaire, comme les images
    val reelScroll = rememberFilmReelScroll(active = legendary != null && legendary.playVideo && !legendary.finished)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF060509))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Perforations gauches de la pellicule
        FilmPerforations(
            color = accentColor,
            scroll = reelScroll,
            modifier = Modifier
                .width(12.dp)
                .aspectRatio(12f / 300f)
        )

        // Zone de l'affiche (Format 2:3)
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (legendary != null) {
                LegendaryPoster(
                    imageUrl = imageUrl,
                    contentDescription = contentDescription,
                    accentColor = accentColor,
                    state = legendary
                )
            } else if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                NoImagePlaceholder()
            }
        }

        // Perforations droites de la pellicule
        FilmPerforations(
            color = accentColor,
            scroll = reelScroll,
            modifier = Modifier
                .width(12.dp)
                .aspectRatio(12f / 300f)
        )
    }
}

@Composable
private fun FilmPerforations(
    color: Color,
    modifier: Modifier = Modifier,
    /** Avancement (0..1) d'un cran de perforation vers le bas. */
    scroll: Float = 0f
) {
    Canvas(modifier = modifier) {
        val stepPx = 12.dp.toPx()
        val radiusPx = 1.6.dp.toPx()
        var currentY = 6.dp.toPx() + scroll * stepPx - stepPx
        while (currentY < size.height) {
            drawCircle(
                color = color.copy(alpha = 0.5f),
                radius = radiusPx,
                center = Offset(x = size.width / 2f, y = currentY)
            )
            currentY += stepPx
        }
    }
}

@Composable
private fun TicketStubSection(
    card: CutCardModel,
    palette: RarityPalette,
    modifier: Modifier = Modifier,
    legendary: LegendaryRevealState? = null
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Dessin de la ligne pointillée et des deux encoches demi-cercles (Ticket de cinéma)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )

            // Encoches latérales du ticket
            val notchRadius = 5.5.dp.toPx()
            drawCircle(
                color = palette.background,
                radius = notchRadius,
                center = Offset(x = -6.dp.toPx(), y = 0f)
            )
            drawCircle(
                color = palette.background,
                radius = notchRadius,
                center = Offset(x = size.width + 6.dp.toPx(), y = 0f)
            )
        }

        // Métadonnées centrées dans le talon (masquées pour les cartes légendaires)
        if (card.rarity != CardRarity.LEGENDARY) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 6.dp, start = 12.dp, end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (legendary != null) {
                    LegendaryStubLines(state = legendary, accentColor = palette.accent)
                } else {
                    MetadataDetails(card = card, accentColor = palette.accent)
                }
            }
        }
    }
}

@Composable
private fun MetadataDetails(
    card: CutCardModel,
    accentColor: Color
) {
    if (card.kind.isPerson) {
        if (!card.subtitle.isNullOrBlank()) {
            Text(
                text = card.subtitle,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 12.sp
            )
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!card.director.isNullOrBlank()) {
                MetaItemRow(
                    icon = Icons.Default.TheaterComedy,
                    text = card.director,
                    accentColor = accentColor
                )
            }
            if (!card.saga.isNullOrBlank()) {
                MetaItemRow(
                    icon = Icons.Default.Movie,
                    text = card.saga,
                    accentColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun MetaItemRow(
    icon: ImageVector,
    text: String,
    accentColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Fondu animé vers/depuis l'invisible, sans changer la mise en page (la carte garde sa taille). */
@Composable
private fun Modifier.fadeVisible(visible: Boolean): Modifier {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(400), label = "fadeVisible")
    return graphicsLayer { this.alpha = alpha }
}

/**
 * Zone d'affiche d'une carte légendaire : la vidéo de pellicule (avec l'info en cours en grand)
 * jusqu'à la fin de la révélation, puis fondu vers l'affiche avec un éclat blanc.
 */
@Composable
private fun LegendaryPoster(
    imageUrl: String?,
    contentDescription: String,
    accentColor: Color,
    state: LegendaryRevealState
) {
    val imageAlpha by animateFloatAsState(if (state.finished) 1f else 0f, tween(600), label = "legendaryPoster")
    val flash = remember { Animatable(0f) }
    LaunchedEffect(state.finished) {
        if (state.finished) {
            flash.snapTo(0.8f)
            flash.animateTo(0f, tween(700))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.playVideo && imageAlpha < 1f) {
            LoopingRawVideo(resId = R.raw.legendary_film_overlay, modifier = Modifier.fillMaxSize())
        }
        if (state.playVideo && imageAlpha < 1f) {
            LegendaryFilmStripOverlay(modifier = Modifier.fillMaxSize())
        }
        // L'affiche est chargée dès le départ (alpha 0) pour apparaître sans délai
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = if (state.finished) contentDescription else null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imageAlpha }
            )
        } else if (state.finished) {
            NoImagePlaceholder()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = flash.value }
                .background(Color(0xFFFFF1B8))
        )
    }
}

/** Infos déjà révélées (hors type, affiché dans l'en-tête), qui se posent une à une dans le talon. */
@Composable
private fun LegendaryStubLines(
    state: LegendaryRevealState,
    accentColor: Color
) {
    // Le talon ne fait que ~44 dp de haut : une info par ligne (libellé + valeur) pour que rien ne soit coupé,
    // notamment l'année des dates
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        state.revealedItems.drop(1).forEach { item ->
            key(item.label) {
                AnimatedVisibility(
                    visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
                    enter = androidx.compose.animation.fadeIn(tween(500))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = item.label,
                            color = accentColor,
                            fontSize = 7.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = item.value,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = if (item.isFlag) 14.sp else 10.sp,
                            lineHeight = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoImagePlaceholder() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "?",
            color = Color.White.copy(alpha = 0.3f),
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif
        )
    }
}

// =========================================================================
// 3. PREVIEWS ANDROID STUDIO (POUR TESTER SANS LANCER L'ÉMULATEUR)
// =========================================================================

@Preview(showBackground = true, backgroundColor = 0xFF121212, name = "Cartes Standard (Portrait)")
@Composable
private fun CutCardStandardPreview() {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Exemple 1 : Carte Film Légendaire
        CutCard(
            card = CutCardModel(
                id = "1",
                name = "Pulp Fiction",
                kind = CardKind.MOVIE,
                rarity = CardRarity.LEGENDARY,
                subtitle = "1994",
                director = "Quentin Tarantino",
                saga = "Indépendant"
            )
        )

        // Exemple 2 : Carte Mythe avec Record
        CutCard(
            card = CutCardModel(
                id = "2",
                name = "Avatar",
                kind = CardKind.MOVIE,
                rarity = CardRarity.MYTHIC,
                subtitle = "2009",
                director = "James Cameron",
                saga = "Saga Avatar",
                mythRecord = "Plus grand succès du box-office mondial"
            )
        )
    }
}

