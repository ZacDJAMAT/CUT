package com.saturne.cut.ui.screens.packopening

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.components.AppTopBarDefaults
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.CatalogTransferAnimation
import com.saturne.cut.ui.screens.packopening.components.PackSummaryView
import com.saturne.cut.ui.screens.packopening.components.SUMMARY_DEFAULT_COLUMNS
import com.saturne.cut.ui.screens.packopening.components.duplicate.DuplicateBillsOverlay
import com.saturne.cut.ui.screens.packopening.components.duplicate.DuplicateSequence
import com.saturne.cut.ui.screens.packopening.components.reveal.TripleTapDetector

/** Intervalle minimal entre deux vibrations d'arrivée de billet : les billets partent à la file, le retour reste léger. */
private const val BILL_HAPTIC_MIN_GAP_MS = 70L

/**
 * Bilan du pack, puis envoi des cartes vers l'onglet Collection. Le bilan démarre sous la barre du haut, qui reste
 * affichée par-dessus.
 *
 * Les doublons y explosent d'abord ([sequence]) : leurs billets volent vers [billetsTarget], le badge de la barre du haut.
 * Trois appuis rapides n'importe où passent la séquence, comme pour la pellicule légendaire.
 */
@Composable
internal fun SummaryPhase(
    pack: BoosterPackResult,
    sequence: DuplicateSequence,
    billetsTarget: Offset?,
    isSendingToCatalog: Boolean,
    cardBounds: Map<String, Rect>,
    collectionTabCenter: Offset?,
    onCardBoundsChanged: (String, Rect) -> Unit,
    onSendToCollection: () -> Unit,
    onTransferFinished: () -> Unit,
) {
    // Colonnes réelles du bilan, lues par l'envoi pour placer une carte dont la position n'a pas été mesurée
    var columns by remember { mutableIntStateOf(SUMMARY_DEFAULT_COLUMNS) }
    val haptic = LocalHapticFeedback.current
    val motion = rememberSystemMotionEnabled()
    val bounds by rememberUpdatedState(cardBounds)
    val target by rememberUpdatedState(billetsTarget)
    val fallbackTarget = rememberFallbackTarget()
    LaunchedEffect(sequence, motion) {
        if (!motion) {
            sequence.finishNow()
            return@LaunchedEffect
        }
        var lastTick = 0L
        sequence.play(
            cardCenter = { bounds[it]?.center },
            target = { target ?: fallbackTarget },
            onBillArrived = {
                val now = SystemClock.uptimeMillis()
                if (now - lastTick >= BILL_HAPTIC_MIN_GAP_MS) {
                    lastTick = now
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            onFinished = { if (sequence.items.isNotEmpty()) haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .skipOnRapidTaps(enabled = !sequence.done, onSkip = sequence::skip),
    ) {
        PackSummaryView(
            pack = pack,
            sequence = sequence,
            onSendToCollection = onSendToCollection,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = AppTopBarDefaults.Height),
            onCardBoundsChanged = onCardBoundsChanged,
            onColumnCountChanged = { columns = it },
            hideCards = isSendingToCatalog,
        )
        DuplicateBillsOverlay(sequence, Modifier.fillMaxSize())
    }
    if (isSendingToCatalog) {
        // Les doublons ont été convertis en billets : seules les autres cartes partent dans la collection
        CatalogTransferAnimation(
            pack = pack.copy(cards = pack.cards.filter { card -> sequence.items.none { it.cardId == card.id } }),
            sourceBounds = cardBounds,
            targetInRoot = collectionTabCenter,
            onFinished = onTransferFinished,
            modifier = Modifier.fillMaxSize(),
            columns = columns,
        )
    }
}

/** Haut à droite de l'écran, là où se trouve le badge de billets, tant que sa position n'a pas été mesurée. */
@Composable
private fun rememberFallbackTarget(): Offset {
    val metrics = LocalResources.current.displayMetrics
    return remember(metrics) { Offset(metrics.widthPixels * 0.82f, metrics.density * 56f) }
}

/**
 * Trois appuis rapides, où qu'ils tombent, déclenchent [onSkip]. Les appuis sont seulement observés : ils continuent vers
 * ce qu'ils touchent (les cartes, inertes pendant la séquence).
 */
private fun Modifier.skipOnRapidTaps(enabled: Boolean, onSkip: () -> Unit): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    val taps = TripleTapDetector()
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.any { it.pressed && !it.previousPressed } && taps.register(SystemClock.uptimeMillis())) onSkip()
        }
    }
}
