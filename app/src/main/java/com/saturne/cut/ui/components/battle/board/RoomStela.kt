package com.saturne.cut.ui.components.battle.board

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.RoomLead
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/* Stèle centrale d'une salle : nom, effet, totaux des deux camps et badge du score, avec un texte qui s'ajuste à la place. */
internal fun roomThemeGradient(art: RoomArt): Brush = when (art) {
    RoomArt.NEUTRAL -> Brush.verticalGradient(listOf(Color(0xFF242C3D), Color(0xFF131722), Color(0xFF0A0D14)))
    RoomArt.IMAX -> Brush.verticalGradient(listOf(Color(0xFF13365E), Color(0xFF0C1B33), Color(0xFF070F1E)))
    RoomArt.ART_HOUSE -> Brush.verticalGradient(listOf(Color(0xFF481B30), Color(0xFF240E1B), Color(0xFF12070D)))
    RoomArt.DRIVE_IN -> Brush.verticalGradient(listOf(Color(0xFF592D1B), Color(0xFF291515), Color(0xFF120A0B)))
    RoomArt.ARMORED -> Brush.verticalGradient(listOf(Color(0xFF323D47), Color(0xFF182026), Color(0xFF0B0E12)))
    RoomArt.OPEN_CASTING -> Brush.verticalGradient(listOf(Color(0xFF523F13), Color(0xFF291E09), Color(0xFF120C03)))
    RoomArt.SILENT_FILM -> Brush.verticalGradient(listOf(Color(0xFF383631), Color(0xFF1E1D1B), Color(0xFF0E0E0D)))
    RoomArt.BIG_SCREEN -> Brush.verticalGradient(listOf(Color(0xFF4A1520), Color(0xFF260A11), Color(0xFF120508)))
    RoomArt.MIDNIGHT -> Brush.verticalGradient(listOf(Color(0xFF1B1F55), Color(0xFF0E102D), Color(0xFF060714)))
    RoomArt.MATINEE -> Brush.verticalGradient(listOf(Color(0xFF5A3F2A), Color(0xFF2E1F18), Color(0xFF150E0B)))
    RoomArt.MASTERCLASS -> Brush.verticalGradient(listOf(Color(0xFF1F4038), Color(0xFF0F211D), Color(0xFF07100E)))
    RoomArt.RED_CARPET -> Brush.verticalGradient(listOf(Color(0xFF5C1620), Color(0xFF300A11), Color(0xFF150407)))
    RoomArt.FESTIVAL -> Brush.verticalGradient(listOf(Color(0xFF4C1E52), Color(0xFF27102A), Color(0xFF120714)))
    RoomArt.RETROSPECTIVE -> Brush.verticalGradient(listOf(Color(0xFF463220), Color(0xFF231910), Color(0xFF100B07)))
    RoomArt.MARATHON -> Brush.verticalGradient(listOf(Color(0xFF1E4426), Color(0xFF102414), Color(0xFF071009)))
    RoomArt.EIGHTIES -> Brush.verticalGradient(listOf(Color(0xFF4A1757), Color(0xFF1A1240), Color(0xFF0A0820)))
    RoomArt.CLASSIC -> Brush.verticalGradient(listOf(Color(0xFF3F3A28), Color(0xFF201D14), Color(0xFF0F0E09)))
    RoomArt.NEW_RELEASES -> Brush.verticalGradient(listOf(Color(0xFF10464C), Color(0xFF092428), Color(0xFF041113)))
    RoomArt.HOMAGE -> Brush.verticalGradient(listOf(Color(0xFF4A2340), Color(0xFF261221), Color(0xFF12080F)))
    RoomArt.VIDEO_STORE -> Brush.verticalGradient(listOf(Color(0xFF12354F), Color(0xFF0A1C2A), Color(0xFF050D14)))
    RoomArt.EDITING_ROOM -> Brush.verticalGradient(listOf(Color(0xFF2F4A1A), Color(0xFF18260D), Color(0xFF0B1206)))
    RoomArt.RECALL -> Brush.verticalGradient(listOf(Color(0xFF522A4A), Color(0xFF2A1526), Color(0xFF130912)))
    RoomArt.VIP -> Brush.verticalGradient(listOf(Color(0xFF4A3A55), Color(0xFF261E2C), Color(0xFF110D15)))
    RoomArt.POPCORN_BAR -> Brush.verticalGradient(listOf(Color(0xFF5C3A10), Color(0xFF2F1D08), Color(0xFF160D03)))
    RoomArt.CRITIC -> Brush.verticalGradient(listOf(Color(0xFF3A1414), Color(0xFF1E0A0A), Color(0xFF0E0404)))
    RoomArt.DARK_ROOM -> Brush.verticalGradient(listOf(Color(0xFF1C1C20), Color(0xFF0E0E11), Color(0xFF050506)))
    RoomArt.FLOP_ROOM -> Brush.verticalGradient(listOf(Color(0xFF4A3318), Color(0xFF261A0C), Color(0xFF120C05)))
    RoomArt.CONVENTION -> Brush.verticalGradient(listOf(Color(0xFF183A5A), Color(0xFF0C1E30), Color(0xFF060E17)))
    RoomArt.EXCLUSIVE -> Brush.verticalGradient(listOf(Color(0xFF4D1A2A), Color(0xFF280D15), Color(0xFF12060A)))
    RoomArt.BOX_OFFICE -> Brush.verticalGradient(listOf(Color(0xFF244A22), Color(0xFF132611), Color(0xFF081108)))
    RoomArt.TICKET_BOOTH -> Brush.verticalGradient(listOf(Color(0xFF553018), Color(0xFF2C180C), Color(0xFF140B05)))
    RoomArt.PREMIERE -> Brush.verticalGradient(listOf(Color(0xFF2B2766), Color(0xFF161434), Color(0xFF0A0918)))
    RoomArt.FREE_SCREENING -> Brush.verticalGradient(listOf(Color(0xFF14504A), Color(0xFF0A2926), Color(0xFF041211)))
    RoomArt.INTIMATE -> Brush.verticalGradient(listOf(Color(0xFF4A2A14), Color(0xFF26150A), Color(0xFF110904)))
    RoomArt.LOBBY -> Brush.verticalGradient(listOf(Color(0xFF3E3350), Color(0xFF201A2A), Color(0xFF0F0C14)))
    RoomArt.INTERMISSION -> Brush.verticalGradient(listOf(Color(0xFF55182E), Color(0xFF2B0B18), Color(0xFF14040B)))
    RoomArt.REMAKE -> Brush.verticalGradient(listOf(Color(0xFF4C4018), Color(0xFF26200C), Color(0xFF110E05)))
    RoomArt.UNDERSTUDY -> Brush.verticalGradient(listOf(Color(0xFF203650), Color(0xFF111D2C), Color(0xFF080E16)))
    RoomArt.REBOOT -> Brush.verticalGradient(listOf(Color(0xFF16453A), Color(0xFF0B241E), Color(0xFF05110E)))
    RoomArt.SCRIPT_LEAK -> Brush.verticalGradient(listOf(Color(0xFF54351C), Color(0xFF2B1B0E), Color(0xFF140C06)))
    RoomArt.PIRACY -> Brush.verticalGradient(listOf(Color(0xFF3F1B1B), Color(0xFF1F0D12), Color(0xFF0E0608)))
    RoomArt.RUSHES -> Brush.verticalGradient(listOf(Color(0xFF2C3A4A), Color(0xFF171F29), Color(0xFF0A0E13)))
    RoomArt.TRAVELING_CINEMA -> Brush.verticalGradient(listOf(Color(0xFF4F2418), Color(0xFF29120C), Color(0xFF130806)))
    RoomArt.HIDDEN -> Brush.verticalGradient(listOf(Color(0xFF351A47), Color(0xFF1A0D24), Color(0xFF0C0612)))
}

