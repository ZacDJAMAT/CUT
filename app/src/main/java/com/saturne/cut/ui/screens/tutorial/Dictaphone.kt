package com.saturne.cut.ui.screens.tutorial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors

private const val MAX_WIDTH_DP = 560
private const val CORNER_DP = 14
private const val MIN_TOUCH_DP = 48
private const val REELS_WIDTH_DP = 44
private const val REELS_HEIGHT_DP = 18
private const val LETTER_SPACING_SP = 1.5f
private const val TIGHT_LETTER_SPACING_SP = 0.5f
/** Au-delà de cette échelle de police, le compteur resserre ses lettres. */
private const val LARGE_FONT_SCALE = 1.3f
/** Interligne serré du compteur : sur deux lignes, il ne mange pas la place de la réplique. */
private const val COUNTER_LINE_HEIGHT_SP = 15

/** Ce que le dictaphone affiche et propose. */
internal data class DictaphoneContent(
    val sceneNumber: Int,
    val sceneTitle: String,
    val text: String,
    /** Change à chaque étape : la machine à écrire repart. */
    val lineKey: Int,
    val showNext: Boolean,
    val showDoForMe: Boolean,
    val showSkip: Boolean,
)

/**
 * Le dictaphone du metteur en scène : voyant REC, compteur de scène, bobines, réplique tapée à la machine (un toucher sur le
 * texte l'affiche en entier) et les boutons de l'étape. [maxHeight] le borne (grande police, petit écran) : le texte défile,
 * les boutons restent visibles. Il avale les touchers qu'il reçoit : rien ne passe au plateau à travers lui.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Dictaphone(
    content: DictaphoneContent,
    motion: Boolean,
    maxHeight: Dp,
    onNext: () -> Unit,
    onDoForMe: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    /** Faux quand le dictaphone est réduit pour ne pas cacher la cible : en grande police, le titre de scène cède sa place. */
    roomy: Boolean = true,
) {
    val shape = RoundedCornerShape(CORNER_DP.dp)
    val typewriter = rememberTypewriter(content.text, content.lineKey, motion)
    val pane = stringResource(R.string.tuto_dictaphone)
    Column(
        modifier
            .widthIn(max = MAX_WIDTH_DP.dp)
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)), shape)
            .border(1.dp, BattleColors.CinemaSilverDark.copy(alpha = 0.6f), shape)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .semantics { paneTitle = pane }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        // Dictaphone réduit en grande police : « Passer » monte dans l'en-tête (à la place des bobines), la réplique
        // gagne la rangée de boutons qu'il aurait prise seul
        val skipInHeader = content.showSkip && !roomy && LocalDensity.current.fontScale > LARGE_FONT_SCALE
        val skip: @Composable () -> Unit = {
            TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = MIN_TOUCH_DP.dp)) {
                Text(stringResource(R.string.tuto_skip), color = BattleColors.OnDarkMuted, fontSize = 15.sp)
            }
        }
        Header(content, spinning = motion && !typewriter.done, motion = motion, roomy = roomy, trailing = skip.takeIf { skipInHeader })
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(BattleColors.CinemaSilverDark.copy(alpha = 0.35f)))
        Spacer(Modifier.height(10.dp))
        LineText(
            content.text, content.lineKey, typewriter, backToTop = content.showDoForMe, motion = motion,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (content.showSkip && !skipInHeader) skip()
            if (content.showDoForMe) {
                OutlinedButton(
                    onClick = onDoForMe, modifier = Modifier.heightIn(min = MIN_TOUCH_DP.dp),
                    border = BorderStroke(1.dp, BattleColors.CinemaAmber),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BattleColors.CinemaAmberGlow),
                ) { Text(stringResource(R.string.tuto_do_for_me), fontSize = 15.sp) }
            }
            if (content.showNext) {
                Button(
                    // Premier appui pendant la frappe : la réplique s'affiche en entier, sans sauter ce qui n'a pas été lu
                    onClick = { if (typewriter.done) onNext() else typewriter.complete() }, modifier = Modifier.heightIn(min = MIN_TOUCH_DP.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BattleColors.CinemaAmber, contentColor = BattleColors.Ink),
                ) { Text(stringResource(R.string.tuto_next), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Header(
    content: DictaphoneContent,
    spinning: Boolean,
    motion: Boolean,
    roomy: Boolean,
    /** Bouton posé à droite à la place des bobines ; null : les bobines. */
    trailing: (@Composable () -> Unit)? = null,
) {
    val full = stringResource(R.string.tuto_counter, content.sceneNumber, content.sceneTitle)
    val fontScale = LocalDensity.current.fontScale
    // Grande police : le compteur passe sous le voyant et les bobines, sur toute la largeur et deux lignes au plus, lettres
    // resserrées : le titre de la scène n'est pas coupé. Dictaphone réduit : seul le numéro de scène reste, la place va à la
    // consigne (TalkBack lit toujours le titre entier)
    val large = fontScale > LARGE_FONT_SCALE && roomy
    val shortOnly = fontScale > LARGE_FONT_SCALE && !roomy
    val counter = if (shortOnly) stringResource(R.string.tuto_counter_short, content.sceneNumber) else full
    val text: @Composable (Modifier) -> Unit = { modifier ->
        Text(
            counter.uppercase(), color = BattleColors.CinemaAmberGlow, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
            letterSpacing = (if (large || trailing != null) TIGHT_LETTER_SPACING_SP else LETTER_SPACING_SP).sp, lineHeight = COUNTER_LINE_HEIGHT_SP.sp,
            maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis,
            modifier = modifier.semantics { contentDescription = full },
        )
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecLight(motion, Modifier.clearAndSetSemantics { })
            Spacer(Modifier.width(12.dp))
            if (large) Spacer(Modifier.weight(1f)) else text(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            if (trailing != null) trailing() else TapeReels(spinning, Modifier.size(REELS_WIDTH_DP.dp, REELS_HEIGHT_DP.dp))
        }
        if (large) {
            Spacer(Modifier.height(4.dp))
            text(Modifier.fillMaxWidth())
        }
    }
}
