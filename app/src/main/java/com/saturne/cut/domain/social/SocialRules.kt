package com.saturne.cut.domain.social

import com.saturne.cut.domain.battle.online.OnlineProtocol
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** Code ami et constantes sociales, reprises par `firestore.rules` (section « Amis et invitations »). */
object FriendCodeRules {
    /** Longueur du code ami. */
    const val LENGTH = 8

    /** Même alphabet que le code de salon : sans 0/O ni 1/I qui se confondent à la lecture. */
    const val ALPHABET = OnlineProtocol.CODE_ALPHABET

    /** Délai minimal entre deux demandes d'ami d'un même compte, en secondes (jugé par l'heure du serveur). */
    const val REQUEST_COOLDOWN_S = 10

    /** Délai minimal entre deux invitations d'un même compte, en secondes. */
    const val INVITE_COOLDOWN_S = 5

    /**
     * Durée de conservation d'une demande, en jours : un refus bloque le renvoi aussi longtemps. Les règles imposent 29 à
     * 31 jours, pour que l'expéditeur ne puisse pas raccourcir ce blocage.
     */
    const val REQUEST_RETENTION_DAYS = 30

    /** Borne d'un appel réseau des amis, en secondes : au-delà, l'écran propose « Réessayer ». */
    const val NETWORK_TIMEOUT_S = 20

    /** Durée de conservation d'une invitation avant suppression par la politique TTL, en minutes (règles : 1 heure au plus). */
    const val INVITE_RETENTION_MIN = 30

    /** Un code ami tiré au hasard. */
    fun newCode(random: Random): String = String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })

    /** Code saisi par l'utilisateur, remis en majuscules sans espaces ; null s'il ne peut pas être un code ami. */
    fun normalize(input: String): String? {
        val code = input.filterNot { it.isWhitespace() }.uppercase()
        return code.takeIf { it.length == LENGTH && it.all { c -> c in ALPHABET } }
    }
}

/** Durée de vie d'une invitation. */
object InviteRules {
    private val TTL_MILLIS = TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong())

    /**
     * Vrai tant que le salon invité peut encore être rejoint (même durée de vie que le salon). Sans date serveur
     * (écriture pas encore confirmée), l'invitation est masquée. Une date légèrement future (horloge en retard) reste vivante.
     */
    fun isLive(invite: GameInvite, nowMillis: Long): Boolean {
        val created = invite.createdAtMillis ?: return false
        return nowMillis - created <= TTL_MILLIS
    }
}