/**
 * Grande Stèle 3D de la Salle :
 * - Arche de cinéma biseautée avec encadrement métal & couleur studio épurée.
 * - Titre blanc contouré de noir (sans cadre) et description claire.
 * - Badges de score (PV + ATK) incrustés au bord haut (Adversaire) et bas (Joueur), rayonnant d'or en cas de domination.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CentralRoomStela(
    room: RoomUi,
    compact: Boolean,
    targetable: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { CutCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp) }
    // Totaux touchés par un effet : les anciens restent affichés jusqu'à l'arrivée de l'onde ou de la vague, comme les cartes
    val before = room.totalsBefore
    val totalsKey = listOf(room.myPv, room.myAtk, room.theirPv, room.theirAtk, before)
    val animated = rememberMotionEnabled()
    val totalsLanded = remember(totalsKey) { mutableStateOf(before == null || !animated) }
    LaunchedEffect(totalsKey) {
        if (before != null && animated) {
            delay(before.delayMillis.toLong())
            totalsLanded.value = true
        }
    }
    val shown = if (totalsLanded.value || before == null) room else room.copy(
        myPv = before.myPv, myAtk = before.myAtk, theirPv = before.theirPv, theirAtk = before.theirAtk,
    )
    // Appui : la stèle se réduit de 2 % tant que le doigt est dessus, pour un retour tactile et visuel
    val motion = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(if (motion) 90 else 0), label = "press")
    // Salle non révélée : rien ne s'ouvre, la stèle tremble et le téléphone vibre comme pour un refus
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val shake = remember { Animatable(0f) }
    val onRejected = {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
        if (motion) scope.launch { RejectShakeDegrees.forEach { shake.snapTo(it); delay(20.milliseconds) } }
    }

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale; rotationZ = shake.value }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = if (targetable) "Poser la carte sélectionnée ici" else "Voir la salle",
                onClick = { if (room.revealed) onClick() else onRejected() },
                onLongClick = { if (room.revealed) onLongClick() else onRejected() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Corps de la stèle découpé avec dégradé studio épuré
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    shadowElevation = 8.dp.toPx()
                    clip = false
                }
                .clip(shape)
                .background(roomThemeGradient(room.art)),
        ) {
            // Lueur d'ambiance et dégradé subtil
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.35f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f),
                            ),
                        ),
                    ),
            )

            // Informations de la salle au centre, tailles calculées pour tout afficher sans débordement
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = StelaContentSidePadding, vertical = StelaContentVerticalPadding),
                contentAlignment = Alignment.Center,
            ) {
                val title = if (room.revealed) room.name.uppercase() else "SALLE MYSTÈRE"
                val description = if (room.revealed) room.shortEffect.ifEmpty { room.effectText } else "Révélée tour ${room.revealTurn}"
                val fit = rememberStelaTextFit(
                    title = title,
                    description = description,
                    maxWidth = maxWidth,
                    maxHeight = maxHeight,
                    maxTitleSp = if (compact) 14f else 18f,
                )
                // Effet terminé : le texte se grise, après le temps de le lire et de voir l'effet se jouer
                val spentFraction by animateFloatAsState(
                    targetValue = if (room.effectSpent) 1f else 0f,
                    animationSpec = if (motion && room.effectSpent) tween(StelaSpentFadeMillis, StelaSpentDelayMillis) else tween(0),
                    label = "spent",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Titre blanc à contour noir, sans cadre, toujours sur une ligne
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        OutlinedStelaTitle(text = title, sizeSp = fit.titleSp)
                    }

                    Text(
                        text = stelaStatColors(description, spentFraction),
                        color = lerp(Color.White, BattleColors.Flop, spentFraction),
                        style = fit.descriptionStyle,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = StelaTextSidePadding, end = StelaTextSidePadding, top = StelaTextTopPadding),
                    )
                }
            }

            // Encadrement métallique de la stèle
            Box(
                Modifier
                    .matchParentSize()
                    .border(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                BattleColors.CinemaChrome,
                                BattleColors.CinemaSilverDark,
                                BattleColors.CinemaPetrolLight,
                            ),
                        ),
                        shape = shape,
                    ),
            )
        }

        // Médaillon de score supérieur (Adversaire) incrusté au sommet de la stèle
        StelaScoreBadge(
            pv = shown.theirPv,
            atk = shown.theirAtk,
            isMine = false,
            isWinner = room.revealed && shown.lead == RoomLead.THEIRS,
            scoredByAtk = room.scoredByAtk,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .offset(y = (-11).dp),
        )

        // Médaillon de score inférieur (Joueur) incrusté à la base de la stèle
        StelaScoreBadge(
            pv = shown.myPv,
            atk = shown.myAtk,
            isMine = true,
            isWinner = room.revealed && shown.lead == RoomLead.MINE,
            scoredByAtk = room.scoredByAtk,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset(y = 11.dp),
        )
    }
}

/** Montant et sigle d'une statistique : « +1 ATK », « PV ÷2 », « 3 PV ». */
private val StelaStatPattern = Regex("""(?:[+−]?\d+ )?(?:ATK|PV)(?: ÷\d+)?""")

