package com.saturne.cut.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.geometry.Offset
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
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.theme.RarityPalette
import com.saturne.cut.ui.theme.toPalette

/**
 * Composant principal représentant une carte du jeu CUT.
 * Supporte le mode portrait (Ticket de cinéma) et le mode paysage (Full Art),
 * ainsi que l'inclinaison 3D interactive au toucher.
 */
@Composable
fun CutCard(
    card: CutCardModel,
    modifier: Modifier = Modifier,
    isFullArt: Boolean = false
) {
    val palette = remember(card.rarity) { card.rarity.toPalette() }

    // États pour l'effet d'inclinaison 3D (Tilt) au toucher
    var rotX by remember { mutableFloatStateOf(0f) }
    var rotY by remember { mutableFloatStateOf(0f) }

    val animatedRotX by animateFloatAsState(targetValue = rotX, animationSpec = tween(150), label = "rotX")
    val animatedRotY by animateFloatAsState(targetValue = rotY, animationSpec = tween(150), label = "rotY")

    val cardModifier = if (isFullArt) {
        modifier
            .width(360.dp)
            .aspectRatio(436f / 240f)
    } else {
        modifier
            .width(240.dp)
            .aspectRatio(240f / 436f)
    }

    Box(
        modifier = cardModifier
            .graphicsLayer {
                rotationX = animatedRotX
                rotationY = animatedRotY
                cameraDistance = 14f * density
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { rotX = 0f; rotY = 0f },
                    onDragCancel = { rotX = 0f; rotY = 0f },
                    onDrag = { change, _ ->
                        val x = (change.position.x / size.width).coerceIn(0f, 1f)
                        val y = (change.position.y / size.height).coerceIn(0f, 1f)
                        rotX = (0.5f - y) * 16f
                        rotY = (x - 0.5f) * 16f
                    }
                )
            }
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(palette.background)
            .padding(4.dp)
    ) {
        if (isFullArt) {
            FullArtCardContent(card = card, palette = palette)
        } else {
            StandardCardContent(card = card, palette = palette)
        }
    }
}

// =========================================================================
// 1. MODE STANDARD : DESIGN "TICKET DE CINÉMA" (PORTRAIT)
// =========================================================================
@Composable
private fun StandardCardContent(
    card: CutCardModel,
    palette: RarityPalette
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(9.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // En-tête (Catégorie + Année + Rareté)
        CardHeader(card = card, palette = palette, isFullArt = false)

        // Titre & Record Mythique
        CardTitleBlock(card = card, palette = palette)

        // Bloc Pellicule (Perforations + Affiche 2:3)
        FilmReelSection(
            imageUrl = card.imageUrl,
            contentDescription = card.name,
            accentColor = palette.accent,
            modifier = Modifier.fillMaxWidth()
        )

        // Talon du ticket détachable (Stub) avec encoches et métadonnées
        TicketStubSection(
            card = card,
            palette = palette,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

// =========================================================================
// 2. MODE FULL ART : DESIGN PAYSAGE & GLASSMORPHISM
// =========================================================================
@Composable
private fun FullArtCardContent(
    card: CutCardModel,
    palette: RarityPalette
) {
    val artUrl = card.backdropUrl ?: card.imageUrl
    val isPosterOnly = card.backdropUrl == null && card.imageUrl != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(9.dp))
            .background(palette.background)
    ) {
        // Arrière-plan flouté si on n'a qu'une affiche portrait
        if (isPosterOnly && artUrl != null) {
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(22.dp)
            )
        }

        // Image principale plein cadre
        if (artUrl != null) {
            AsyncImage(
                model = artUrl,
                contentDescription = card.name,
                contentScale = if (isPosterOnly) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            NoImagePlaceholder()
        }

        // En-tête flottant (Badges effet verre dépoli)
        CardHeader(
            card = card,
            palette = palette,
            isFullArt = true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(8.dp)
        )

        // Talon flottant en bas (Glassmorphism)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x570E0C14))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                .padding(vertical = 8.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            CardTitleBlock(card = card, palette = palette, compact = true)
            MetadataDetails(card = card, accentColor = palette.accent)
        }
    }
}

// =========================================================================
// SOUS-COMPOSANTS MODULAIRES (BONNES PRATIQUES)
// =========================================================================

@Composable
private fun CardHeader(
    card: CutCardModel,
    palette: RarityPalette,
    isFullArt: Boolean,
    modifier: Modifier = Modifier
) {
    val pillModifier = if (isFullArt) {
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x570E0C14))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Catégorie + Année
        Row(modifier = pillModifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = card.kind.label.uppercase(),
                color = palette.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            if (!card.kind.isPerson && !card.subtitle.isNullOrBlank()) {
                Text(
                    text = " · ${card.subtitle}",
                    color = palette.accent.copy(alpha = 0.7f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Losange lumineux + Rareté
        Row(
            modifier = pillModifier,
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
    modifier: Modifier = Modifier
) {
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
            if (imageUrl != null) {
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
            modifier = Modifier
                .width(12.dp)
                .aspectRatio(12f / 300f)
        )
    }
}

@Composable
private fun FilmPerforations(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stepPx = 12.dp.toPx()
        val radiusPx = 1.6.dp.toPx()
        var currentY = 6.dp.toPx()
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
    modifier: Modifier = Modifier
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

        // Métadonnées centrées dans le talon
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp, start = 12.dp, end = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            MetadataDetails(card = card, accentColor = palette.accent)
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

@Preview(showBackground = true, backgroundColor = 0xFF121212, widthDp = 420, name = "Carte Full Art (Paysage)")
@Composable
private fun CutCardFullArtPreview() {
    Box(modifier = Modifier.padding(16.dp)) {
        CutCard(
            card = CutCardModel(
                id = "3",
                name = "Breaking Bad",
                kind = CardKind.SERIES,
                rarity = CardRarity.MYTHIC,
                subtitle = "2008",
                director = "Vince Gilligan",
                mythRecord = "Série la mieux notée au Guinness des records"
            ),
            isFullArt = true
        )
    }
}