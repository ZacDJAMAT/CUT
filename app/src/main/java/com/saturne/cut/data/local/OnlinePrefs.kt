package com.saturne.cut.data.local

import android.content.Context
import androidx.core.content.edit
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.Seat

/**
 * Match en ligne en cours, gardé sur l'appareil pour le reprendre après la mort du processus. [hostSecret] : secret de
 * l'hôte tant qu'il n'est pas révélé dans le match (sans lui, la graine ne peut plus être fixée) ; null pour l'invité.
 * [public] : salon de la recherche d'adversaire, donc misé (abandonner fait perdre la mise). [wonOnScore] : je l'ai gagné
 * aux points, il attend la concession du perdant et ne s'abandonne pas.
 */
data class SavedOnlineMatch(
    val code: String,
    val seat: Seat,
    val hostSecret: String?,
    val public: Boolean = false,
    val wonOnScore: Boolean = false,
)

/**
 * Emplacement du match à reprendre (une version en mémoire dans les tests). [pendingWins] : matchs misés gagnés aux
 * points dont la concession n'est pas encore réglée, gardés même si un autre match prend la place de [current], pour
 * que le rattrapage règle le gain (même sans reçu de mise).
 */
interface SavedMatchSlot {
    var current: SavedOnlineMatch?
    val pendingWins: Set<String> get() = emptySet()
    fun addPendingWin(code: String) = Unit
    fun removePendingWin(code: String) = Unit
}

/** Préférences privées de l'app (MODE_PRIVATE) : le secret n'est qu'un tirage de partie, jamais une donnée personnelle. */
class OnlinePrefs(context: Context) : SavedMatchSlot {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Le match à reprendre ; null s'il n'y en a pas, ou si ce qui est enregistré est illisible. */
    override var current: SavedOnlineMatch?
        get() {
            val code = prefs.getString(KEY_CODE, null)?.let(OnlineProtocol::normalizeCode) ?: return null
            val seat = Seat.entries.firstOrNull { it.name == prefs.getString(KEY_SEAT, null) } ?: return null
            return SavedOnlineMatch(
                code, seat, prefs.getString(KEY_HOST_SECRET, null), prefs.getBoolean(KEY_PUBLIC, false), prefs.getBoolean(KEY_WON_ON_SCORE, false),
            )
        }
        set(value) = prefs.edit {
            if (value == null) {
                clear()
            } else {
                putString(KEY_CODE, value.code)
                putString(KEY_SEAT, value.seat.name)
                putString(KEY_HOST_SECRET, value.hostSecret)
                putBoolean(KEY_PUBLIC, value.public)
                putBoolean(KEY_WON_ON_SCORE, value.wonOnScore)
            }
        }

    override val pendingWins: Set<String>
        get() = prefs.getStringSet(KEY_PENDING_WINS, emptySet()).orEmpty().toSet()

    override fun addPendingWin(code: String) = prefs.edit { putStringSet(KEY_PENDING_WINS, pendingWins + code) }

    override fun removePendingWin(code: String) = prefs.edit { putStringSet(KEY_PENDING_WINS, pendingWins - code) }

    private companion object {
        const val NAME = "online_battle"
        const val KEY_CODE = "match_code"
        const val KEY_SEAT = "seat"
        const val KEY_HOST_SECRET = "host_secret"
        const val KEY_PUBLIC = "public"
        const val KEY_WON_ON_SCORE = "won_on_score"
        const val KEY_PENDING_WINS = "pending_wins"
    }
}
