package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleEvent

/** Destinataire des événements du moteur. */
fun interface EventSink {
    fun emit(event: BattleEvent)

    /** Faux pour [NoOpSink] : évite même de construire les événements dans les simulations. */
    val wantsEvents: Boolean get() = true
}

object NoOpSink : EventSink {
    override fun emit(event: BattleEvent) = Unit
    override val wantsEvents: Boolean get() = false
}

class ListSink : EventSink {
    val events: MutableList<BattleEvent> = ArrayList()
    override fun emit(event: BattleEvent) {
        events += event
    }
}

/** Construit l'événement seulement si le destinataire l'écoute. */
internal inline fun EventSink.emitLazy(build: () -> BattleEvent) {
    if (wantsEvents) emit(build())
}
