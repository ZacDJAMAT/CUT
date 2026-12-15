package com.saturne.cut.domain.deck

/**
 * Force du deck adverse par rapport à celui du joueur (CineClap/05-architecture/plan-ia-boss.md) : [offset] est l'écart de
 * note, en Elo, entre le deck adverse et celui du joueur. Valeurs [PROVISOIRE], à calibrer.
 */
enum class OpponentDeckSetting(val offset: Double) {
    WEAK(-100.0),
    EQUAL(0.0),
    STRONG(100.0);

    companion object {
        /** Réglage de rang [ordinal] ; un rang inconnu donne [EQUAL], le réglage par défaut. */
        fun of(ordinal: Int): OpponentDeckSetting = entries.getOrElse(ordinal) { EQUAL }
    }
}
