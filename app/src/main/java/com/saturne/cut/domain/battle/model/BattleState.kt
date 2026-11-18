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

data class PlayerState(val deck: List<CardInstance>, val hand: List<CardInstance>, val energy: Int)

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
) {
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
