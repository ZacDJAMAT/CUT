package com.saturne.cut.ui.components.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush
import com.saturne.cut.ui.components.battle.mythic.drawMythDivider
import com.saturne.cut.ui.components.battle.mythic.mythDividerBrush

/*
 * Visuel du texte de la fiche d'une carte (CardSheet.kt, en-tête et « Plus d'informations » de CardZoomOverlay.kt), partagé avec les écrans
 * de compte : titres dorés à filet, corps clair à grand interligne, étiquettes argentées. Seul le style est partagé, pas la mise en page.
 */

/** Texte secondaire (légendes, étiquettes, citations). */
val SheetSoft = BattleColors.CinemaSilver

/** Espacements de la fiche. */
object SheetSpacing {
    /** Marge horizontale du contenu. */
    val Horizontal = 22.dp

    /** Marge verticale autour d'une rubrique. */
    val Section = 14.dp
}

/** Taille par défaut des titres de rubrique. */
private val SHEET_TITLE_SIZE = 17.sp

/** Interlignes relatifs à la taille du texte. */
private const val TITLE_LINE_HEIGHT_RATIO = 1.25f
private const val BODY_LINE_HEIGHT_RATIO = 1.5f

/** Filet à losange sous un titre. */
private val DIVIDER_WIDTH = 180.dp
private val DIVIDER_HEIGHT = 12.dp

/** Texte justifié : césure française, pour éviter les grands blancs entre les mots. */
private val JustifiedStyle = TextStyle(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph, localeList = LocaleList("fr-FR"))

/**
 * Styles de texte de la fiche. Ceux de l'en-tête complètent le style de texte courant (comme `Text(color = …, fontSize = …)`) ;
 * l'action dorée le remplace entièrement, comme dans la fiche d'origine : le rendu reste identique.
 */
object SheetText {
    private val HeaderNameBase = TextStyle(color = BattleColors.OnDark, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black)
    private val HeaderLabelBase = TextStyle(color = SheetSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    private val HeaderDetailBase = TextStyle(color = SheetSoft, fontSize = 13.sp, lineHeight = 18.sp)

    /** Nom en tête de fiche (nom de la carte, pseudo). */
    val HeaderName: TextStyle
        @Composable @ReadOnlyComposable get() = LocalTextStyle.current.merge(HeaderNameBase)

    /** Étiquette courte sous le nom (type de carte, rôle). */
    val HeaderLabel: TextStyle
        @Composable @ReadOnlyComposable get() = LocalTextStyle.current.merge(HeaderLabelBase)

    /** Informations courtes sous l'étiquette. */
    val HeaderDetail: TextStyle
        @Composable @ReadOnlyComposable get() = LocalTextStyle.current.merge(HeaderDetailBase)

    /** Action dorée en capitales, comme « PLUS D'INFORMATIONS ». */
    val Action = TextStyle(brush = MythTitleBrush, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp)
}

/** Titre de rubrique, au style du titre du mythe : lettres d'or et filet à losange teinté de [accent]. */
@Composable
fun SheetTitle(title: String, accent: Color, fontSize: TextUnit = SHEET_TITLE_SIZE) {
    Text(
        title.uppercase(),
        style = TextStyle(
            brush = MythTitleBrush, fontSize = fontSize, lineHeight = fontSize * TITLE_LINE_HEIGHT_RATIO, fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp, textAlign = TextAlign.Center,
        ),
        // Annoncé comme titre : les lecteurs d'écran permettent de sauter de rubrique en rubrique
        modifier = Modifier.semantics { heading() },
    )
    Box(
        Modifier.padding(top = 6.dp, bottom = 12.dp).size(DIVIDER_WIDTH, DIVIDER_HEIGHT).drawWithCache {
            val line = mythDividerBrush()
            onDrawBehind { drawMythDivider(line, accent) }
        },
    )
}

/** Corps de texte clair, à grand interligne ; justifié avec césure si [align] le demande. */
@Composable
fun SheetBody(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Center,
) {
    Text(
        text, color = BattleColors.OnDark, fontSize = fontSize, lineHeight = fontSize * BODY_LINE_HEIGHT_RATIO, fontWeight = weight,
        textAlign = align, modifier = modifier,
        style = if (align == TextAlign.Justify) LocalTextStyle.current.merge(JustifiedStyle) else LocalTextStyle.current,
    )
}

/** Une information étiquetée (« E-mail », « Rôle »…) : l'étiquette argentée au-dessus, la valeur claire dessous. */
@Composable
fun SheetLabelValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = SheetText.HeaderLabel, textAlign = TextAlign.Center)
        SheetBody(value, fontSize = 16.sp)
    }
}
