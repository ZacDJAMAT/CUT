package com.saturne.cut.domain.battle.online

import kotlinx.coroutines.flow.Flow

/** Salon public en attente d'un adversaire (recherche d'adversaire). */
data class OpenLobby(val code: String, val hostUid: String, val createdAtMillis: Long)

/**
 * Port du stockage des matchs en ligne (Firestore dans `data/`, une version en mémoire dans les tests). Les échecs sont
 * rendus par [Result] avec une [OnlineMatchException]. Les données lues sont déjà validées et converties ; un coup
 * adverse illisible arrive en [IncomingTurn.Malformed].
 */
interface OnlineMatchStore {
    /**
     * L'hôte crée le match [code] ; [OnlineError.CODE_TAKEN] si le code existe déjà (l'appelant en tire un autre).
     * [public] : le salon est listé par [openLobbies], pour la recherche d'adversaire ; [cap] : mon plafond de mise
     * ([ClapStakes.capFor]), posé seulement sur un salon public.
     */
    suspend fun create(code: String, name: String, deck: List<String>, seedHash: String, public: Boolean = false, cap: Int? = null): Result<MatchInfo>

    /**
     * Salons publics qui attendent un adversaire, récents, de mon camp de règles et pas les miens, les plus anciens d'abord.
     * Un salon listé peut être pris entre-temps : [join] en tranche.
     */
    suspend fun openLobbies(): Result<List<OpenLobby>> = Result.success(emptyList())

    /**
     * L'invité prend la seconde place et apporte son secret. [cap] : son plafond de mise, posé si le salon en a un ; un
     * salon misé sans plafond de ma part échoue avec [OnlineError.NOT_ENOUGH_BILLETS].
     */
    suspend fun join(code: String, name: String, deck: List<String>, guestSecret: String, cap: Int? = null): Result<MatchInfo>

    /** L'hôte révèle son secret : la graine est alors calculable par les deux appareils, la partie commence. */
    suspend fun reveal(code: String, hostSecret: String): Result<Unit>

    /** Le match au fil de ses changements ; null s'il n'existe pas (ou plus). */
    fun observe(code: String): Flow<MatchInfo?>

    /**
     * Envoie le coup de [seat] pour le tour [turn] ; réussi seulement une fois confirmé par le serveur. Rend le coup
     * enregistré : [move], ou celui déjà là à sa place (coup par défaut écrit par l'adversaire pendant une absence), que
     * l'appelant adopte. Un coup déjà enregistré n'est donc pas une erreur.
     */
    suspend fun submit(code: String, turn: Int, seat: Seat, move: OnlineTurn): Result<OnlineTurn>

    /**
     * Écrit [move], un tour vide, à la place de [seat], l'adversaire absent, pour le tour [turn]. Le serveur le refuse tant
     * que le temps du tour plus la marge ne sont pas écoulés (échec : l'appelant réessaie plus tard). Réussi aussi si le
     * coup de [seat] est déjà là (il est revenu à temps) : c'est alors le sien qu'on lira.
     */
    suspend fun submitDefault(code: String, turn: Int, seat: Seat, move: OnlineTurn): Result<Unit>

    /** Clap! de [seat] au tour [turn] (match misé) ; refusé par le serveur s'il n'est plus possible. */
    suspend fun clap(code: String, seat: Seat, turn: Int): Result<Unit> = Result.failure(OnlineMatchException(OnlineError.NETWORK))

    /** Le coup de [seat] pour le tour [turn], dès qu'il est lisible (après l'envoi du sien). */
    suspend fun awaitTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn>

    /**
     * Le coup de [seat] pour le tour [turn] s'il est déjà enregistré, null sinon ; sans attendre (reprise d'une partie).
     * Le coup adverse n'est lisible qu'après l'envoi du sien pour ce tour.
     */
    suspend fun fetchTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn?>

    /** Réclame la victoire au tour [turn] : l'adversaire n'a pas joué dans le délai. */
    suspend fun claim(code: String, turn: Int): Result<Unit>

    /**
     * Quitte la partie. Sur un match misé en cours, la fin porte `endTurn` : 6 si le dernier tour est ouvert (les deux
     * coups du tour 5 existent, le bonus de mise est dû), 5 sinon.
     */
    suspend fun abandon(code: String): Result<Unit>

    /**
     * Enregistre une fin calculée pareil des deux côtés au tour [turn] : [EndReason.SCORE] (dernier tour) ou
     * [EndReason.INVALID_MOVE] (les deux coups du tour sont arrivés). Le tour permet aux règles de vérifier que les coups existent.
     */
    suspend fun finish(code: String, turn: Int, end: MatchEnd): Result<Unit>

    /** Signale une désynchronisation au tour [turn] : le match se termine sans vainqueur. */
    suspend fun markDesync(code: String, turn: Int): Result<Unit>
}
