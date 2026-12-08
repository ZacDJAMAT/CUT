package com.saturne.cut.ui.screens.battle

import androidx.compose.runtime.Composable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
internal fun easeOutCubic(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

/** Transition lisse : vitesse nulle aux deux bornes, sans à-coup au départ ni à l'arrivée. */
internal fun smootherstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * t * (t * (t * 6f - 15f) + 10f)
}

/** Impulsion qui part de zéro et revient à zéro (sin² : pas de saut de vitesse aux bornes). */
internal fun bell(x: Float): Float {
    val s = sin(PI.toFloat() * x.coerceIn(0f, 1f))
    return s * s
}

/** Chute qui démarre en douceur (vitesse nulle au départ), puis gagne en régularité. */
internal fun sinEaseIn(t: Float): Float = 1f - cos(PI.toFloat() * 0.5f * t.coerceIn(0f, 1f))


/** Affiche l'annonce choisie : bobine pour un acte, ticket pour un tour. */
@Composable
internal fun BattleAnnouncementOverlay(announcement: BattleAnnouncement) {
    when (announcement) {
        is BattleAnnouncement.Act -> FilmReelAct(announcement.numeral, announcement.title, announcement.tagline, announcement.durationMillis)
        is BattleAnnouncement.Turn -> CinemaTicketTurn(announcement.turn, announcement.maxTurns, announcement.durationMillis)
    }
}
