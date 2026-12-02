package com.saturne.cut.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardCredit
import com.saturne.cut.domain.model.CardDetails
import com.saturne.cut.domain.model.CardSection
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetTitle

// Fiche d'une carte : une seule colonne centrée qui défile vers le bas, chaque rubrique sous un titre au style de celui du mythe.
// Elle occupe toujours au moins la hauteur disponible : avec peu d'informations, les images grandissent et l'espace se répartit.

/** En dessous de cette longueur, un synopsis ou une biographie est « court » : texte et images grandissent. */
private const val SHORT_STORY_LENGTH = 320

/** Nombre de colonnes d'affiches : moins il y a à lire ou à montrer, plus elles sont grandes. */
internal fun workColumns(count: Int, storyLength: Int): Int = when {
    count <= 2 -> 1
    count <= 4 || storyLength < SHORT_STORY_LENGTH -> 2
    else -> 3
}

/** Nombre de colonnes de portraits : un seul est centré, jusqu'à quatre sont sur deux colonnes. */
internal fun peopleColumns(count: Int): Int = when {
    count <= 1 -> 1
    count <= 4 -> 2
    else -> 3
}

/**
 * Contenu de la fiche. [minHeight] est la hauteur visible, toujours remplie ; [reveal] (0..1) dit à quel point la fiche est ouverte : les
 * rubriques arrivent l'une après l'autre. [notice] signale un chargement ou une fiche indisponible.
 */
@Composable
internal fun CardSheetContent(
    details: CardDetails,
    accent: Color,
    mythTitle: String?,
    mythDescription: String?,
    notice: String?,
    minHeight: Dp,
    reveal: () -> Float,
    modifier: Modifier = Modifier,
) {
    val storyLength = details.sections.filterIsInstance<CardSection.Story>().sumOf { it.text.length }
    var order = 0
    Column(
        modifier.fillMaxWidth().heightIn(min = minHeight).padding(horizontal = SheetSpacing.Horizontal, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (mythTitle != null) {
            Block(order++, reveal) {
                SheetTitle(mythTitle, accent, fontSize = 23.sp)
                mythDescription?.takeIf { it.isNotBlank() }?.let { SheetBody(it, fontSize = 16.sp, weight = FontWeight.SemiBold) }
            }
        }
        if (details.tagline != null || details.genres.isNotEmpty()) {
            Block(order++, reveal) {
                details.tagline?.let {
                    Text(
                        "« $it »", color = SheetSoft, fontSize = 16.sp, lineHeight = 23.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.size(10.dp))
                }
                if (details.genres.isNotEmpty()) SheetBody(details.genres.joinToString("  ·  "), fontSize = 14.sp, weight = FontWeight.Bold)
            }
        }
        details.sections.forEach { section ->
            Block(order++, reveal) {
                SheetTitle(section.title, accent)
                when (section) {
                    is CardSection.Lines -> section.lines.forEach { SheetBody(it, fontSize = 16.sp) }
                    // Texte long : justifié, avec césure française pour éviter les grands blancs entre les mots
                    is CardSection.Story -> SheetBody(
                        section.text, fontSize = if (section.text.length < SHORT_STORY_LENGTH) 18.sp else 16.sp,
                        align = TextAlign.Justify, modifier = Modifier.fillMaxWidth(),
                    )
                    is CardSection.People -> CreditGrid(section.people, peopleColumns(section.people.size)) { Portrait(it) }
                    is CardSection.Works -> CreditGrid(section.works, workColumns(section.works.size, storyLength)) { Poster(it) }
                }
            }
        }
        notice?.let { Block(order, reveal) { SheetBody(it, fontSize = 15.sp) } }
    }
}

/** Une rubrique, qui monte en apparaissant un peu après la précédente. */
@Composable
private fun Block(order: Int, reveal: () -> Float, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = SheetSpacing.Section).graphicsLayer {
            val start = 0.3f + 0.09f * order.coerceAtMost(4)
            val p = ((reveal() - start) / (1f - start)).coerceIn(0f, 1f)
            alpha = p
            translationY = (1f - p) * 36.dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

/** Des images avec leur légende, en [columns] colonnes ; une dernière rangée incomplète reste centrée. */
@Composable
private fun CreditGrid(credits: List<CardCredit>, columns: Int, image: @Composable (CardCredit) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        credits.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val margin = (columns - row.size) / 2f
                if (margin > 0f) Spacer(Modifier.weight(margin))
                row.forEach { credit ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        image(credit)
                        Spacer(Modifier.size(6.dp))
                        Text(
                            credit.name, color = BattleColors.OnDark, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        credit.detail?.let {
                            Text(it, color = SheetSoft, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (margin > 0f) Spacer(Modifier.weight(margin))
            }
        }
    }
}

@Composable
private fun Portrait(credit: CardCredit) {
    // Une personne seule ne remplit pas toute la largeur
    CreditImage(credit, TmdbImageSize.W342, CircleShape, Modifier.fillMaxWidth(0.82f).heightIn(max = 150.dp).aspectRatio(1f, matchHeightConstraintsFirst = true))
}

@Composable
private fun Poster(credit: CardCredit) {
    CreditImage(credit, TmdbImageSize.W500, RoundedCornerShape(10.dp), Modifier.fillMaxWidth().aspectRatio(2f / 3f))
}

/** L'image TMDB, ou l'initiale quand il n'y en a pas. */
@Composable
private fun CreditImage(credit: CardCredit, size: TmdbImageSize, shape: Shape, modifier: Modifier) {
    val url = remember(credit.imagePath) { TmdbNetworkClient.buildPosterUrl(credit.imagePath, size) }
    Box(modifier.clip(shape).background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
        Text(credit.name.take(1).uppercase(), color = SheetSoft, fontSize = 26.sp, fontWeight = FontWeight.Black)
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
