package com.saturne.cut.ui.screens.battle.endgame

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.PosterImage
import com.saturne.cut.ui.components.battle.board.RoomArt
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.components.battle.board.roomThemeGradient
import com.saturne.cut.ui.screens.battle.EndGameUi
import com.saturne.cut.ui.screens.battle.EndRoomUi
import com.saturne.cut.ui.screens.battle.GameResult
import com.saturne.cut.ui.screens.battle.RoomResult

/** Taille du mot de résultat (« VICTOIRE », « DÉFAITE »), en sp. */
private const val RESULT_WORD_SIZE_SP = 32

/** Montant gagné ou perdu de la mise sous le score : taille du texte (sp) et de l'icône de billet (dp). */
private const val STAKE_TEXT_SIZE_SP = 20
private const val STAKE_ICON_SIZE_DP = 32

/** Espace entre le montant et l'icône du billet. */
private const val STAKE_GAP_DP = 0

/** Durée de l'apparition du panneau, élément après élément. */
private const val PANEL_REVEAL_MILLIS = 1200

/** Part de l'apparition pendant laquelle le panneau glisse depuis la droite ; les éléments suivent une fois posé. */
private const val SLIDE_SHARE = 0.5f

private typealias Reveal = Animatable<Float, AnimationVector1D>

/**
 * Fin de partie : résultat et score sur deux lignes, puis une carte par salle (affiche vedette, PV face à face, tampon),
 * départage éventuel. « Nouvelle partie » est l'action principale, en bas, hors du défilement.
 * Palette du plateau : pétrole, ambre, or pour vos salles, rouge pour celles de l'adversaire.
 */
