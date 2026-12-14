package com.saturne.cut.ui.screens.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.saturne.cut.domain.tutorial.ShellTab

/**
 * Lance le premier tutoriel dès que l'app est prête (session ouverte), puis lui envoie l'onglet affiché par la coque, aussi
 * à la restauration. Un onglet touché est en plus signalé tout de suite par la coque, sans attendre la recomposition.
 */
@Composable
fun ShellSignals(tutorial: TutorialViewModel, tab: ShellTab) {
    LaunchedEffect(tutorial) { tutorial.onAppReady() }
    LaunchedEffect(tutorial, tab) { tutorial.onTabOpened(tab) }
}
