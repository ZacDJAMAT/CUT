package com.saturne.cut.domain.battle.online

import kotlin.random.Random

/** Constantes du protocole en ligne, partagées par les deux appareils et reprises par les règles Firestore. */
object OnlineProtocol {
    /**
     * Version des règles du jeu : deux appareils ne jouent ensemble que s'ils ont la même. Gardée par
     * EngineFingerprintTest : si l'empreinte de référence change, le résultat d'une partie a changé, incrémenter ici.
     * 4 : Clap! et mise des salons publics (le moteur n'a pas changé) ; une app sans la mise ne rejoint pas une app qui l'a.
     * 5 : Clap! sans acceptation, +50 chacun au dernier tour, fin d'abandon avec `endTurn` (le moteur n'a pas changé).
     */
    const val RULES_VERSION = 5

    /** Délai sans coup adverse, en secondes, après lequel la victoire peut être réclamée (jugé par l'heure du serveur). */
    const val CLAIM_DELAY_S = 120

    /**
     * Marge ajoutée au délai de réclamation avant d'ouvrir le bouton, en secondes : l'horloge de l'appareil part de la
     * confirmation de mon coup, un peu après l'heure du serveur que jugent les règles.
     */
    const val CLAIM_MARGIN_S = 5

    /** Durée d'un tour, en secondes : celle du chrono du combat (`TURN_LIMIT_MILLIS`). */
    const val TURN_LIMIT_S = 60

    /**
     * Marge, en secondes, laissée à un adversaire après la fin de son chrono avant d'écrire un coup par défaut à sa place :
     * son coup, parti à zéro, met un instant à arriver (réseau, animations plus lentes).
     */
    const val ABSENT_GRACE_S = 10

    /**
     * Délai, en secondes, après le début d'un tour (heure du serveur) à partir duquel un joueur dont le coup est parti peut
     * écrire un coup par défaut (tour vide) à la place d'un adversaire absent. Jugé par les règles Firestore (70 s en dur) :
     * à garder identique des deux côtés.
     */
    const val ABSENT_DELAY_S = TURN_LIMIT_S + ABSENT_GRACE_S

    /**
     * Nombre de coups par défaut consécutifs de l'adversaire (le dernier étant celui du tour en cours) après lequel sa défaite
     * peut être déclarée : un adversaire parti pour de bon est sanctionné, un seul tour manqué ne l'est pas. Les règles
     * Firestore (`idleClaimOk`) exigent les coups des tours t et t-1 : à garder à 2.
     */
    const val ABSENT_FORFEIT_TURNS = 2

    /** Pause, en secondes, entre deux essais d'écriture d'un coup par défaut refusé (trop tôt pour le serveur, réseau). */
    const val ABSENT_RETRY_S = 5

    /** Nombre maximal d'essais d'écriture d'un coup par défaut par tour : au-delà, la réclamation reste le recours. */
    const val ABSENT_MAX_TRIES = 12

    /**
     * Borne d'une écriture ou d'une lecture ponctuelle (coup, reveal, fins), en secondes : au-delà, l'écran signale une
     * erreur réseau et propose de réessayer. L'attente du coup adverse, elle, n'a pas de borne (voir la réclamation).
     */
    const val NETWORK_TIMEOUT_S = 20

    /** Durée de vie d'un salon qui attend son invité, en minutes. */
    const val LOBBY_TTL_MIN = 15

    /**
     * Durée de conservation d'un match et de ses coups, en heures : `expiresAt` (politique TTL de Firestore, suppression
     * approximative) est posé à la création à maintenant + cette durée. Les règles acceptent jusqu'au double.
     */
    const val RETENTION_H = 24

    /** Durée maximale d'une recherche d'adversaire, en secondes : au-delà, la recherche s'arrête, sans adversaire. */
    const val MATCHMAKING_TIMEOUT_S = 90

    /** Pause, en secondes, entre deux coups d'œil aux autres salons publics pendant qu'on attend un adversaire. */
    const val MATCHMAKING_POLL_S = 4

    /**
     * Âge maximal, en secondes, d'un salon public pour qu'on le rejoigne : un salon plus ancien est celui d'un joueur qui a
     * quitté sans le fermer (la recherche dure au plus [MATCHMAKING_TIMEOUT_S]).
     */
    const val MATCHMAKING_FRESH_S = 120

    /** Longueur du code d'invitation. */
    const val CODE_LENGTH = 6

    /** Lettres et chiffres du code, sans 0/O ni 1/I qui se confondent à la lecture. */
    const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    /** Un code d'invitation tiré au hasard. */
    fun newCode(random: Random): String = String(CharArray(CODE_LENGTH) { CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)] })

    /** Code saisi par l'utilisateur, remis en majuscules sans espaces ; null s'il ne peut pas être un code. */
    fun normalizeCode(input: String): String? {
        val code = input.filterNot { it.isWhitespace() }.uppercase()
        return code.takeIf { it.length == CODE_LENGTH && it.all { c -> c in CODE_ALPHABET } }
    }
}
