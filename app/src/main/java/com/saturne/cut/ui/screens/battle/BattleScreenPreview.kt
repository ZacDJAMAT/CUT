package com.saturne.cut.ui.screens.battle

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealCardCatalog
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.CardDetailContent
import com.saturne.cut.ui.components.battle.RoomAttack

/*
 * Aperçus d'écran entier (360 x 800 dp, thème sombre). Les états sont fabriqués avec le vrai mapper et de vraies cartes ;
 * les affiches sont remplacées par l'image de remplacement dans les aperçus (PosterImage ne charge rien en mode inspection).
 */

private val cfg = RealBattleConfig.WITH_ROOMS
private fun film(id: String, i: Int, damage: Int = 0, flopped: Boolean = false) = SeatedCard(CardInstance(i, RealCardCatalog.card(id)), damage, flopped)
private fun hand(vararg ids: Pair<Int, String>) = ids.map { (i, id) -> CardInstance(i, RealCardCatalog.card(id)) }
private fun room(i: Int, e: RoomEffect, a: List<SeatedCard> = emptyList(), b: List<SeatedCard> = emptyList(), revealed: Boolean = true) = RoomState(i, e, revealed, a, b)

private fun decorate(ui: BattleTestUiState) = ui.copy(
    seed = 42, decks = RealDecks.all.map { DeckOption(it.id, it.name) },
    playerDeckId = "palier-1", opponentDeckId = "courbe-complete", playerName = "Palier 1", opponentName = "Courbe complète",
)

private fun battle(
    turn: Int, rooms: List<RoomState>, hand: List<CardInstance>, energy: Int = turn,
    plan: TurnPlan = TurnPlan.EMPTY, selected: Int? = null, outcome: GameOutcome? = null,
): BattleTestUiState {
    val state = BattleState(
        turn, if (outcome == null) TurnPhase.PLANNING else TurnPhase.FINISHED,
        PlayerState(emptyList(), hand, energy), PlayerState(emptyList(), emptyList(), energy), rooms, outcome,
    )
    return decorate(toUiState(state, plan, cfg, listOf("Tour $turn"), selected))
}

/** Début de partie, Acte I : vraie pioche de départ (graine 4), une pose en attente. */
internal fun previewAct1(): BattleTestUiState {
    val started = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, cfg, 4)
    val first = started.state.playerA.hand.first { it.def.cost <= started.state.playerA.energy }
    return decorate(toUiState(started.state, TurnPlan(listOf(PlaceCard(first.instanceId, 0))), cfg, started.log))
}

/** Tour 4 : une blessée, un flop de chaque côté, Drive-in, une personne avec lien de casting. Une carte est sélectionnée. */
internal fun previewCombat(): BattleTestUiState = battle(
    turn = 4,
    rooms = listOf(
        room(0, RoomEffect.IMAX, a = listOf(film("hulk", 0, damage = 3), film("catwoman", 1, flopped = true, damage = 4), film("ang-lee", 2)),
            b = listOf(film("batman-robin", 12), film("green-lantern", 13, damage = 2))),
        room(1, RoomEffect.ART_HOUSE, a = listOf(film("batman-forever", 3), film("joel-schumacher", 4)), b = listOf(film("suicide-squad", 14, flopped = true, damage = 6))),
        room(2, RoomEffect.DRIVE_IN, a = listOf(film("jurassic-world-fallen-kingdom", 5)), b = listOf(film("spectre", 15))),
    ),
    hand = hand(6 to "halle-berry", 7 to "batman-robin", 8 to "george-clooney", 9 to "hulk"), energy = 4,
    plan = TurnPlan(listOf(PlaceCard(7, 1))), selected = 9,
)