/** Texte de stèle où tout ce qui touche l'ATK est en orange et tout ce qui touche les PV en vert. */
internal fun stelaStatColors(text: String, spentFraction: Float = 0f): AnnotatedString = buildAnnotatedString {
    append(text)
    StelaStatPattern.findAll(text).forEach { match ->
        val color = if ("ATK" in match.value) BattleColors.Atk else BattleColors.StatBonus
        addStyle(SpanStyle(color = lerp(color, BattleColors.Flop, spentFraction)), match.range.first, match.range.last + 1)
    }
}

/** Tailles (en sp) retenues pour le titre et la description de la stèle. */
private class StelaTextFit(val titleSp: Float, val descriptionStyle: TextStyle)

private const val MinStelaSp = 5.5f
private const val ComfortStelaSp = 11f
private const val MaxDescriptionSp = 13f
private const val StelaSpentDelayMillis = 1500
private const val StelaSpentFadeMillis = 500
private val StelaOutlineWidth = 3.dp
/** Marges du contenu de la stèle : titre et description restent à distance du bord et des médaillons. */
private val StelaContentSidePadding = 10.dp
private val StelaContentVerticalPadding = 20.dp
private val StelaTextSidePadding = 6.dp
private val StelaTextTopPadding = 6.dp

private fun stelaTitleStyle(sizeSp: Float) = TextStyle(
    fontSize = sizeSp.sp,
    // Sans cela le titre hérite de la hauteur de ligne du thème (24 sp) et prend la place de la description
    lineHeight = (sizeSp * 1.2f).sp,
    fontWeight = FontWeight.Black,
    letterSpacing = 0.8.sp,
    textAlign = TextAlign.Center,
)

