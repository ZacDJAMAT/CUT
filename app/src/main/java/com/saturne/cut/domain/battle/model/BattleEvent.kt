package com.saturne.cut.domain.battle.model

/** Événements ordonnés produits par le moteur ; l'UI les rejoue en animation. */
sealed interface BattleEvent

enum class DrawSkipReason { HAND_FULL, DECK_EMPTY }
enum class CombatSkipReason { ACT_ONE, DRIVE_IN }

data class TurnStarted(val turn: Int) : BattleEvent
data class EnergySet(val side: Side, val energy: Int) : BattleEvent
data class CardDrawn(val side: Side, val instanceId: Int) : BattleEvent
data class DrawSkipped(val side: Side, val reason: DrawSkipReason) : BattleEvent
data class RoomRevealed(val roomIndex: Int, val effect: RoomEffect) : BattleEvent
data class CardPlaced(val side: Side, val instanceId: Int, val roomIndex: Int, val seat: Int) : BattleEvent
data class CardsRevealed(val turn: Int) : BattleEvent

/** Stats effectives d'un film/série vivant après auras : [maxPv] sans les dégâts, [damage] déjà subis. */
data class AuraComputed(
    val roomIndex: Int, val side: Side, val instanceId: Int, val atk: Int, val maxPv: Int, val damage: Int,
) : BattleEvent

data class CombatSkipped(val roomIndex: Int, val reason: CombatSkipReason) : BattleEvent

/** [amount] = dégâts réellement infligés ; [lost] = part perdue (surplus ou plafond de salle). */
data class DamageDealt(
    val roomIndex: Int, val attacker: Side, val targetInstanceId: Int, val amount: Int, val lost: Int,
) : BattleEvent

data class CardFlopped(val side: Side, val instanceId: Int, val roomIndex: Int) : BattleEvent

/**
 * [bonusPvA]/[bonusPvB] : part des PV de capture venant des réalisateurs (plafonnée aux PV effectifs de chaque carte).
 */
data class RoomCaptured(
    val roomIndex: Int, val winner: Side?, val pvA: Int, val pvB: Int, val bonusPvA: Int, val bonusPvB: Int,
) : BattleEvent

data class GameEnded(val outcome: GameOutcome) : BattleEvent
