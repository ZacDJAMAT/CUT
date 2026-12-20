package com.saturne.cut.domain.social

import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.Seat
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Avatar d'un joueur : une initiale et une teinte tirées de son pseudo, les mêmes sur tous les appareils. */
object AvatarRules {
    private const val HUES = 360
    private const val HASH_FACTOR = 31

    /** Teinte (0 à 359) calculée sur les caractères du pseudo, sans tenir compte de la casse ni des espaces autour. */
    fun hue(name: String): Int {
        var hash = 7
        name.trim().lowercase().forEach { hash = hash * HASH_FACTOR + it.code }
        return Math.floorMod(hash, HUES)
    }

    /** Première lettre ou chiffre du pseudo, en majuscule ; « ? » pour un pseudo sans caractère affichable. */
    fun initial(name: String): String {
        val first = name.trim().codePoints().toArray().firstOrNull { Character.isLetterOrDigit(it) } ?: return "?"
        return String(Character.toChars(first)).uppercase()
    }
}

/** Présence : un ami est « en ligne » tant que son dernier signal date de moins de [ONLINE_WINDOW_S] secondes. */
object PresenceRules {
    /** Délai entre deux signaux de l'app au premier plan. */
    const val HEARTBEAT_S = 60

    /** Fenêtre de validité d'un signal : deux signaux manqués avant de passer hors ligne. */
    const val ONLINE_WINDOW_S = 150

    /** Intervalle de relecture de l'horloge tant qu'un ami est en ligne. */
    private val REFRESH_MS = TimeUnit.SECONDS.toMillis(30)

    fun isOnline(lastSeenMillis: Long?, nowMillis: Long): Boolean {
        val seen = lastSeenMillis ?: return false
        return nowMillis - seen <= TimeUnit.SECONDS.toMillis(ONLINE_WINDOW_S.toLong())
    }

    /**
     * Les comptes en ligne de chaque liste de derniers signaux reçue. Tant qu'un compte est en ligne, l'horloge est
     * relue toutes les [refreshMs] pour le passer hors ligne à temps ; sans personne en ligne, la relecture s'arrête.
     */
    fun onlineOnly(
        lastSeen: Flow<Map<String, Long>>,
        now: () -> Long,
        refreshMs: Long = REFRESH_MS,
    ): Flow<Set<String>> = channelFlow {
        lastSeen.collectLatest { seen ->
            while (true) {
                val online = seen.filterValues { isOnline(it, now()) }.keys
                send(online)
                if (online.isEmpty()) break
                delay(refreshMs)
            }
        }
    }.distinctUntilChanged()
}

/** Issue d'un match en ligne pour le joueur de cet appareil. */
enum class DuelOutcome { WIN, LOSS, DRAW }

/** Bilan des duels en ligne du compte contre un ami. */
data class DuelRecord(val wins: Int = 0, val losses: Int = 0, val draws: Int = 0) {
    val total: Int get() = wins + losses + draws

    operator fun plus(outcome: DuelOutcome): DuelRecord = when (outcome) {
        DuelOutcome.WIN -> copy(wins = wins + 1)
        DuelOutcome.LOSS -> copy(losses = losses + 1)
        DuelOutcome.DRAW -> copy(draws = draws + 1)
    }

    companion object {
        /** Compteur maximal d'une issue (borne des règles Firestore). */
        const val MAX_COUNT = 99_999
    }
}

/**
 * Issue du match fini pour la place [seat] ; null si le match ne compte pas (arrêté sans vainqueur : coup invalide,
 * désynchronisation, départ avant le début). Une fin aux points sans vainqueur est une égalité.
 */
fun duelOutcome(end: MatchEnd, seat: Seat): DuelOutcome? = when {
    end.winner == seat -> DuelOutcome.WIN
    end.winner == seat.opponent -> DuelOutcome.LOSS
    end.reason == EndReason.SCORE -> DuelOutcome.DRAW
    else -> null
}

/** Ce que l'on sait d'un ami en plus de son pseudo : en ligne ou non, et le bilan des duels contre lui. */
data class FriendStatus(val online: Boolean = false, val record: DuelRecord = DuelRecord())

/**
 * Statut de chacun de mes amis, au fil des changements de la liste, des signaux de présence et du bilan. L'horloge
 * [now] juge de la fraîcheur d'un signal ([PresenceRules.isOnline]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun FriendsStore.observeFriendStatus(now: () -> Long = System::currentTimeMillis): Flow<Map<String, FriendStatus>> =
    observeFriends()
        .map { friends -> friends.map { it.uid }.toSet() }
        .distinctUntilChanged()
        .flatMapLatest { uids ->
            combine(PresenceRules.onlineOnly(observePresence(uids), now), observeDuels()) { online, duels ->
                uids.associateWith { FriendStatus(online = it in online, record = duels[it] ?: DuelRecord()) }
            }
        }
