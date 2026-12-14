package com.saturne.cut.domain.tutorial

/** La condition est-elle remplie par les derniers états connus (combat, app, coque) ? */
internal fun TutorialCondition.isMet(progress: TutorialProgress): Boolean {
    val battle = progress.battle
    val app = progress.app
    val shell = progress.shell
    return when (this) {
        is TutorialCondition.DayOpen -> battle != null && battle.turn >= day && battle.announced && !battle.resolving && !battle.endGame
        TutorialCondition.EndGame -> battle?.endGame == true
        is TutorialCondition.PageOpened -> app?.cineClapPage == page
        TutorialCondition.DeckReady -> app?.deckReady == true
        TutorialCondition.AutoBuildUnavailable -> app != null && !app.deckReady && !app.canAutoBuild && !app.autoBuilding
        is TutorialCondition.TabOpened -> shell?.tab == tab
        is TutorialCondition.StarterPacksOpened -> shell != null && shell.starterPacksOpened >= count
    }
}

/**
 * Pause sur image : atteinte (held) quand l'image voulue passe, ou dite après coup si elle n'a pas été vue (animations
 * réduites). Renvoie null quand l'étape est à sauter (pause qui attend un toucher sur une image jamais vue).
 */
internal fun TutorialStep.HoldFrame.settle(progress: TutorialProgress): TutorialProgress? {
    val battle = progress.battle
    return when {
        progress.held -> progress
        battle?.frame != null && battle.resolving && match.matches(battle.frame) -> progress.copy(held = true)
        // Image jamais vue (animations réduites) : l'explication est dite après coup, sur le plateau figé ; une
        // pause qui attend un toucher sur l'image (intro de mythique) n'a plus rien à toucher et est sautée
        battle != null && !battle.resolving && (battle.turn > day || battle.endGame) ->
            if (byTouch) null else progress.copy(held = true)
        else -> progress
    }
}
