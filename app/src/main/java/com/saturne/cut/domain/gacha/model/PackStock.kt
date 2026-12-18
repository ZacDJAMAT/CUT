package com.saturne.cut.domain.gacha.model

import com.saturne.cut.domain.gacha.PackRefill

/** Packs ordinaires que le joueur peut ouvrir maintenant. Les packs de bienvenue n'en dépendent pas. */
sealed interface PackStock {
    val canOpen: Boolean

    /** Testeurs et admins : ouverture sans limite. */
    data object Unlimited : PackStock {
        override val canOpen = true
    }

    /** Compte connecté dont le profil n'est pas encore lu : on n'ouvre rien tant qu'on ne connaît pas son stock. */
    data object Unknown : PackStock {
        override val canOpen = false
    }

    /**
     * @property available packs en réserve, de 0 à [PackRefill.MAX_STOCK]
     * @property nextPackAtMs date du prochain pack ; null quand le stock est plein
     */
    data class Limited(val available: Int, val nextPackAtMs: Long?) : PackStock {
        override val canOpen: Boolean get() = available > 0
    }
}

/** D'où vient le stock du joueur courant ; le stock lui-même dépend de l'heure ([stockAt]). */
sealed interface RefillSource {
    fun stockAt(nowMs: Long): PackStock

    data object Unlimited : RefillSource {
        override fun stockAt(nowMs: Long): PackStock = PackStock.Unlimited
    }

    data object Unknown : RefillSource {
        override fun stockAt(nowMs: Long): PackStock = PackStock.Unknown
    }

    /** @property anchorMs ancre de recharge (voir [PackRefill]) ; null = jamais de pack ordinaire ouvert */
    data class Anchored(val anchorMs: Long?) : RefillSource {
        override fun stockAt(nowMs: Long): PackStock = PackRefill.stockAt(anchorMs, nowMs)
    }
}

/**
 * Propriétaire d'un stock de packs et d'une pity : l'invité de l'appareil ou un compte. Un sachet préparé pour l'un
 * n'est jamais ouvert pour l'autre.
 */
object PackOwner {
    const val GUEST = "guest"
    fun account(uid: String): String = "uid:$uid"
}

/** Source du stock et son propriétaire ([PackOwner]) : deux propriétaires de même source restent distincts. */
data class StockSource(val owner: String, val refill: RefillSource)
