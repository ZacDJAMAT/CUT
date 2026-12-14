package com.saturne.cut.domain.tutorial

import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.tutorial.TutorialMatch as M
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialMachineTest {
    private val machine = TutorialMachine()

    /** Combat simulé : envoie les mêmes signaux que l'écran, image par image, en respectant ce que le tutoriel retient. */
    private inner class Driver(var p: TutorialProgress, private val motion: Boolean) {
        var turn = 1
        val heldLines = ArrayList<TutorialLine>()

        fun send(signal: BattleSignal) { p = machine.reduce(p, TutorialEvent.Battle(signal)) }

        fun openDay() {
            if (motion) send(BattleSignal(turn, announced = false, resolving = false))
            send(BattleSignal(turn, announced = true, resolving = false))
        }

        private fun framesOf(day: Int): List<FrameSignal> {
            val rooms = (0..2).flatMap { r -> listOf(FrameSignal(r, FrameAttack.THEIRS), FrameSignal(r, FrameAttack.MINE)) }
            val intro = listOf(FrameSignal(null, FrameAttack.NONE, mythicIntroMine = true))
            return when {
                day == 2 -> intro
                !motion -> emptyList()
                day >= 3 -> listOf(FrameSignal(null, FrameAttack.NONE)) + rooms
                else -> listOf(FrameSignal(null, FrameAttack.NONE))
            }
        }

        /** Déroulé du jour [day] : chaque image attend que le tutoriel laisse passer. */
        fun resolve(day: Int) {
            for (frame in framesOf(day)) {
                send(BattleSignal(day + 1, announced = false, resolving = true, frame = frame))
                var guard = 0
                while (!machine.allows(p, TutorialAction.AdvanceFrame)) {
                    machine.lineOf(p)?.let { heldLines += it }
                    p = machine.reduce(p, TutorialEvent.NarrationDone)
                    check(guard++ < 5) { "image retenue sans fin" }
                }
                if (frame.mythicIntroMine && machine.lineOf(p) == TutorialLine.MYTHIC_TOUCH) {
                    heldLines += TutorialLine.MYTHIC_TOUCH
                    p = machine.reduce(p, TutorialEvent.Performed(TutorialAction.AdvanceFrame))
                }
            }
            turn = day + 1
            if (day == M.config.turns) send(BattleSignal(day, announced = true, resolving = false, endGame = true)) else openDay()
        }

        /** Joue la partie 1 en répondant à chaque étape ; renvoie les poses faites. */
        fun playMatch(): List<TutorialAction> {
            val actions = ArrayList<TutorialAction>()
            openDay()
            var guard = 0
            while (machine.partOf(p) == TutorialPart.MATCH && !p.finished) {
                check(guard++ < 500) { "bloqué sur ${machine.stepOf(p)}" }
                when (val step = machine.stepOf(p)) {
                    is TutorialStep.Narrate -> p = machine.reduce(p, TutorialEvent.NarrationDone)
                    // Pause dont l'image n'a pas été vue (animations réduites) : dite après coup
                    is TutorialStep.HoldFrame -> {
                        assertTrue(machine.awaitsNarration(p))
                        machine.lineOf(p)?.let { heldLines += it }
                        p = machine.reduce(p, TutorialEvent.NarrationDone)
                    }
                    is TutorialStep.Do -> {
                        assertTrue(machine.allows(p, step.expected))
                        actions += step.expected
                        p = machine.reduce(p, TutorialEvent.Performed(step.expected))
                        if (step.expected == TutorialAction.EndTurn) resolve(turn)
                    }
                    else -> error("étape en attente sans signal : $step")
                }
            }
            return actions
        }
    }

    private fun shell(tab: ShellTab?, packs: Int = StarterPacks.COUNT) = TutorialEvent.Shell(ShellSignal(tab, packs))

    /** Premier lancement repris après les packs : le joueur ouvre l'onglet Combat, la partie scriptée commence. */
    private fun matchStart(): TutorialProgress =
        machine.reduce(machine.start(TutorialMode.FIRST_RUN, TutorialStage.PACKS_DONE)!!, shell(ShellTab.COMBAT))

    private fun app(
        page: CineClapPage? = CineClapPage.BATTLE, ready: Boolean = false, canAutoBuild: Boolean = false,
        autoBuilding: Boolean = false,
    ) = AppSignal(page, ready, canAutoBuild, autoBuilding)

    @Test fun premierLancement_passeLaPartieSeulement_etRelance_passeTout() {
        val first = matchStart()
        assertTrue(machine.canSkip(first))
        val tour = machine.reduce(first, TutorialEvent.Skip)
        assertFalse(tour.finished)
        assertEquals(20, machine.sceneOf(tour)!!.number)
        assertEquals(TutorialStage.MATCH_DONE, machine.stageOf(tour))
        // La partie 2 est obligatoire
        assertFalse(machine.canSkip(tour))
        assertEquals(tour, machine.reduce(tour, TutorialEvent.Skip))
        val replay = machine.start(TutorialMode.REPLAY, TutorialStage.DONE)!!
        assertTrue(machine.reduce(replay, TutorialEvent.Skip).finished)
    }

    @Test fun reprise_selonLAvancementEnregistre() {
        assertEquals(0, machine.start(TutorialMode.FIRST_RUN, TutorialStage.NOT_STARTED)!!.scene)
        // Packs finis, partie pas finie : retour à « allez au combat », la partie recommence à l'entrée dans l'onglet
        val packsDone = machine.start(TutorialMode.FIRST_RUN, TutorialStage.PACKS_DONE)!!
        assertEquals(TutorialLine.GO_TO_COMBAT, machine.lineOf(packsDone))
        assertEquals(4, machine.sceneOf(matchStart())!!.number)
        val tour = machine.start(TutorialMode.FIRST_RUN, TutorialStage.MATCH_DONE)!!
        assertEquals(20, machine.sceneOf(tour)!!.number)
        assertEquals(TutorialStage.MATCH_DONE, machine.stageOf(tour))
        assertNull(machine.start(TutorialMode.FIRST_RUN, TutorialStage.DONE))
        // La relance commence à la partie scriptée : jamais de packs de bienvenue
        assertEquals(4, machine.sceneOf(machine.start(TutorialMode.REPLAY, TutorialStage.DONE)!!)!!.number)
    }

    @Test fun numeroAffiche_compteDepuisLaPremiereSceneDuMode() {
        // Premier lancement : le numéro du script
        assertEquals(1, machine.sceneNumberOf(machine.start(TutorialMode.FIRST_RUN, TutorialStage.NOT_STARTED)!!))
        assertEquals(4, machine.sceneNumberOf(matchStart()))
        // Relance (sans packs) : la partie scriptée est la scène 1, la page DECK suit d'autant
        val replay = machine.start(TutorialMode.REPLAY, TutorialStage.DONE)!!
        assertEquals(1, machine.sceneNumberOf(replay))
        val deck = replay.copy(scene = TutorialScript.scenes.indexOfFirst { it.number == 20 })
        assertEquals(17, machine.sceneNumberOf(deck))
        // Hors tutoriel : rien à afficher
        assertEquals(0, machine.sceneNumberOf(replay.copy(finished = true)))
    }

    @Test fun avantLAnnonceDuJour1_leDictaphoneSeTait_puisLaScene1Commence() {
        var p = matchStart()
        assertNull(machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.Battle(BattleSignal(1, announced = false, resolving = false)))
        assertNull(machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.Battle(BattleSignal(1, announced = true, resolving = false)))
        assertEquals(TutorialLine.WELCOME, machine.lineOf(p))
        assertTrue(machine.awaitsNarration(p))
        assertFalse(machine.canDoForMe(p))
    }

    @Test fun uneSeuleActionValide_surUnePose() {
        var p = matchStart()
        p = machine.reduce(p, TutorialEvent.Battle(BattleSignal(1, announced = true, resolving = false)))
        while (machine.stepOf(p) !is TutorialStep.Do) p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertTrue(machine.canDoForMe(p))
        assertTrue(machine.allows(p, TutorialAction.Select(M.BATMAN_ROBIN)))
        assertTrue(machine.allows(p, TutorialAction.Place(M.BATMAN_ROBIN, M.ROOM_IMAX)))
        assertFalse(machine.allows(p, TutorialAction.Place(M.BATMAN_ROBIN, M.ROOM_RETROSPECTIVE)))
        assertFalse(machine.allows(p, TutorialAction.Select(M.CATWOMAN)))
        assertFalse(machine.allows(p, TutorialAction.EndTurn))
        // Une mauvaise action, ou « Suite », ne font pas avancer
        assertEquals(p, machine.reduce(p, TutorialEvent.Performed(TutorialAction.EndTurn)))
        assertEquals(p, machine.reduce(p, TutorialEvent.NarrationDone))
        val next = machine.reduce(p, TutorialEvent.Performed(TutorialAction.Place(M.BATMAN_ROBIN, M.ROOM_IMAX)))
        assertEquals(TutorialAction.EndTurn, (machine.stepOf(next) as TutorialStep.Do).expected)
    }

    @Test fun partieComplete_avecAnimations_toutesLesPausesSontDites() {
        val d = Driver(matchStart(), motion = true)
        val actions = d.playMatch()
        assertEquals(M.placements.flatten().size + M.config.turns, actions.size)
        assertEquals(
            listOf(TutorialLine.MYTHIC_TOUCH, TutorialLine.COMBAT_ROOM_BY_ROOM, TutorialLine.COMBAT_DAMAGE_SPLIT),
            d.heldLines,
        )
        assertEquals(TutorialStage.MATCH_DONE, machine.stageOf(d.p))
        assertEquals(20, machine.sceneOf(d.p)!!.number)
        assertNull("le combat fini ne valide plus rien", d.p.battle)
    }

    @Test fun partieComplete_sansAnimations_lesPausesDuCombatSontDitesApresCoup() {
        val d = Driver(matchStart(), motion = false)
        d.playMatch()
        // L'intro de mythique attend un toucher même sans animation ; les pauses du combat, sans image, sont dites après coup
        assertEquals(
            listOf(TutorialLine.MYTHIC_TOUCH, TutorialLine.COMBAT_ROOM_BY_ROOM, TutorialLine.COMBAT_DAMAGE_SPLIT),
            d.heldLines,
        )
        assertEquals(TutorialStage.MATCH_DONE, machine.stageOf(d.p))
    }

    @Test fun pauseSurImage_retientLeDeroule_jusquASuite() {
        val d = Driver(matchStart(), motion = true)
        // Avance jusqu'à la pause du combat du jour 3
        while (machine.stepOf(d.p).let { it !is TutorialStep.HoldFrame || it.day != 3 }) {
            when (val step = machine.stepOf(d.p)) {
                is TutorialStep.Narrate -> d.p = machine.reduce(d.p, TutorialEvent.NarrationDone)
                is TutorialStep.Do -> {
                    d.p = machine.reduce(d.p, TutorialEvent.Performed(step.expected))
                    if (step.expected == TutorialAction.EndTurn && d.turn < 3) d.resolve(d.turn)
                }
                else -> d.openDay()
            }
        }
        assertNull(machine.lineOf(d.p))
        assertTrue(machine.allows(d.p, TutorialAction.AdvanceFrame))
        d.send(BattleSignal(4, announced = false, resolving = true, frame = FrameSignal(M.ROOM_IMAX, FrameAttack.THEIRS)))
        assertEquals(TutorialLine.COMBAT_ROOM_BY_ROOM, machine.lineOf(d.p))
        assertFalse(machine.allows(d.p, TutorialAction.AdvanceFrame))
        d.p = machine.reduce(d.p, TutorialEvent.NarrationDone)
        assertTrue(machine.allows(d.p, TutorialAction.AdvanceFrame))
        assertNull(machine.lineOf(d.p))
    }

    /** Partie 2 au premier lancement jusqu'à DECK AUTO : page DECK ouverte, trois explications des cases dites. */
    private fun tourUpToDeckAuto(deck: AppSignal): TutorialProgress {
        var p = machine.start(TutorialMode.FIRST_RUN, TutorialStage.MATCH_DONE)!!
        p = machine.reduce(p, TutorialEvent.App(app()))
        assertEquals(TutorialLine.TOUR_OPEN_DECK, machine.lineOf(p))
        assertEquals(TutorialFocus.Target(TutorialTarget.CINECLAP_DECK_TAB), machine.stepOf(p)!!.focus)
        // Hors de l'onglet CinéClap, l'interface n'envoie aucune page : rien n'avance
        p = machine.reduce(p, TutorialEvent.App(app(page = null)))
        assertEquals(TutorialLine.TOUR_OPEN_DECK, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.App(deck))
        assertEquals(TutorialLine.DECK_SLOTS, machine.lineOf(p))
        repeat(3) { p = machine.reduce(p, TutorialEvent.NarrationDone) }
        return p
    }

    @Test fun partie2_premierLancement_deckAuto_puisDeckPret() {
        var p = tourUpToDeckAuto(app(page = CineClapPage.DECK, canAutoBuild = true))
        assertEquals(TutorialLine.DECK_AUTO, machine.lineOf(p))
        assertEquals(TutorialFocus.Target(TutorialTarget.DECK_AUTO), machine.stepOf(p)!!.focus)
        assertEquals(21, machine.sceneOf(p)!!.number)
        // Construction en cours : DECK AUTO est grisé le temps de remplir, l'étape n'est pas sautée
        p = machine.reduce(p, TutorialEvent.App(app(page = CineClapPage.DECK, autoBuilding = true)))
        assertEquals(TutorialLine.DECK_AUTO, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.App(app(page = CineClapPage.DECK, ready = true)))
        assertEquals(TutorialLine.DECK_EDIT, machine.lineOf(p))
        assertTrue(machine.awaitsNarration(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertEquals(22, machine.sceneOf(p)!!.number)
        assertEquals(TutorialLine.FINALE, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertTrue(p.finished)
        assertEquals(TutorialStage.DONE, machine.stageOf(p))
    }

    @Test fun partie2_pasAssezDeCartes_leMetteurEnSceneEnvoieAuxBoosters_puisFin() {
        var p = tourUpToDeckAuto(app(page = CineClapPage.DECK))
        // DECK AUTO impossible : l'étape est sautée, la réplique dit comment obtenir des cartes, sans quitter la page
        assertEquals(TutorialLine.DECK_MISSING_CARDS, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertEquals(TutorialLine.FINALE_REPLAY, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertTrue(p.finished)
        assertEquals(TutorialStage.DONE, machine.stageOf(p))
    }

    @Test fun partie2_finDeDeckAutoPasEncoreVue_laRepliqueSeCorrigeDElleMeme() {
        var p = tourUpToDeckAuto(app(page = CineClapPage.DECK, canAutoBuild = true))
        // Un instant, le deck rempli n'est plus complétable mais pas encore vu prêt : l'étape est sautée…
        p = machine.reduce(p, TutorialEvent.App(app(page = CineClapPage.DECK)))
        assertEquals(TutorialLine.DECK_MISSING_CARDS, machine.lineOf(p))
        // … et la réplique suivante redevient la bonne dès que le deck est vu prêt
        p = machine.reduce(p, TutorialEvent.App(app(page = CineClapPage.DECK, ready = true)))
        assertEquals(TutorialLine.DECK_EDIT, machine.lineOf(p))
    }

    @Test fun partie2_deckDejaPret_lEtapeDeckAutoEstSautee() {
        val p = tourUpToDeckAuto(app(page = CineClapPage.DECK, ready = true))
        assertEquals(TutorialLine.DECK_EDIT, machine.lineOf(p))
        assertEquals(TutorialLine.FINALE, machine.lineOf(machine.reduce(p, TutorialEvent.NarrationDone)))
    }

    @Test fun partie2_relance_deckAutoEstSeulementRaconte() {
        var p = machine.start(TutorialMode.REPLAY, TutorialStage.DONE)!!
        p = p.copy(scene = TutorialScript.scenes.indexOfFirst { it.number == 21 }, step = 0)
        p = machine.reduce(p, TutorialEvent.App(app(page = CineClapPage.DECK, ready = true, canAutoBuild = false)))
        assertEquals(TutorialLine.DECK_AUTO_TOLD, machine.lineOf(p))
        assertTrue(machine.awaitsNarration(p))
        assertFalse(machine.canDoForMe(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertEquals(TutorialLine.DECK_EDIT, machine.lineOf(p))
        // Deck prêt : la relance finit comme le premier lancement
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertEquals(TutorialLine.FINALE, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertTrue(p.finished)
    }

    @Test fun relance_deckPasPret_laFinNAffirmePasQuIlEstPret() {
        var p = machine.start(TutorialMode.REPLAY, TutorialStage.DONE)!!
        p = p.copy(scene = TutorialScript.scenes.indexOfFirst { it.number == 22 }, step = 0)
        p = machine.reduce(p, TutorialEvent.App(app(page = CineClapPage.DECK, canAutoBuild = true)))
        assertEquals(TutorialLine.FINALE_REPLAY, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.App(app(page = CineClapPage.DECK, ready = true)))
        assertEquals(TutorialLine.FINALE, machine.lineOf(p))
    }

    @Test fun packs_premierLancement_ongletBoosters_ouvertureMuette_puisCombat() {
        var p = machine.start(TutorialMode.FIRST_RUN, TutorialStage.NOT_STARTED)!!
        assertEquals(TutorialPart.PACKS, machine.partOf(p))
        assertEquals(TutorialLine.WELCOME_APP, machine.lineOf(p))
        assertFalse("packs obligatoires", machine.canSkip(p))
        p = machine.reduce(p, shell(ShellTab.PROFILE, packs = 0))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertEquals(TutorialLine.GO_TO_BOOSTERS, machine.lineOf(p))
        assertEquals(TutorialFocus.Target(TutorialTarget.BOOSTERS_TAB), machine.stepOf(p)!!.focus)
        p = machine.reduce(p, shell(ShellTab.BOOSTERS, packs = 0))
        assertEquals(TutorialLine.TAP_THE_PACK, machine.lineOf(p))
        assertEquals(TutorialFocus.Target(TutorialTarget.SEALED_PACK), machine.stepOf(p)!!.focus)
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        // Ouverture libre : dictaphone muet, aucune explication attendue, rien à faire à la place du joueur
        assertEquals(TutorialFocus.FreeContent, machine.stepOf(p)!!.focus)
        assertNull(machine.lineOf(p))
        assertFalse(machine.awaitsNarration(p))
        p = machine.reduce(p, shell(ShellTab.BOOSTERS, packs = StarterPacks.COUNT - 1))
        assertEquals(TutorialFocus.FreeContent, machine.stepOf(p)!!.focus)
        p = machine.reduce(p, shell(ShellTab.BOOSTERS))
        assertEquals(TutorialLine.PACKS_DONE, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertEquals(TutorialLine.GO_TO_COMBAT, machine.lineOf(p))
        assertEquals(TutorialFocus.Target(TutorialTarget.COMBAT_TAB), machine.stepOf(p)!!.focus)
        assertEquals(TutorialStage.NOT_STARTED, machine.stageOf(p))
        p = machine.reduce(p, shell(ShellTab.COMBAT))
        assertEquals(TutorialPart.MATCH, machine.partOf(p))
        assertEquals(TutorialStage.PACKS_DONE, machine.stageOf(p))
        assertTrue(machine.canSkip(p))
    }

    @Test fun packs_ancienJoueurAvecSesPacks_passeDirectementAuCombat() {
        var p = machine.start(TutorialMode.FIRST_RUN, TutorialStage.NOT_STARTED)!!
        p = machine.reduce(p, shell(ShellTab.BOOSTERS))
        assertEquals(3, machine.sceneOf(p)!!.number)
        assertEquals(TutorialLine.PACKS_DONE, machine.lineOf(p))
        p = machine.reduce(p, TutorialEvent.NarrationDone)
        assertEquals(TutorialLine.GO_TO_COMBAT, machine.lineOf(p))
    }
}
