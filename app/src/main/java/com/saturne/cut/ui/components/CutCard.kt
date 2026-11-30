package com.saturne.cut.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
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

    Box(
        modifier = modifier
            .width(CardDimensions.Width)
            .aspectRatio(CardDimensions.ASPECT_RATIO)
            .reelWindowCutout(windowCutout)
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(CardDimensions.Corner))
            .clip(RoundedCornerShape(CardDimensions.Corner))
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
    legendary: LegendaryRevealState? = null,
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
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

/**
 * La carte à la largeur donnée, miniature fidèle de son format de référence ([CardDimensions]) : même mise en page à toutes les tailles
 * (talon compris), texte et affiche composés à la résolution affichée. Une vignette et son agrandissement sont ainsi la même image.
 */
@Composable
fun ScaledCutCard(card: CutCardModel, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.aspectRatio(CardDimensions.ASPECT_RATIO)) {
        val density = LocalDensity.current
        val scale = maxWidth / CardDimensions.Width
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            CutCard(card = card, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Fondu animé vers/depuis l'invisible, sans changer la mise en page (la carte garde sa taille). */
@Composable
internal fun Modifier.fadeVisible(visible: Boolean): Modifier {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(400), label = "fadeVisible")
    return graphicsLayer { this.alpha = alpha }
}

@Composable
internal fun NoImagePlaceholder() {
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
// 2. PREVIEWS ANDROID STUDIO (POUR TESTER SANS LANCER L'ÉMULATEUR)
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

