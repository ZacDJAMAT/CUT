package com.saturne.cut.domain.tutorial

import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.tutorial.TutorialCondition.DayOpen
import com.saturne.cut.domain.tutorial.TutorialFocus.Placement
import com.saturne.cut.domain.tutorial.TutorialFocus.Room
import com.saturne.cut.domain.tutorial.TutorialLine as L
import com.saturne.cut.domain.tutorial.TutorialMatch as M
import com.saturne.cut.domain.tutorial.TutorialStep.Await
import com.saturne.cut.domain.tutorial.TutorialStep.Do
import com.saturne.cut.domain.tutorial.TutorialStep.HoldFrame
import com.saturne.cut.domain.tutorial.TutorialStep.Narrate
import com.saturne.cut.domain.tutorial.TutorialSceneTitle as T

/**
 * Les 22 scènes du tutoriel, déclaratives : les packs de bienvenue (1 à 3), la partie scriptée (4 à 19), le deck (20 à
 * 22). Les poses suivent [TutorialMatch.placements] jour par jour (vérifié par
 * `TutorialScriptTest`) : changer l'un oblige à changer l'autre et à relancer la recherche de graine.
 */
object TutorialScript {
    private fun place(line: L, card: Int, room: Int) = Do(line, Placement(card, room), TutorialAction.Place(card, room))
    private fun endTurn(line: L) = Do(line, TutorialFocus.EndTurn, TutorialAction.EndTurn)

    /** Attente muette de l'ouverture du jour [day] (annonce passée, plateau rendu). */
    private fun dayOpen(day: Int) = Await(null, TutorialFocus.None, DayOpen(day))

    private fun match(number: Int, title: T, vararg steps: TutorialStep) = TutorialScene(number, title, TutorialPart.MATCH, steps.toList())
    private fun tour(number: Int, title: T, vararg steps: TutorialStep) = TutorialScene(number, title, TutorialPart.TOUR, steps.toList())

    private fun tap(line: L, target: TutorialTarget, condition: TutorialCondition) =
        Await(line, TutorialFocus.Target(target), condition)

    /**
     * Partie 0 : l'onglet Boosters et les packs de bienvenue, puis l'onglet Combat. Pendant l'ouverture des packs, le
     * dictaphone se tait (rien ne s'ajoute à l'écran du pack) ; seule la barre de navigation reste verrouillée. Un ancien
     * joueur qui a déjà tous ses packs passe l'accueil et l'ouverture.
     */
    private val packScenes: List<TutorialScene> = listOf(
        TutorialScene(
            1, T.OPENING, TutorialPart.PACKS,
            steps = listOf(
                Narrate(L.WELCOME_APP, TutorialFocus.None),
                tap(L.GO_TO_BOOSTERS, TutorialTarget.BOOSTERS_TAB, TutorialCondition.TabOpened(ShellTab.BOOSTERS)),
                // Dit avant l'ouverture, jamais pendant
                Narrate(L.TAP_THE_PACK, TutorialFocus.Target(TutorialTarget.SEALED_PACK)),
            ),
            skipWhen = TutorialCondition.StarterPacksOpened(StarterPacks.COUNT),
        ),
        TutorialScene(
            2, T.FIRST_PACKS, TutorialPart.PACKS,
            steps = listOf(Await(null, TutorialFocus.FreeContent, TutorialCondition.StarterPacksOpened(StarterPacks.COUNT))),
        ),
        TutorialScene(
            3, T.TO_THE_SET, TutorialPart.PACKS,
            steps = listOf(
                Narrate(L.PACKS_DONE, TutorialFocus.None),
                tap(L.GO_TO_COMBAT, TutorialTarget.COMBAT_TAB, TutorialCondition.TabOpened(ShellTab.COMBAT)),
            ),
        ),
    )

