package com.saturne.cut.ui.screens.battle.menu

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.saturne.cut.R
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.deck.OpponentDeckSetting
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush
import com.saturne.cut.ui.components.battle.OctagonShape
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.screens.deck.ActiveDeckStatus
import kotlin.math.roundToInt

/**
 * Page « Bataille de salles » : le titre, le deck avec lequel on joue (le deck affiché sur la page Deck) et le bouton de lancement.
 * Sans deck jouable ([canPlay] faux), « Jouer » ne lance rien : une fenêtre demande de créer un deck valide et mène à la page Deck.
 * [deck] : null le temps du chargement.
 */
@Composable
fun CombatMenuScreen(
    deck: ActiveDeckStatus?,
    canPlay: Boolean,
    onPlay: () -> Unit,
    onEditDeck: () -> Unit,
    modifier: Modifier = Modifier,
    background: Boolean = true,
    /** Outil de développement : ouvre « Decks de test ». Null dans une version publiée. */
    onTestDecks: (() -> Unit)? = null,
    /** Nom du deck de test choisi ; il remplace alors le deck du joueur. */
    testDeckName: String? = null,
    onClearTestDeck: () -> Unit = {},
    /** Outil de développement : ouvre « Salles de test ». Null dans une version publiée. */
    onTestRooms: (() -> Unit)? = null,
    level: DifficultyLevel = DifficultyLevel.ONE,
    onLevelChange: (DifficultyLevel) -> Unit = {},
    deckSetting: OpponentDeckSetting = OpponentDeckSetting.EQUAL,
    onDeckSettingChange: (OpponentDeckSetting) -> Unit = {},
    /** Le deck de l'adversaire est en cours de tirage. */
    preparing: Boolean = false,
    /** Le dernier tirage a échoué. */
    opponentFailed: Boolean = false,
    /** Ouvre le salon du combat en ligne ; null : pas de bouton, le menu reste tel quel (build sans comptes, tutoriel). */
    onPlayOnline: (() -> Unit)? = null,
    /** Invitations reçues encore vivantes, en pastille sur « En ligne » ; 0 : pas de pastille, le bouton reste tel quel. */
    onlineBadge: Int = 0,
) {
    var noDeckShown by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().then(if (background) Modifier.background(BattleColors.Ink) else Modifier)) {
        if (background) BattleBackdrop(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text(
                "CINÉCLAP", color = BattleColors.OnDarkMuted, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
            Spacer(Modifier.weight(1f))
            Hero()
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = if (onTestDecks == null) 28.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (testDeckName == null) DeckTile(deck, onEditDeck) else TestDeckTile(testDeckName, onClearTestDeck)
                LevelTile(level, onLevelChange, deckSetting, onDeckSettingChange, enabled = !preparing)
                if (opponentFailed) {
                    Text("Impossible de préparer l'adversaire. Réessaie.", color = BattleColors.PvHurt, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                // Le bouton en ligne partage la ligne de « Jouer » : la colonne n'a pas de hauteur à lui céder
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SlantedButton(
                        if (preparing) "PRÉPARATION…" else "JOUER", onClick = { if (canPlay) onPlay() else noDeckShown = true },
                        variant = SlantedVariant.ACTION, leaning = false, modifier = Modifier.weight(1f).height(76.dp),
                        enabled = !preparing && (canPlay || deck != null), attention = canPlay && !preparing,
                    )
                    if (onPlayOnline != null) PlayOnlineButton(onPlayOnline, enabled = !preparing, Modifier.height(76.dp), badge = onlineBadge)
                }
                if (onTestDecks != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TextButton(onClick = onTestDecks) {
                            Text("Decks de test", color = BattleColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        if (onTestRooms != null) {
                            TextButton(onClick = onTestRooms) {
                                Text("Salles de test", color = BattleColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
    if (noDeckShown) {
        Dialog(onDismissRequest = { noDeckShown = false }) {
            NoDeckContent(
                deck, onEditDeck = { noDeckShown = false; onEditDeck() }, onDismiss = { noDeckShown = false },
                onTestDecks = onTestDecks?.let { open -> { noDeckShown = false; open() } },
            )
        }
    }
}

/** Fenêtre affichée quand on veut jouer sans deck valide : ce qui manque, et le chemin vers la page Deck. */
@Composable
private fun NoDeckContent(deck: ActiveDeckStatus?, onEditDeck: () -> Unit, onDismiss: () -> Unit, onTestDecks: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().widthIn(max = 420.dp).clip(shape).background(BattleColors.Panel)
            .border(2.dp, BattleColors.Gold, shape).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "AUCUN DECK VALIDE", color = BattleColors.Gold, fontSize = 19.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Pour jouer, crée un deck valide de ${DeckStructure.SIZE} cartes" +
                (deck?.let { " : le deck ${it.number} en compte ${it.filled}." } ?: "."),
            color = BattleColors.OnDark, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        SlantedButton("CRÉER MON DECK", onEditDeck, SlantedVariant.ACTION, Modifier.fillMaxWidth().height(52.dp), leaning = false)
        if (onTestDecks != null) {
            TextButton(onClick = onTestDecks) { Text("Jouer avec un deck de test", color = BattleColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
        TextButton(onClick = onDismiss) { Text("Fermer", color = BattleColors.OnDarkMuted, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Le deck de test choisi. Le toucher le retire et revient au deck du joueur. */
@Composable
private fun TestDeckTile(name: String, onClear: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)))
            .border(1.5.dp, BattleColors.Gold, shape)
            .clickable(onClickLabel = "Revenir à mon deck", role = Role.Button, onClick = onClear)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("DECK DE TEST", color = BattleColors.OnDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(name, color = BattleColors.ValidDrop, fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
        Text("RETIRER ✕", color = BattleColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

/**
 * Accès au combat en ligne, sous « Jouer » : un bouton secondaire, cerné d'or, pour ne pas lui disputer l'attention.
 * [badge] : invitations reçues, en pastille au coin (débordant du bouton, comme sur la barre de navigation) ; 0 : aucune.
 */
@Composable
private fun PlayOnlineButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier, badge: Int = 0) {
    Box(modifier) {
        PlayOnlineBody(onClick, enabled, Modifier.fillMaxHeight())
        if (badge > 0) {
            HexBadge(
                if (badge > MAX_BADGE) "$MAX_BADGE+" else "$badge", BattleColors.Danger,
                pluralStringResource(R.plurals.online_invites_badge, badge, badge),
                Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp), size = 24.dp, shape = OctagonShape,
            )
        }
    }
}

/** Pastille au-delà de laquelle le compte s'affiche « 9+ ». */
private const val MAX_BADGE = 9

@Composable
private fun PlayOnlineBody(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val description = stringResource(R.string.online_play_description)
    Box(
        modifier
            .widthIn(min = 96.dp, max = 132.dp)
            .clip(shape)
            .background(BattleColors.Ink.copy(alpha = 0.6f))
            .border(1.5.dp, BattleColors.Gold.copy(alpha = if (enabled) 0.9f else 0.4f), shape)
            .clickable(enabled = enabled, onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.online_play_short), color = BattleColors.Gold.copy(alpha = if (enabled) 1f else 0.5f),
            fontSize = 17.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
        )
    }
}

/** Le titre de la page : trois badges de salle et le nom du mode en lettres d'or. */
@Composable
private fun Hero() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            (1..3).forEach { room ->
                HexBadge(
                    "$room", BattleColors.CinemaPetrolLight, "Salle $room", size = if (room == 2) 52.dp else 42.dp,
                    borderColor = BattleColors.CinemaAmberGlow, shape = OctagonShape,
                )
            }
        }
        Text(
            "BATAILLE\nDE SALLES", textAlign = TextAlign.Center,
            style = TextStyle(brush = MythTitleBrush, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, lineHeight = 42.sp),
            modifier = Modifier.semantics { heading() },
        )
        Text("Trois salles, un deck, un cinéma à conquérir.", color = BattleColors.OnDarkMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/** Choix de l'adversaire : un curseur à crans, du niveau Débutant au niveau Expert. */
@Composable
private fun LevelTile(
    level: DifficultyLevel, onLevelChange: (DifficultyLevel) -> Unit,
    deckSetting: OpponentDeckSetting, onDeckSettingChange: (OpponentDeckSetting) -> Unit, enabled: Boolean,
) {
    val shape = RoundedCornerShape(16.dp)
    val count = DifficultyLevel.entries.size
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)))
            .border(1.5.dp, BattleColors.Gold.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "ADVERSAIRE", color = BattleColors.OnDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp,
                modifier = Modifier.weight(1f),
            )
            Text("NIVEAU ${level.number}", color = BattleColors.Gold, fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
        Slider(
            value = level.number.toFloat(),
            onValueChange = { value -> DifficultyLevel.of(value.roundToInt()).let { if (it != level) onLevelChange(it) } },
            valueRange = 1f..count.toFloat(),
            steps = count - 2,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = BattleColors.Gold, activeTrackColor = BattleColors.Gold, inactiveTrackColor = BattleColors.Ink,
                activeTickColor = BattleColors.Ink, inactiveTickColor = BattleColors.OnDarkMuted,
            ),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "Niveau de l'adversaire"
                stateDescription = "Niveau ${level.number} sur $count"
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Text("Débutant", color = BattleColors.OnDarkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Expert", color = BattleColors.OnDarkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "DECK ADVERSE", color = BattleColors.OnDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp,
            modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
        )
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in OpponentDeckSetting.entries) {
                val selected = option == deckSetting
                val chip = RoundedCornerShape(10.dp)
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(chip)
                        .background(if (selected) BattleColors.Gold else BattleColors.Ink)
                        .border(1.dp, BattleColors.Gold.copy(alpha = if (selected) 1f else 0.5f), chip)
                        .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) { onDeckSettingChange(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        when (option) {
                            OpponentDeckSetting.WEAK -> "Plus faible"
                            OpponentDeckSetting.EQUAL -> "Équivalent"
                            OpponentDeckSetting.STRONG -> "Plus fort"
                        },
                        color = if (selected) Color(0xFF3A2A00) else BattleColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}

/** Le deck de combat : son numéro et son état. La toucher ouvre la page Deck. */
@Composable
private fun DeckTile(deck: ActiveDeckStatus?, onEditDeck: () -> Unit) {
    val ready = deck?.ready == true
    val accent = if (ready) BattleColors.ValidDrop else BattleColors.PvHurt
    val shape = RoundedCornerShape(16.dp)
    val state = when {
        deck == null -> "…"
        ready -> "Prêt à jouer"
        else -> "Incomplet · ${deck.filled}/${DeckStructure.SIZE}"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)))
            .border(1.5.dp, accent.copy(alpha = 0.8f), shape)
            .clickable(onClickLabel = "Modifier le deck", role = Role.Button, onClick = onEditDeck)
            .padding(12.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Deck ${deck?.number ?: ""} : $state" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HexBadge(deck?.number?.toString() ?: "–", BattleColors.Gold, "Deck ${deck?.number ?: ""}", size = 48.dp, textColor = Color(0xFF3A2A00), borderColor = Color.White)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("TON DECK", color = BattleColors.OnDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(state, color = accent, fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
        Text("MODIFIER ›", color = BattleColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 700, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Bataille de salles : deck prêt")
@Composable
private fun CombatMenuReadyPreview() = CombatMenuScreen(ActiveDeckStatus(1, 12, true), canPlay = true, onPlay = {}, onEditDeck = {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 700, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Bataille de salles : deck incomplet")
@Composable
private fun CombatMenuIncompletePreview() = CombatMenuScreen(ActiveDeckStatus(3, 9, false), canPlay = false, onPlay = {}, onEditDeck = {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 700, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Bataille de salles : chargement")
@Composable
private fun CombatMenuLoadingPreview() = CombatMenuScreen(null, canPlay = false, onPlay = {}, onEditDeck = {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 700, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Bataille de salles : jeu en ligne")
@Composable
private fun CombatMenuOnlinePreview() = CombatMenuScreen(ActiveDeckStatus(1, 12, true), canPlay = true, onPlay = {}, onEditDeck = {}, onPlayOnline = {}, onlineBadge = 2)

@Preview(widthDp = 360, name = "Fenêtre : aucun deck valide")
@Composable
private fun NoDeckDialogPreview() = BattlePreviewSurface { NoDeckContent(ActiveDeckStatus(3, 9, false), {}, {}) }