/** Style de la description, le même pour la mesure et pour l'affichage : sinon le texte est tronqué. */
private fun stelaDescriptionStyle(base: TextStyle, sizeSp: Float) = base.merge(
    TextStyle(
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp * 1.2f).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
        textAlign = TextAlign.Center,
    ),
)

/**
 * Choisit les tailles pour que tout tienne dans la stèle : le titre tient sur une ligne, la description sur 3 au plus.
 * La description rétrécit d'abord ; sous [ComfortStelaSp], c'est le titre qui cède de la place.
 */
@Composable
private fun rememberStelaTextFit(
    title: String,
    description: String,
    maxWidth: Dp,
    maxHeight: Dp,
    maxTitleSp: Float,
): StelaTextFit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseStyle = LocalTextStyle.current
    return remember(measurer, density, baseStyle, title, description, maxWidth, maxHeight, maxTitleSp) {
        with(density) {
            fun measureTitle(sp: Float) = measurer.measure(
                text = title,
                style = baseStyle.merge(stelaTitleStyle(sp)),
                softWrap = false,
                maxLines = 1,
                constraints = Constraints(maxWidth = (maxWidth - StelaOutlineWidth).roundToPx()),
            )
            val descriptionWidth = (maxWidth - StelaTextSidePadding * 2).coerceAtLeast(0.dp).roundToPx()
            fun fits(sp: Float, titleHeightPx: Int): Boolean {
                val height = (maxHeight - titleHeightPx.toDp() - StelaTextTopPadding).coerceAtLeast(0.dp).roundToPx()
                val result = measurer.measure(
                    text = description,
                    style = stelaDescriptionStyle(baseStyle, sp),
                    maxLines = 3,
                    constraints = Constraints(maxWidth = descriptionWidth, maxHeight = height),
                )
                // hasVisualOverflow couvre aussi la troncature par maxLines ("...") que les drapeaux de taille ne signalent pas
                return !result.didOverflowWidth && !result.didOverflowHeight && !result.hasVisualOverflow
            }

            var titleSp = maxTitleSp
            while (measureTitle(titleSp).didOverflowWidth && titleSp > MinStelaSp) titleSp -= 0.5f
            var descriptionSp = MaxDescriptionSp
            while (true) {
                if (fits(descriptionSp, measureTitle(titleSp).size.height)) break
                when {
                    descriptionSp > ComfortStelaSp -> descriptionSp -= 0.5f
                    titleSp > ComfortStelaSp -> titleSp -= 0.5f
                    descriptionSp > MinStelaSp -> descriptionSp -= 0.5f
                    else -> break
                }
            }
            StelaTextFit(titleSp, stelaDescriptionStyle(baseStyle, descriptionSp))
        }
    }
}

