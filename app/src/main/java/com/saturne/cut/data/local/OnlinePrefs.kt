package com.saturne.cut.data.local

import android.content.Context
import androidx.core.content.edit
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.Seat

/**
 * Match en ligne en cours, gardé sur l'appareil pour le reprendre après la mort du processus. [hostSecret] : secret de
 * l'hôte tant qu'il n'est pas révélé dans le match (sans lui, la graine ne peut plus être fixée) ; null pour l'invité.
 */
data class SavedOnlineMatch(val code: String, val seat: Seat, val hostSecret: String?)

/** Emplacement du match à reprendre (une version en mémoire dans les tests). */
interface SavedMatchSlot {
    var current: SavedOnlineMatch?
}

/** Préférences privées de l'app (MODE_PRIVATE) : le secret n'est qu'un tirage de partie, jamais une donnée personnelle. */
class OnlinePrefs(context: Context) : SavedMatchSlot {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Le match à reprendre ; null s'il n'y en a pas, ou si ce qui est enregistré est illisible. */
    override var current: SavedOnlineMatch?
        get() {
            val code = prefs.getString(KEY_CODE, null)?.let(OnlineProtocol::normalizeCode) ?: return null
            val seat = Seat.entries.firstOrNull { it.name == prefs.getString(KEY_SEAT, null) } ?: return null
            return SavedOnlineMatch(code, seat, prefs.getString(KEY_HOST_SECRET, null))
        }
        set(value) = prefs.edit {
            if (value == null) {
                clear()
            } else {
                putString(KEY_CODE, value.code)
                putString(KEY_SEAT, value.seat.name)
                putString(KEY_HOST_SECRET, value.hostSecret)
            }
        }

    private companion object {
        const val NAME = "online_battle"
        const val KEY_CODE = "match_code"
        const val KEY_SEAT = "seat"
        const val KEY_HOST_SECRET = "host_secret"
    }
}