/** Dernier jour : bonus des personnes doublés (×2 lien de casting, ×3 avec le lien et le dernier jour). */
internal fun previewLastDay(): BattleTestUiState = battle(
    turn = 6,
    rooms = listOf(
        room(0, RoomEffect.OPEN_CASTING, a = listOf(film("catwoman", 0), film("halle-berry", 1)), b = listOf(film("hulk", 12, damage = 1))),
        room(1, RoomEffect.ARMORED, a = listOf(film("batman-robin", 2), film("george-clooney", 3), film("joel-schumacher", 4)), b = listOf(film("spectre", 13))),
        room(2, RoomEffect.SILENT_FILM, a = listOf(film("hulk", 5), film("ang-lee", 6)), b = listOf(film("suicide-squad", 14))),
    ),
    hand = hand(7 to "green-lantern", 8 to "batman-forever"), energy = 6,
)

internal fun previewEnd(): BattleTestUiState {
    val caps = RoomCaptures(listOf(Side.A, Side.B, Side.A), 21, 17)
    val ui = battle(
        turn = 6,
        rooms = listOf(
            room(0, RoomEffect.IMAX, a = listOf(film("hulk", 0), film("ang-lee", 1)), b = listOf(film("spectre", 12, damage = 2))),
            room(1, RoomEffect.DRIVE_IN, a = listOf(film("catwoman", 2)), b = listOf(film("suicide-squad", 13))),
            room(2, RoomEffect.ARMORED, a = listOf(film("batman-forever", 3)), b = listOf(film("green-lantern", 14, damage = 4))),
        ),
        hand = emptyList(), outcome = GameOutcome.Win(Side.A, caps),
    )
    return ui.copy(endGameVisible = true)
}

