package com.saturne.cut.domain.battle.model

/** Événements ordonnés produits par le moteur ; l'UI les rejoue en animation. */
sealed interface BattleEvent

enum class DrawSkipReason { DECK_EMPTY }
enum class CombatSkipReason { ACT_ONE, DRIVE_IN, TEMPS_FIGE, MATINEE }

data class TurnStarted(val turn: Int) : BattleEvent
data class EnergySet(val side: Side, val energy: Int) : BattleEvent
data class CardDrawn(val side: Side, val instanceId: Int) : BattleEvent
data class DrawSkipped(val side: Side, val reason: DrawSkipReason) : BattleEvent
data class RoomRevealed(val roomIndex: Int, val effect: RoomEffect) : BattleEvent
data class CardPlaced(val side: Side, val instanceId: Int, val roomIndex: Int, val seat: Int) : BattleEvent
data class CardsRevealed(val turn: Int) : BattleEvent

/** L'effet d'une salle agit (précède ses effets) ; [side] : le seul camp qui en profite, null s'il touche les deux. */
data class RoomTriggered(val roomIndex: Int, val effect: RoomEffect, val side: Side? = null) : BattleEvent

/** Stats effectives d'un film/série vivant après auras : [maxPv] sans les dégâts, [damage] déjà subis. */
data class AuraComputed(
    val roomIndex: Int, val side: Side, val instanceId: Int, val atk: Int, val maxPv: Int, val damage: Int,
) : BattleEvent

data class CombatSkipped(val roomIndex: Int, val reason: CombatSkipReason) : BattleEvent

/** [amount] = dégâts réellement infligés ; [lost] = part perdue (surplus ou plafond de salle). */
data class DamageDealt(
    val roomIndex: Int, val attacker: Side, val targetInstanceId: Int, val amount: Int, val lost: Int,
    /** Instance de la carte dont la capacité a infligé ces dégâts, [ROOM_SOURCE] pour un effet de salle ; null pour un combat. */
    val source: Int? = null,
) : BattleEvent {
    companion object {
        const val ROOM_SOURCE = -1
    }
}

data class CardFlopped(val side: Side, val instanceId: Int, val roomIndex: Int) : BattleEvent

/** Une capacité mythique « à la révélation » se déclenche (précède ses effets). */
data class AbilityTriggered(
    val side: Side, val instanceId: Int, val roomIndex: Int, val ability: MythicAbility,
) : BattleEvent

/** Modificateurs persistants d'un siège après une capacité (valeurs absolues). */
data class SeatModified(
    val roomIndex: Int, val side: Side, val instanceId: Int, val atkMod: Int, val pvMod: Int,
) : BattleEvent

/** Une carte change de salle (Trucage, Raccord invisible) ; elle prend le dernier siège de la salle d'arrivée. */
data class CardMoved(val side: Side, val instanceId: Int, val fromRoom: Int, val toRoom: Int) : BattleEvent

/** Une capacité avait une cible mais n'a rien pu faire (Trucage ou Raccord invisible sans siège libre) : la carte [targetInstanceId] de [side] reste en place en salle [roomIndex]. */
data class AbilityFizzled(val side: Side, val targetInstanceId: Int, val roomIndex: Int) : BattleEvent

/** Une carte quitte le plateau pour de bon (Entracte : les suivantes avancent ; Doublure : la remplaçante prend son siège). */
data class CardRemoved(val side: Side, val instanceId: Int, val roomIndex: Int) : BattleEvent

/** Une carte flop revit sur son siège (Remake) avec [damage] dégâts. */
data class CardRevived(val side: Side, val instanceId: Int, val roomIndex: Int, val damage: Int) : BattleEvent

/** Reboot : les cartes [instanceIds] de la main de [side] retournent dans son deck ; les pioches suivent. */
data class HandRebooted(val side: Side, val instanceIds: List<Int>) : BattleEvent

/** Piratage : la carte [instanceId] passe de la main de [from] à celle de son adversaire. */
data class CardStolen(val from: Side, val instanceId: Int) : BattleEvent

/** Rushes : [side] doit choisir parmi les cartes [instanceIds] de sa pioche. */
data class RushesOffered(val side: Side, val instanceIds: List<Int>) : BattleEvent

/** Jeton créé sur le plateau ([flopped] pour un Navet). */
data class TokenCreated(val side: Side, val roomIndex: Int, val card: CardInstance, val flopped: Boolean) : BattleEvent

/** Nouveau total d'ATK globale du camp (Vague 3D). */
data class GlobalBonusChanged(val side: Side, val atk: Int, val pv: Int) : BattleEvent

/** Énergie supplémentaire accordée au prochain tour (Recette du jour). */
data class BonusEnergyGained(val side: Side, val amount: Int) : BattleEvent

/** [viewer] voit la carte adverse [instanceId] (Premiers mots). */
data class OpponentCardSeen(val viewer: Side, val instanceId: Int) : BattleEvent

/**
 * [bonusPvA]/[bonusPvB] : part des PV de capture venant des réalisateurs (plafonnée aux PV effectifs de chaque carte).
 */
data class RoomCaptured(
    val roomIndex: Int, val winner: Side?, val pvA: Int, val pvB: Int, val bonusPvA: Int, val bonusPvB: Int,
    /** Box-office : la salle s'est jouée à l'ATK ([atkA] contre [atkB]) et non aux PV. */
    val byAtk: Boolean = false, val atkA: Int = 0, val atkB: Int = 0,
) : BattleEvent

data class GameEnded(val outcome: GameOutcome) : BattleEvent
