package com.saturne.cut.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import java.text.NumberFormat
import java.util.Locale

/** Apparence d'une monnaie : son sticker, la teinte de sa capsule et le dégradé de ses chiffres. */
enum class CurrencyLook(@DrawableRes val icon: Int, val accent: Color, val digits: List<Color>) {
    BILLET(R.drawable.ic_currency_billet, Color(0xFF8FB9A0), listOf(Color(0xFFF4F1E8), Color(0xFFDCE8DF))),
    STATUETTE(R.drawable.ic_currency_statuette, Color(0xFFD4B26A), listOf(Color(0xFFFBF4E2), Color(0xFFEBD9A2))),
}

/** Côté du sticker d'une monnaie : sert aussi à viser son centre. */
val CurrencyStickerSize = 36.dp
private val CAPSULE_HEIGHT = 26.dp
private val CAPSULE_END_PADDING = 12.dp
private val CAPSULE_TEXT_GAP = 4.dp
private const val CAPSULE_FILL_ALPHA = 0.10f
private const val CAPSULE_END_ALPHA = 0.04f
private const val CAPSULE_BORDER_ALPHA = 0.35f

/** Durée du défilement d'un solde vers sa nouvelle valeur. */
private const val COUNT_ANIMATION_MS = 600

/** Échelle du nombre au moment où le solde change, avant de retomber à 1. */
private const val POP_SCALE = 1.15f

private val DIGIT_SHADOW = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1f), blurRadius = 2f)

/**
 * Une monnaie dans l'en-tête : le sticker déborde de la capsule à gauche, le solde est écrit à droite dans un dégradé clair
 * ombré. Le solde défile vers sa nouvelle valeur et le nombre « pop » à chaque changement (sans animation si elles sont réduites).
 *
 * [scale] : réduit toute la capsule (cagnotte du combat).
 *
 * Décoratif pour TalkBack : l'en-tête annonce lui-même les deux soldes en une phrase.
 */
@Composable
fun CurrencyBadge(balance: Int, look: CurrencyLook, motion: Boolean, modifier: Modifier = Modifier, scale: Float = 1f) {
    val shown by animateIntAsState(balance, if (motion) tween(COUNT_ANIMATION_MS) else snap(), label = "currencyCount")
    val pop = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(balance) {
        // Pas de « pop » à l'affichage initial, seulement quand le solde change ensuite
        if (first) first = false else if (motion) {
            pop.snapTo(POP_SCALE)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }
    val format = remember { NumberFormat.getIntegerInstance(Locale.FRANCE) }
    val sticker = CurrencyStickerSize * scale
    Box(modifier.height(sticker), contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier
                .padding(start = sticker / 2)
                .height(CAPSULE_HEIGHT * scale)
                .background(
                    Brush.horizontalGradient(listOf(look.accent.copy(alpha = CAPSULE_FILL_ALPHA), look.accent.copy(alpha = CAPSULE_END_ALPHA))),
                    CircleShape,
                )
                .border(1.dp, look.accent.copy(alpha = CAPSULE_BORDER_ALPHA), CircleShape)
                .padding(start = sticker / 2 + CAPSULE_TEXT_GAP * scale, end = CAPSULE_END_PADDING * scale),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                format.format(shown),
                style = TextStyle(
                    brush = Brush.verticalGradient(look.digits),
                    fontSize = 15.sp * scale,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                    shadow = DIGIT_SHADOW,
                ),
                maxLines = 1,
                // Le « pop » est sur le nombre qui change, pas sur l'icône
                modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            )
        }
        Image(
            painterResource(look.icon),
            contentDescription = null,
            modifier = Modifier.size(sticker),
        )
    }
}
