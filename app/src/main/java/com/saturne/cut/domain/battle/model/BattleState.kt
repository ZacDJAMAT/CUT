package com.saturne.cut.domain.battle.model

enum class Side {
    A, B;

    val opponent: Side get() = if (this == A) B else A
}

/** Carte posée sur un siège. Les dégâts sont persistants ; [flopped] est définitif. */
data class SeatedCard(
    val card: CardInstance,
    val damage: Int = 0,
    val flopped: Boolean = false,
    /** Tour de la pose (0 pour une carte posée hors partie, par exemple dans l'interface). */
    val placedTurn: Int = 0,
    /** Bonus ou malus d'ATK posé par une capacité mythique (Satire...), persistant. */
    val atkMod: Int = 0,
    /** Bonus ou malus de PV posé par une capacité mythique (Salaire égal, Soprano, Jurassic Park...), persistant. */
    val pvMod: Int = 0,
    /** Déplacée par une capacité : elle n'a pas été jouée dans cette salle. */
    val moved: Boolean = false,
    /** Tour à la fin duquel la carte était flop pour la première fois (0 : pas encore noté) ; départage la plus ancienne (Remake). */
    val floppedTurn: Int = 0,
)

data class RoomState(
    val index: Int,
    val effect: RoomEffect,
    val revealed: Boolean,
    val seatsA: List<SeatedCard>,
    val seatsB: List<SeatedCard>,
) {
    /** L'effet d'une salle n'est actif qu'une fois révélée (la pose à l'aveugle ignore l'effet). */
    val activeEffect: RoomEffect get() = if (revealed) effect else RoomEffect.NEUTRAL

    fun seats(side: Side): List<SeatedCard> = if (side == Side.A) seatsA else seatsB

    fun withSeats(side: Side, seats: List<SeatedCard>): RoomState =
        if (side == Side.A) copy(seatsA = seats) else copy(seatsB = seats)
}

/**
 * [bonusEnergy] : énergie en plus au prochain tour (Recette du jour). [globalAtkBonus] : ATK ajoutée à tous vos films
 * (Vague 3D, avec [globalPvBonus]). [seenOpponentCard] : instanceId de la carte adverse révélée par Premiers mots.
 */
data class PlayerState(
    val deck: List<CardInstance>,
    val hand: List<CardInstance>,
    val energy: Int,
    val bonusEnergy: Int = 0,
    val globalAtkBonus: Int = 0,
    val seenOpponentCard: Int? = null,
    /** PV ajoutés à tous vos films (Vague 3D). */
    val globalPvBonus: Int = 0,
    /** Rushes : cartes mises de côté en attendant le choix ; vide hors choix. */
    val rushes: List<CardInstance> = emptyList(),
)

enum class TurnPhase {
    /** Avant l'ouverture du tour suivant (après newGame ou une résolution). */
    IDLE,
    /** Tour ouvert, les joueurs préparent leur plan. */
    PLANNING,
    FINISHED,
}

data class BattleState(
    val turn: Int,
    val phase: TurnPhase,
    val playerA: PlayerState,
    val playerB: PlayerState,
    val rooms: List<RoomState>,
    val outcome: GameOutcome?,
    /** Prochain identifiant d'instance d'un jeton créé par une capacité. */
    val nextTokenId: Int = CardInstance.TOKEN_ID_START,
    /** Graine des mélanges en cours de partie (Reboot), tirée à [com.saturne.cut.domain.battle.engine.BattleEngine.newGame]. */
    val reshuffleSeed: Long = 0L,
) {
    /** Fuite de Scénario révélée : les deux mains sont à découvert jusqu'à la fin de la partie. */
    val handsExposed: Boolean get() = rooms.any { it.activeEffect == RoomEffect.SCRIPT_LEAK }

    fun player(side: Side): PlayerState = if (side == Side.A) playerA else playerB

    fun withPlayer(side: Side, p: PlayerState): BattleState =
        if (side == Side.A) copy(playerA = p) else copy(playerB = p)
}

/** Résultat des captures : [byRoom] vaut null pour une salle sans propriétaire (PV égaux). */
data class RoomCaptures(val byRoom: List<Side?>, val totalPvA: Int, val totalPvB: Int) {
    fun count(side: Side): Int = byRoom.count { it == side }
}

sealed interface GameOutcome {
    val captures: RoomCaptures

    data class Win(val winner: Side, override val captures: RoomCaptures) : GameOutcome
    data class Draw(override val captures: RoomCaptures) : GameOutcome
}