@Composable
private fun Screen(ui: BattleTestUiState, tutorial: TutorialMode = TutorialMode.NONE, debugTools: Boolean = false) =
    BattleContent(ui, BattleActions(), tutorial = tutorial, onTutorialOpen = {}, onTutorialClose = {}, debugTools = debugTools)

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : début Acte I")
@Composable private fun Act1Preview() = Screen(previewAct1())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : combat tour 4 (flop, blessée)")
@Composable private fun CombatPreview() = Screen(previewCombat())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, fontScale = 1.3f, name = "Écran : combat police x1,3")
@Composable private fun CombatBigFontPreview() = Screen(previewCombat())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : dernier jour")
@Composable private fun LastDayPreview() = Screen(previewLastDay())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : salles en combat (main bloquée)")
@Composable private fun CombatRunningPreview() = Screen(
    previewCombat().copy(isResolving = true, combat = CombatUi(4, 12, CombatSequenceBuilder.ATTACK_MILLIS, focusRoom = 1, attack = RoomAttack.THEIRS)),
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : salle 1, nous attaquons")
@Composable private fun CombatMineAttackPreview() = Screen(
    previewCombat().copy(isResolving = true, combat = CombatUi(2, 12, CombatSequenceBuilder.ATTACK_MILLIS, focusRoom = 0, attack = RoomAttack.MINE)),
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : fin de partie")
@Composable private fun EndPreview() = Screen(previewEnd())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : tutoriel")
@Composable private fun TutorialPreview() = Screen(previewAct1(), tutorial = TutorialMode.INTRO)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : erreur de pose")
@Composable private fun ErrorPreview() = Screen(previewAct1().copy(errorText = "Salle pleine"))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 640, uiMode = NIGHT, name = "Écran : combat TIGHT 360×640")
@Composable private fun TightPreview() = Screen(previewCombat())

/** Hauteur utile minimale prise en charge (360×640 moins les barres système) : tout doit tenir, avec le bandeau d'erreur. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 568, uiMode = NIGHT, name = "Écran : TIGHT hauteur minimale 568 dp, erreur")
@Composable private fun TightMinPreview() = Screen(previewCombat().copy(errorText = "Salle pleine"))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 900, uiMode = NIGHT, name = "Écran : combat COMFORTABLE 360×900")
@Composable private fun ComfortablePreview() = Screen(previewLastDay())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Annonce : ticket de tour 4/6")
@Composable private fun TurnTicketPreview() = BattleAnnouncementOverlay(BattleAnnouncement.Turn(4, 6))

/** Instants figés du ticket : tenue au centre avec le reflet (0,50), puis déchiré et en chute (0,85). */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Annonce : ticket en descente")
@Composable private fun TurnTicketEnterPreview() = CinemaTicketTurn(4, 6, 3000, initialProgress = 0.12f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 400, uiMode = NIGHT, name = "Annonce : ticket posé, reflet")
@Composable private fun TurnTicketHoldPreview() = CinemaTicketTurn(4, 6, 3000, initialProgress = 0.50f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 400, uiMode = NIGHT, name = "Annonce : ticket déchiré, en chute")
@Composable private fun TurnTicketTearPreview() = CinemaTicketTurn(4, 6, 3000, initialProgress = 0.85f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Annonce : bobine acte II")
@Composable private fun ActReelPreview() = BattleAnnouncementOverlay(BattleAnnouncement.Act("ACTE II", "LES COMBATS", "Les salles s'affrontent chaque tour"))

/** Instants figés de la bobine : pellicule en train de brûler (0,30) et titre révélé (0,80). */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Annonce : bobine en feu")
@Composable private fun ActReelBurningPreview() = FilmReelAct("ACTE II", "LES COMBATS", "Les salles s'affrontent chaque tour", 4500, initialProgress = 0.30f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Annonce : bobine, titre d'acte")
@Composable private fun ActReelTitlePreview() = FilmReelAct("ACTE II", "LES COMBATS", "Les salles s'affrontent chaque tour", 4500, initialProgress = 0.80f)

/** Fiche détaillée d'une carte posée, dernier jour : ATK = base + bonus, multiplicateur détaillé. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : fiche détail")
@Composable
private fun DetailPreview() {
    val rooms = listOf(
        room(0, RoomEffect.IMAX, a = listOf(film("batman-robin", 0, damage = 1), film("george-clooney", 1), film("joel-schumacher", 2))),
        room(1, RoomEffect.NEUTRAL), room(2, RoomEffect.NEUTRAL),
    )
    val state = BattleState(6, TurnPhase.PLANNING, PlayerState(emptyList(), emptyList(), 6), PlayerState(emptyList(), emptyList(), 6), rooms, null)
    Box(Modifier.fillMaxSize().background(BattleColors.Panel)) { CardDetailContent(cardDetail(state, cfg, TurnPlan.EMPTY, 0)!!) }
}

/** Salle mystère : la salle du milieu n'est pas révélée. Toucher la stèle grise fait trembler la stèle et vibrer le téléphone, sans popup. Mode interactif pour toucher. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : salle mystère (appui = secousse)")
@Composable
private fun MysteryRoomPreview() = Screen(
    battle(
        turn = 2,
        rooms = listOf(
            room(0, RoomEffect.IMAX, a = listOf(film("hulk", 0)), b = listOf(film("spectre", 12))),
            room(1, RoomEffect.ART_HOUSE, revealed = false),
            room(2, RoomEffect.DRIVE_IN, revealed = false),
        ),
        hand = hand(6 to "hulk", 7 to "batman-robin", 8 to "halle-berry"),
        energy = 2,
    ),
)

/** Infos d'une salle IMAX : règle, et les films de la main qui gagnent +1 ATK. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 640, uiMode = NIGHT, name = "Infos salle : IMAX, films en main")
@Composable
private fun RoomInfoImaxPreview() = RoomInfoDialog(previewCombat().rooms[0], onClose = {})

/** Infos d'une salle Film Muet : les personnes de la main voient leur bonus coupé. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 640, uiMode = NIGHT, name = "Infos salle : Film Muet, personnes en main")
@Composable
private fun RoomInfoSilentPreview() = RoomInfoDialog(
    battle(
        turn = 4,
        rooms = listOf(room(0, RoomEffect.SILENT_FILM, a = listOf(film("hulk", 0)))),
        hand = hand(6 to "halle-berry", 7 to "george-clooney", 8 to "hulk"),
    ).rooms[0],
    onClose = {},
)