    private val matchScenes: List<TutorialScene> = listOf(
        match(4, T.ROLLING, dayOpen(1), Narrate(L.WELCOME, TutorialFocus.None), Narrate(L.GOAL, TutorialFocus.Rooms)),
        match(5, T.ROOMS, Narrate(L.ROOMS_SEATS, TutorialFocus.Rooms), Narrate(L.ROOM_IMAX, Room(M.ROOM_IMAX))),
        match(
            6, T.ACTS,
            Narrate(L.ACT_ONE, TutorialFocus.TopBar), Narrate(L.ACT_TWO, TutorialFocus.TopBar), Narrate(L.ACT_THREE, TutorialFocus.TopBar),
        ),
        match(7, T.ENERGY, Narrate(L.ENERGY, TutorialFocus.Energy), Narrate(L.HAND_COST_DRAW, TutorialFocus.Hand)),
        match(8, T.FIRST_TAKE, place(L.PLACE_BATMAN_ROBIN, M.BATMAN_ROBIN, M.ROOM_IMAX), endTurn(L.END_TURN_SECRET)),
        match(9, T.REVEAL, dayOpen(2), Narrate(L.REVEAL_NO_COMBAT, TutorialFocus.Rooms)),
        match(
            10, T.MYTHIC,
            Narrate(L.ROOM_RETROSPECTIVE, Room(M.ROOM_RETROSPECTIVE)),
            Narrate(L.MYTHIC_RARITY, TutorialFocus.Hand),
            place(L.PLACE_LUMIERE_HIDDEN_ROOM, M.LUMIERE, M.ROOM_BIG_SCREEN),
            endTurn(L.END_TURN_DAY_TWO),
        ),
        match(
            11, T.PROJECTION,
            HoldFrame(L.MYTHIC_TOUCH, TutorialFocus.WholeScreen, day = 2, match = FrameMatch(mythicIntro = true), byTouch = true),
            dayOpen(3),
            Narrate(L.RECETTE_DU_JOUR, Room(M.ROOM_BIG_SCREEN)),
        ),
        match(12, T.ACT_TWO, Narrate(L.ENERGY_BONUS, TutorialFocus.Energy), Narrate(L.ROOM_BIG_SCREEN, Room(M.ROOM_BIG_SCREEN))),
        match(13, T.SAGA, place(L.PLACE_BATMAN_FOREVER, M.BATMAN_FOREVER, M.ROOM_IMAX), Narrate(L.SAGA_BONUS, Room(M.ROOM_IMAX))),
        match(
            14, T.CASTING,
            place(L.PLACE_SCHUMACHER, M.SCHUMACHER, M.ROOM_IMAX),
            Narrate(L.CASTING_BONUS, Room(M.ROOM_IMAX)),
            Narrate(L.CASTING_LINK, Room(M.ROOM_IMAX)),
            place(L.PLACE_INDEPENDENCE_DAY, M.INDEPENDENCE_DAY, M.ROOM_RETROSPECTIVE),
            endTurn(L.END_TURN_FIGHT),
        ),
        match(
            15, T.COMBAT,
            HoldFrame(L.COMBAT_ROOM_BY_ROOM, Room(M.ROOM_IMAX), day = 3, match = FrameMatch(room = M.ROOM_IMAX)),
            HoldFrame(L.COMBAT_DAMAGE_SPLIT, Room(M.ROOM_IMAX), day = 3, match = FrameMatch(room = M.ROOM_IMAX, attack = FrameAttack.MINE)),
            dayOpen(4),
            // Lumière est tombée au combat du jour 3 dans le Grand Écran : elle montre le flop qui garde son siège
            Narrate(L.FLOP_KEEPS_SEAT, Room(M.ROOM_BIG_SCREEN)),
        ),
        match(
            16, T.DAY_FOUR,
            place(L.PLACE_CLOONEY, M.CLOONEY, M.ROOM_IMAX),
            Narrate(L.ACTOR_FULL_ROOM, Room(M.ROOM_IMAX)),
            endTurn(L.END_TURN_DAY_FOUR),
        ),
        match(
            17, T.DAY_FIVE,
            dayOpen(5),
            place(L.PLACE_EMMERICH, M.EMMERICH, M.ROOM_RETROSPECTIVE),
            place(L.PLACE_RESURGENCE, M.INDEPENDENCE_DAY_RESURGENCE, M.ROOM_RETROSPECTIVE),
            Narrate(L.RETROSPECTIVE_SAGA, Room(M.ROOM_RETROSPECTIVE)),
            endTurn(L.END_TURN_DAY_FIVE),
        ),
        match(
            18, T.LAST_DAY,
            dayOpen(6),
            Narrate(L.LAST_DAY, TutorialFocus.TopBar),
            place(L.PLACE_CASINO, M.CASINO, M.ROOM_BIG_SCREEN),
            endTurn(L.END_TURN_LAST),
        ),
        match(
            19, T.CUT,
            Await(null, TutorialFocus.None, TutorialCondition.EndGame),
            Narrate(L.CAPTURE, TutorialFocus.None),
            Narrate(L.TIEBREAK, TutorialFocus.None),
        ),
    )

    private val tourScenes: List<TutorialScene> = listOf(
        tour(
            20, T.SCOUTING_DECK,
            tap(L.TOUR_OPEN_DECK, TutorialTarget.CINECLAP_DECK_TAB, TutorialCondition.PageOpened(CineClapPage.DECK)),
            Narrate(L.DECK_SLOTS, TutorialFocus.Target(TutorialTarget.DECK_SLOTS)),
            Narrate(L.DECK_COST_CAP, TutorialFocus.Target(TutorialTarget.DECK_SLOTS)),
            Narrate(L.DECK_ONE_MYTHIC, TutorialFocus.Target(TutorialTarget.DECK_SLOTS)),
        ),
        TutorialScene(
            21, T.DECK_CASTING, TutorialPart.TOUR,
            // Toute la partie 2 reste sur la page DECK : le tutoriel ne quitte jamais l'onglet CinéClap. Deck déjà prêt :
            // l'attente est satisfaite d'emblée ; collection insuffisante : DECK AUTO ne peut rien, l'étape est sautée et la
            // réplique suivante devient DECK_MISSING_CARDS (voir TutorialMachine.lineOf)
            steps = listOf(
                Await(
                    L.DECK_AUTO, TutorialFocus.Target(TutorialTarget.DECK_AUTO), TutorialCondition.DeckReady,
                    skipWhen = TutorialCondition.AutoBuildUnavailable,
                ),
                Narrate(L.DECK_EDIT, TutorialFocus.Target(TutorialTarget.DECK_SLOTS)),
            ),
            // En relance, un deck n'est jamais modifié : DECK AUTO est seulement raconté
            replaySteps = listOf(
                Narrate(L.DECK_AUTO_TOLD, TutorialFocus.Target(TutorialTarget.DECK_AUTO)),
                Narrate(L.DECK_EDIT, TutorialFocus.Target(TutorialTarget.DECK_SLOTS)),
            ),
        ),
        // Une seule fin : la machine dit FINALE_REPLAY si le deck n'est pas prêt (relance ou cartes manquantes), FINALE sinon
        TutorialScene(22, T.WRAP, TutorialPart.TOUR, steps = listOf(Narrate(L.FINALE, TutorialFocus.None))),
    )

    val scenes: List<TutorialScene> = packScenes + matchScenes + tourScenes
}