/** Titre doré à contour noir, sur une seule ligne, lisible sur toutes les couleurs de salle. */
@Composable
private fun OutlinedStelaTitle(text: String, sizeSp: Float, modifier: Modifier = Modifier) {
    val style = stelaTitleStyle(sizeSp)
    val outlineWidth = with(LocalDensity.current) { StelaOutlineWidth.toPx() }
    Box(modifier) {
        Text(
            text = text,
            style = style.copy(drawStyle = Stroke(width = outlineWidth, join = StrokeJoin.Round)),
            color = Color.Black,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = text,
            style = style,
            color = BattleColors.Gold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Médaillon 3D incrusté au bord de la stèle :
 * Affiche la vie (grand chiffre central) et l'attaque dans un écusson métallique biseauté.
 */
@Composable
private fun StelaScoreBadge(
    pv: Int,
    atk: Int,
    isMine: Boolean,
    isWinner: Boolean,
    modifier: Modifier = Modifier,
    scoredByAtk: Boolean = false,
) {
    // Le chiffre qui décide la salle (PV, ou ATK en Box-office), pour le camp qui mène, grossit puis revient à sa taille normale
    val motion = rememberMotionEnabled()
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(isWinner) {
        if (isWinner && motion) {
            pulse.animateTo(1.3f, tween(180))
            pulse.animateTo(1f, tween(260))
        }
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Mêmes HexBadge ATK et PV que sur les cartes, en plus grand : PV aux bords gauche, ATK au bord droit
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatBadge(
                kind = StatKind.PV,
                value = pv,
                size = 30.dp,
                textColor = if (isWinner && !scoredByAtk) BattleColors.Gold else Color.White,
                modifier = Modifier.graphicsLayer {
                    scaleX = if (scoredByAtk) 1f else pulse.value
                    scaleY = if (scoredByAtk) 1f else pulse.value
                },
            )
            StatBadge(
                kind = StatKind.ATK,
                value = atk,
                size = 30.dp,
                textColor = if (isWinner && scoredByAtk) BattleColors.Gold else Color.White,
                modifier = Modifier.graphicsLayer {
                    scaleX = if (scoredByAtk) pulse.value else 1f
                    scaleY = if (scoredByAtk) pulse.value else 1f
                },
            )
        }
    }
}
