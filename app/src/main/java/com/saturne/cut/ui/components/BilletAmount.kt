package com.saturne.cut.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.saturne.cut.R

/** Un montant en billets : le chiffre et l'icône des billets, jamais le mot. [shadow] vaut pour les deux. */
@Composable
fun BilletAmount(
    amount: Int,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp,
    fontWeight: FontWeight = FontWeight.Black,
    /** Ombre du chiffre, pour le lire sans fond. */
    shadow: Shadow? = null,
    /** Espace entre le chiffre et l'icône. */
    gap: Dp = 3.dp,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        Text("$amount", color = color, fontSize = fontSize, fontWeight = fontWeight, style = TextStyle(shadow = shadow))
        Box {
            // La même ombre que le chiffre : une copie noircie, décalée et floutée, sous le billet
            if (shadow != null) {
                val density = LocalDensity.current
                Icon(
                    painterResource(R.drawable.ic_currency_billet), contentDescription = null, tint = shadow.color,
                    modifier = Modifier
                        .size(iconSize)
                        .offset { IntOffset(shadow.offset.x.roundToInt(), shadow.offset.y.roundToInt()) }
                        .blur(with(density) { (shadow.blurRadius / 2f).toDp() }, BlurredEdgeTreatment.Unbounded),
                )
            }
            Icon(painterResource(R.drawable.ic_currency_billet), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(iconSize))
        }
    }
}
