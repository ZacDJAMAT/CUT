package com.saturne.cut.ui.screens.battle.menu

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.saturne.cut.R
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.deck.OpponentDeckSetting
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.OctagonShape
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.screens.deck.ActiveDeckStatus
import com.saturne.cut.ui.screens.deck.DeckSummary

/**
 * Page « Bataille de salles » : tout le jeu sur une seule page, sans fenêtre à ouvrir pour commencer. Dans l'ordre : le deck avec
 * lequel on joue (les cinq decks, le crayon mène à la page Deck), [friendsSection] (jouer contre un ami, fournie par le hub), le
 * combat « En local » contre l'IA (son niveau se règle dans une feuille « Adversaire » qui lance la partie) et « En ligne »,
 * qui n'ouvre encore rien. Sans deck jouable ([canPlay] faux), « Jouer » ne lance rien : une fenêtre demande de créer un deck
 * valide et mène à la page Deck. [deck] : null le temps du chargement.
 */
@Composable
fun CombatMenuScreen(
    deck: ActiveDeckStatus?,
    decks: List<DeckSummary>,
    onSelectDeck: (Long) -> Unit,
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
    /** Jouer contre un ami (amis, invitations, salon) : posé sous le deck. Null : absent, comme « En ligne » (build sans comptes, tutoriel). */
    friendsSection: (@Composable () -> Unit)? = null,
    /** « Revoir le tutoriel », en bas de page ; null : pas de bouton. */
    onReplayTutorial: (() -> Unit)? = null,
) {
    var noDeckShown by rememberSaveable { mutableStateOf(false) }
    var adversaryOpen by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().then(if (background) Modifier.background(BattleColors.Ink) else Modifier)) {
        if (background) BattleBackdrop(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = PAGE_MARGIN, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (testDeckName == null) DeckBar(deck, decks, onSelectDeck, onEditDeck) else TestDeckTile(testDeckName, onClearTestDeck)
            friendsSection?.invoke()
            ModeCard(
                title = stringResource(R.string.home_local_title), icon = Icons.Filled.SmartToy, tint = LocalTint,
                onClick = { adversaryOpen = true },
                trailing = {
                    Text(stringResource(R.string.home_local_level, level.number), color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = BattleColors.OnDark)
                },
            )
            // Pas encore de combat en ligne : le bouton n'ouvre rien, il est là pour la suite
            if (friendsSection != null) {
                ModeCard(title = stringResource(R.string.home_online_title), icon = Icons.Filled.Public, tint = OnlineTint) {
                    HomeButton(stringResource(R.string.home_online_play), onClick = {})
                }
            }
            if (onTestDecks != null) {
                Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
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
            onReplayTutorial?.let { replay ->
                IconButton(onClick = replay, Modifier.align(Alignment.CenterHorizontally)) {
                    Icon(
                        Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = stringResource(R.string.tuto_replay), tint = BattleColors.OnDarkMuted,
                    )
                }
            }
        }
    }
    if (adversaryOpen) {
        AdversarySheet(
            level, onLevelChange, deckSetting, onDeckSettingChange, preparing, opponentFailed,
            onPlay = { if (canPlay) onPlay() else { adversaryOpen = false; noDeckShown = true } },
            canPlayNow = canPlay || deck != null,
            onDismiss = { adversaryOpen = false },
        )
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

private val PAGE_MARGIN = 14.dp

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