@Composable
fun EndGamePanel(
    end: EndGameUi,
    onViewBoard: () -> Unit,
    /** Null : pas de bouton « Nouvelle partie » (match en ligne). */
    onNewGame: (() -> Unit)?,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    /** Match en ligne misé : billets gagnés (négatif : perdus, 0 : mise rendue) ; null sans mise. */
    billets: Int? = null,
    /** Le gain n'est pas encore enregistré dans le match (concession du perdant attendue) : il s'annonce « en attente ». */
) {
    val word = when (end.result) {
        GameResult.VICTORY -> "VICTOIRE"
        GameResult.DEFEAT -> "DÉFAITE"
        GameResult.DRAW -> "ÉGALITÉ"
    }
    val tint = when (end.result) {
        GameResult.VICTORY -> BattleColors.Gold
        GameResult.DEFEAT -> BattleColors.Theirs
        GameResult.DRAW -> BattleColors.OnDark
    }
    val motion = rememberMotionEnabled()
    val reveal = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) reveal.animateTo(1f, tween(PANEL_REVEAL_MILLIS, easing = LinearEasing)) else reveal.snapTo(1f)
    }
    val shape = RoundedCornerShape(20.dp)

    // Le fond s'éclaircit pendant que le panneau arrive : il ne surgit plus de nulle part
    BoxWithConstraints(
        modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = 0.78f * endSmooth(0f, 0.3f, reveal.value))) }.windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        // Largeur de l'écran : le panneau part juste au-delà du bord droit, hors de vue
        val slidePx = with(LocalDensity.current) { maxWidth.toPx() }
        Column(
            Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 720.dp)
                .graphicsLayer { translationX = (1f - endEaseOutCubic(reveal.value / SLIDE_SHARE)) * slidePx }
                .clip(shape)
                .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)))
                .border(1.dp, BattleColors.CinemaAmber.copy(alpha = 0.55f), shape)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                word, color = tint, fontSize = RESULT_WORD_SIZE_SP.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = Modifier.reveal(reveal, 0.40f, 0.55f, rise = 8f).semantics { heading(); liveRegion = LiveRegionMode.Assertive },
            )
            // Forfait : pas de score, les salles n'ont pas été départagées
            if (end.forfeitText == null) Text(
                "${end.roomsMine} – ${end.roomsTheirs}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = Modifier.reveal(reveal, 0.46f, 0.61f, rise = 8f),
            )
            billets?.let { StakeResult(it, Modifier.reveal(reveal, 0.50f, 0.65f, rise = 8f)) }
            end.tiebreakText?.let {
                Text(
                    it, color = BattleColors.Gold, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).reveal(reveal, 0.52f, 0.67f),
                )
            }
            Column(Modifier.weight(1f, fill = false).padding(top = 14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                end.rooms.forEachIndexed { i, room -> RoomResultCard(room, reveal, from = 0.50f + i * 0.12f) }
            }
            if (onNewGame != null) SlantedButton(
                "NOUVELLE PARTIE", onClick = onNewGame, variant = SlantedVariant.ACTION, leaning = false,
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(top = 18.dp).reveal(reveal, 0.74f, 0.92f, rise = 8f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                OutlinedButton(onClick = onViewBoard, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Voir le plateau", fontSize = 14.sp, color = BattleColors.CinemaChrome, textAlign = TextAlign.Center)
                }
                // Sortie du mode combat : retour au menu Combat (la barre de navigation revient)
                TextButton(onClick = onMenu, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Retour au menu", fontSize = 14.sp, color = BattleColors.CinemaSilver, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Gain ou perte de la mise, sous le score : or pour un gain, rouge pour une perte, neutre pour une mise rendue. */
@Composable
private fun StakeResult(billets: Int, modifier: Modifier = Modifier) {
    val (text, description) = when {
        billets > 0 -> stringResource(R.string.stake_end_won, billets) to stringResource(R.string.stake_end_won_description, billets)
        billets < 0 -> stringResource(R.string.stake_end_lost, -billets) to stringResource(R.string.stake_end_lost_description, -billets)
        else -> stringResource(R.string.stake_end_refunded).let { it to it }
    }
    val tint = when {
        billets > 0 -> BattleColors.Gold
        billets < 0 -> BattleColors.Theirs
        else -> BattleColors.OnDark
    }
    Column(
        // Annoncé dès qu'il paraît (puis quand il est confirmé) : le gain ou la perte de la mise est le résultat qui compte
        modifier.padding(top = 4.dp).semantics(mergeDescendants = true) {
            contentDescription = description
            liveRegion = LiveRegionMode.Polite
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(STAKE_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = tint, fontSize = STAKE_TEXT_SIZE_SP.sp, fontWeight = FontWeight.Black)
            Icon(painterResource(R.drawable.ic_currency_billet), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(STAKE_ICON_SIZE_DP.dp))
        }
    }
}

/** Apparition : fondu et légère montée, entre [from] et [to] de la progression du panneau. */
private fun Modifier.reveal(reveal: Reveal, from: Float, to: Float = from + 0.2f, rise: Float = 18f): Modifier = graphicsLayer {
    val t = endSmooth(from, to, reveal.value)
    alpha = t
    translationY = (1f - t) * rise * density
}

/** Carte d'une salle : affiche vedette, nom, PV face à face en barre, tampon GAGNÉE / PERDUE / NULLE qui s'écrase. */
@Composable
private fun RoomResultCard(room: EndRoomUi, reveal: Reveal, from: Float) {
    val (label, stamp) = when (room.result) {
        RoomResult.MINE -> "À vous" to "GAGNÉE"
        RoomResult.THEIRS -> "À l'adversaire" to "PERDUE"
        RoomResult.TIED -> "Égalité : personne" to "NULLE"
    }
    val tint = when (room.result) {
        RoomResult.MINE -> BattleColors.Gold
        RoomResult.THEIRS -> BattleColors.Theirs
        RoomResult.TIED -> BattleColors.CinemaSilverDark
    }
    val unit = if (room.scoredByAtk) "ATK" else "PV"
    val mine = if (room.scoredByAtk) room.myAtk else room.myPv
    val theirs = if (room.scoredByAtk) room.theirAtk else room.theirPv
    val description = "Salle ${room.index + 1}, ${room.name} : $label. Vous $mine $unit. Adversaire $theirs $unit."
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().reveal(reveal, from, from + 0.20f, rise = 24f)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.22f), BattleColors.CinemaPetrol.copy(alpha = 0.85f))))
            .border(1.dp, tint.copy(alpha = 0.45f), shape)
            .padding(8.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        StarPoster(room)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Salle ${room.index + 1} · ${room.name}", color = BattleColors.CinemaChrome, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PvDuel(mine, theirs)
        }
        Stamp(stamp, tint, reveal, from + 0.12f)
    }
}

