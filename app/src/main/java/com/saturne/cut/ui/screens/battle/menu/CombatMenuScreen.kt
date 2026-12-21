package com.saturne.cut.ui.screens.battle.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.online.ClapStakes
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.deck.OpponentDeckSetting
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.screens.deck.ActiveDeckStatus
import com.saturne.cut.ui.screens.deck.DeckSummary

/**
 * Page « Bataille de salles » : tout le jeu sur une seule page, sans fenêtre à ouvrir pour commencer. Dans l'ordre : le deck avec
 * lequel on joue (les cinq decks, le crayon mène à la page Deck), [friendsSection] (jouer contre un ami, fournie par le hub), le
 * combat « En local » contre l'IA (son niveau se règle dans une feuille « Adversaire » qui lance la partie) et « En ligne »,
 * qui lance la recherche d'un adversaire. Sans deck jouable ([canPlay] faux), « Jouer » ne lance rien : une fenêtre demande de créer un deck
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
    friendsSection: (@Composable (onDeckMissing: () -> Unit) -> Unit)? = null,
    /** « Jouer » en ligne : recherche d'un adversaire (fournie par le hub). */
    onPlayOnline: () -> Unit = {},
    /** « Revoir le tutoriel », en haut à droite ; null : pas de bouton. */
    onReplayTutorial: (() -> Unit)? = null,
) {
    var noDeckShown by rememberSaveable { mutableStateOf(false) }
    var adversaryOpen by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().then(if (background) Modifier.background(BattleColors.Ink) else Modifier)) {
        if (background) BattleBackdrop(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = PAGE_MARGIN, end = PAGE_MARGIN, top = 2.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Les icônes restent collées au deck : un petit coin, sans l'écart des blocs de la page
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MenuActions(onReplayTutorial, onTestDecks, onTestRooms)
                if (testDeckName == null) DeckBar(deck, decks, onSelectDeck, onEditDeck) else TestDeckTile(testDeckName, onClearTestDeck)
            }
            friendsSection?.invoke { noDeckShown = true }
            ModeCard(
                title = stringResource(R.string.home_local_title), icon = Icons.Filled.SmartToy, tint = LocalTint,
                onClick = { adversaryOpen = true },
                trailing = {
                    Text(stringResource(R.string.home_local_level, level.number), color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = BattleColors.OnDark)
                },
            )
            // Sans deck jouable, la fenêtre « Aucun deck valide » s'ouvre à la place de la recherche
            if (friendsSection != null) {
                // La recherche d'adversaire engage une mise : son coût se lit avant de lancer
                val stakeDescription = stringResource(R.string.home_online_stake_description, ClapStakes.BASE)
                ModeCard(title = stringResource(R.string.home_online_title), icon = Icons.Filled.Public, tint = OnlineTint) {
                    // La mise, au-dessus du bouton qu'elle engage
                    Row(
                        Modifier.clearAndSetSemantics { contentDescription = stakeDescription },
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_currency_billet), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(20.dp))
                        Text(stringResource(R.string.home_online_stake, ClapStakes.BASE), color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    HomeButton(stringResource(R.string.home_online_play), onClick = { if (canPlay) onPlayOnline() else noDeckShown = true })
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
        NoDeckDialog(
            deck, onEditDeck = { noDeckShown = false; onEditDeck() }, onDismiss = { noDeckShown = false },
            onTestDecks = onTestDecks?.let { open -> { noDeckShown = false; open() } },
        )
    }
}

private val PAGE_MARGIN = 14.dp
private val ACTION_SIZE = 32.dp

/** En haut à droite : « ? » relance le tutoriel ; l'engrenage ouvre les outils de développement (absent d'une version publiée). */
@Composable
private fun MenuActions(onReplayTutorial: (() -> Unit)?, onTestDecks: (() -> Unit)?, onTestRooms: (() -> Unit)?) {
    if (onReplayTutorial == null && onTestDecks == null && onTestRooms == null) return
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        onReplayTutorial?.let { replay ->
            IconButton(onClick = replay, Modifier.size(ACTION_SIZE)) {
                Icon(
                    Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = stringResource(R.string.tuto_replay), tint = BattleColors.OnDarkMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (onTestDecks != null || onTestRooms != null) {
            Box {
                IconButton(onClick = { open = true }, Modifier.size(ACTION_SIZE)) {
                    Icon(Icons.Filled.Settings, contentDescription = "Outils de test", tint = BattleColors.OnDarkMuted, modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    onTestDecks?.let { show -> DropdownMenuItem(text = { Text("Decks de test") }, onClick = { open = false; show() }) }
                    onTestRooms?.let { show -> DropdownMenuItem(text = { Text("Salles de test") }, onClick = { open = false; show() }) }
                }
            }
        }
    }
}

/** Fenêtre affichée quand on veut jouer sans deck valide : ce qui manque, et le chemin vers la page Deck. */
@Composable
private fun NoDeckDialog(deck: ActiveDeckStatus?, onEditDeck: () -> Unit, onDismiss: () -> Unit, onTestDecks: (() -> Unit)? = null) {
    SheetDialog(
        title = "Aucun deck valide", confirmLabel = "Créer mon deck", onConfirm = onEditDeck, onDismiss = onDismiss, busy = false,
    ) {
        SheetBody(
            "Pour jouer, crée un deck valide de ${DeckStructure.SIZE} cartes" +
                (deck?.let { " : le deck ${it.number} en compte ${it.filled}." } ?: "."),
            fontSize = 15.sp, align = TextAlign.Start, modifier = Modifier.fillMaxWidth(),
        )
        if (onTestDecks != null) SheetLinkButton("Jouer avec un deck de test", onTestDecks, Modifier.offset(x = (-12).dp), color = BattleColors.Gold)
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

