package com.saturne.cut.ui.screens.shop.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import com.saturne.cut.R
import com.saturne.cut.ui.components.CurrencyLook
import com.saturne.cut.ui.screens.shop.formatAmount

private const val ICON_ID = "statuette"

/** Caractère de remplacement : il marque dans la phrase la place de « nombre + icône ». */
private const val ICON_MARKER = "\uFFFC"

/** Côté de l'icône, relatif à la taille du texte qui l'entoure. */
private val ICON_SIZE_EM = 1.3.em

/**
 * Une quantité de statuettes écrite en nombre suivi de l'icône de la monnaie, sans le mot « statuettes ». [template]
 * est une phrase à un seul `%1$s` (« Il manque %1$s pour cet achat. ») où le nombre et l'icône prennent la place ; sans
 * lui, seul « nombre + icône » est écrit. TalkBack lit « 12 statuettes » (ou la phrase complète), jamais l'icône seule ;
 * [spokenTemplate] donne à TalkBack une phrase que l'écran n'affiche pas (« Payer 12 statuettes » sous un simple « 12 »).
 */
@Composable
internal fun AmountText(
    amount: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    @StringRes template: Int? = null,
    @StringRes spokenTemplate: Int? = template,
) {
    val shown = "${formatAmount(amount)}\u00A0$ICON_MARKER"
    val phrase = if (template == null) shown else stringResource(template, shown)
    val spoken = pluralStringResource(R.plurals.wallet_statuettes_description, amount, amount)
    val description = if (spokenTemplate == null) spoken else stringResource(spokenTemplate, spoken)
    val text = remember(phrase) {
        buildAnnotatedString {
            append(phrase.substringBefore(ICON_MARKER))
            appendInlineContent(ICON_ID)
            append(phrase.substringAfter(ICON_MARKER))
        }
    }
    Text(
        text,
        inlineContent = STATUETTE_INLINE,
        style = style,
        color = color,
        textAlign = textAlign,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
    )
}

private val STATUETTE_INLINE = mapOf(
    ICON_ID to InlineTextContent(Placeholder(ICON_SIZE_EM, ICON_SIZE_EM, PlaceholderVerticalAlign.TextCenter)) {
        Image(painterResource(CurrencyLook.STATUETTE.icon), contentDescription = null, modifier = Modifier.fillMaxSize())
    },
)