/** Affiche vedette de la salle, bordée de la couleur de son camp ; à défaut de film vivant, le décor de la salle. */
@Composable
private fun StarPoster(room: EndRoomUi) {
    val star = room.star
    val shape = RoundedCornerShape(6.dp)
    val border = if (room.starIsMine) BattleColors.Mine else BattleColors.Theirs
    if (star != null) {
        PosterImage(
            posterPath = star.posterPath, title = star.title, rarity = star.rarity, kind = star.kind,
            displayWidth = 46.dp, displayHeight = 66.dp, tmdbSize = TmdbImageSize.W342,
            modifier = Modifier.size(width = 46.dp, height = 66.dp).clip(shape).border(1.5.dp, border, shape),
        )
    } else {
        Box(Modifier.size(width = 46.dp, height = 66.dp).clip(shape).background(roomThemeGradient(room.art)).border(1.5.dp, BattleColors.CinemaSilverDark, shape))
    }
}

/** Barre de score face à face (PV, ou ATK en Box-office) : vos PV à gauche en bleu, ceux de l'adversaire à droite en rouge. */
@Composable
private fun PvDuel(mine: Int, theirs: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$mine", color = BattleColors.Mine, fontSize = 14.sp, fontWeight = FontWeight.Black)
        Row(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))) {
            Box(Modifier.weight(mine.coerceAtLeast(0) + 0.05f).fillMaxHeight().background(BattleColors.Mine))
            Box(Modifier.width(2.dp).fillMaxHeight().background(BattleColors.CinemaPetrol))
            Box(Modifier.weight(theirs.coerceAtLeast(0) + 0.05f).fillMaxHeight().background(BattleColors.Theirs))
        }
        Text("$theirs", color = BattleColors.Theirs, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}

/** Tampon encreur : arrive grand et transparent, s'écrase à sa taille, légèrement penché. */
@Composable
private fun Stamp(text: String, tint: Color, reveal: Reveal, from: Float) {
    Text(
        text, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp,
        modifier = Modifier
            .graphicsLayer {
                val t = endSmooth(from, from + 0.10f, reveal.value)
                val s = 2.2f - 1.2f * t
                scaleX = s
                scaleY = s
                alpha = t
                rotationZ = -9f
            }
            .border(2.dp, tint, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

internal fun sampleEndGame(result: GameResult = GameResult.VICTORY): EndGameUi {
    fun star(title: String, pv: Int, rarity: CardRarity) =
        CardFaceUi(id = title, title = title, posterPath = null, cost = 3, kind = CardKind.MOVIE, rarity = rarity, atk = 4, pv = pv, pvMax = pv)
    return EndGameUi(
        result = result, roomsMine = 2, roomsTheirs = 1,
        rooms = listOf(
            EndRoomUi(0, "IMAX", RoomArt.IMAX, RoomResult.MINE, 9, 4, 12, 7, star("Inception", 9, CardRarity.EPIC)),
            EndRoomUi(1, "Drive-in", RoomArt.DRIVE_IN, RoomResult.THEIRS, 4, 6, 3, 5, star("Le Parrain", 6, CardRarity.LEGENDARY), starIsMine = false),
            EndRoomUi(2, "Casting Ouvert", RoomArt.OPEN_CASTING, RoomResult.MINE, 8, 7, 6, 6, star("Interstellar", 8, CardRarity.RARE)),
        ),
        totalPvMine = 21, totalPvTheirs = 17, decidedByPv = false,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Fin de partie victoire")
@Composable
private fun EndGameVictoryPreview() = EndGamePanel(sampleEndGame(), {}, {}, {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, fontScale = 1.3f, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Fin de partie départage x1,3")
@Composable
private fun EndGameTiebreakPreview() = EndGamePanel(
    sampleEndGame(GameResult.DEFEAT).copy(
        roomsMine = 1, roomsTheirs = 1, decidedByPv = true, totalPvMine = 14, totalPvTheirs = 17,
        rooms = sampleEndGame().rooms.mapIndexed { i, r -> if (i == 2) r.copy(result = RoomResult.TIED, star = null) else r },
    ),
    {}, {}, {},
)
