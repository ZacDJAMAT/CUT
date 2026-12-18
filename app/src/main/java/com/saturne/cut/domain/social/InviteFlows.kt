package com.saturne.cut.domain.social

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.concurrent.TimeUnit

/** Intervalle de relecture de l'horloge tant qu'une invitation est vivante, en millisecondes. */
private val LIVE_REFRESH_MS = TimeUnit.SECONDS.toMillis(30)

/**
 * Les invitations vivantes ([InviteRules.isLive]) de chaque liste reçue. Une liste émise ne se rafraîchit pas avec
 * l'horloge : tant qu'il reste une invitation vivante, elle est relue toutes les [refreshMs] ; la relecture s'arrête
 * quand toutes ont expiré (aucune attente sans fin).
 */
fun Flow<List<GameInvite>>.liveOnly(now: () -> Long, refreshMs: Long = LIVE_REFRESH_MS): Flow<List<GameInvite>> = channelFlow {
    collectLatest { list ->
        while (true) {
            val live = list.filter { InviteRules.isLive(it, now()) }
            send(live)
            if (live.isEmpty()) break
            delay(refreshMs)
        }
    }
}.distinctUntilChanged()
