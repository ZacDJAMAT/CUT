package com.saturne.cut.ui.screens.battle

import androidx.compose.runtime.Immutable
import com.saturne.cut.domain.battle.fixtures.RoomInfo
import com.saturne.cut.domain.battle.model.*

/** Nature d'une ligne du récapitulatif : sert à choisir une icône (jamais la couleur seule). */
enum class RecapKind { YOUR_PLAY, OPPONENT_PLAY, NO_COMBAT, DAMAGE_DEALT, DAMAGE_TAKEN, FLOP, CAPTURE, INFO }

@Immutable
data class RecapLine(val kind: RecapKind, val text: String)

@Immutable
data class RecapRoom(
    val roomIndex: Int,
    val title: String,
    val lines: List<RecapLine>,
    /** « Dégâts infligés 5 · subis 2 », null si aucun dégât. */
    val damageSummary: String?,
    /** Bilan de la salle à la fin du tour : « Vous menez 9 PV à 6 ». */
    val standing: String,
    /** UNE ligne par salle : « Salle 1 : vous menez 9 PV à 6 ». Toujours affichée ; les détails ([lines]) sont repliés. */
    val bilan: String = "",
    /** Faux : rien ne s'est passé dans cette salle ce tour (aucune ligne de détail à déplier). */
    val hasEvents: Boolean = lines.isNotEmpty(),
)

@Immutable
data class TurnRecap(
    val turn: Int,
    val title: String,
    /** Phrase générale (Acte I sans combat), null sinon. */
    val intro: String?,
    val rooms: List<RecapRoom>,
    /** Ce qui arrive ensuite (salle révélée au début du tour suivant). */
    val footer: List<String>,
)

/** Totaux de PV d'une salle à la fin du tour, du point de vue du joueur. */
data class RoomStanding(val myPv: Int, val theirPv: Int)

/**
 * Met en phrases les événements ordonnés d'un tour, du point de vue du joueur (camp A). PUR : aucune règle ici,
 * chaque phrase décrit un événement déjà produit par le moteur.
 * Les événements postérieurs à [TurnStarted] (début du tour suivant) ne servent qu'au pied de page.
 */
object TurnRecapBuilder {
    fun build(
        turn: Int,
        events: List<BattleEvent>,
        names: Map<Int, String>,
        roomLabels: List<String>,
        standings: List<RoomStanding>,
        config: BattleConfig,
    ): TurnRecap {
        fun n(id: Int) = names[id] ?: "une carte"
        val roomCount = maxOf(roomLabels.size, standings.size)
        val lines = Array(roomCount) { ArrayList<RecapLine>() }
        val dealt = IntArray(roomCount)
        val taken = IntArray(roomCount)
        val footer = ArrayList<String>()
        var actOneSkips = 0
        var nextTurn = false

        for (e in events) {
            if (e is TurnStarted) { nextTurn = true; continue }
            if (nextTurn) {
                if (e is RoomRevealed) {
                    val info = RoomInfo.of(e.effect, config.roomValues)
                    footer += "Au tour ${turnOfReveal(e.roomIndex, config)}, la salle ${e.roomIndex + 1} est révélée : ${info.cinemaName}. " +
                        info.effectText.removePrefix("${info.cinemaName} : ").replaceFirstChar { it.uppercase() }
                }
                continue
            }
            when (e) {
                is CardPlaced -> lines.getOrNull(e.roomIndex)?.add(
                    if (e.side == Side.A) RecapLine(RecapKind.YOUR_PLAY, "Vous posez ${n(e.instanceId)}.")
                    else RecapLine(RecapKind.OPPONENT_PLAY, "L'adversaire pose ${n(e.instanceId)}."),
                )
                is CombatSkipped -> when (e.reason) {
                    CombatSkipReason.ACT_ONE -> actOneSkips++
                    CombatSkipReason.DRIVE_IN ->
                        lines.getOrNull(e.roomIndex)?.add(RecapLine(RecapKind.NO_COMBAT, "Drive-in : aucun combat dans cette salle."))
                }
                is DamageDealt -> {
                    val spare = if (e.lost > 0) " (${e.lost} sans effet)" else ""
                    if (e.attacker == Side.A) {
                        if (e.roomIndex in dealt.indices) dealt[e.roomIndex] += e.amount
                        lines.getOrNull(e.roomIndex)?.add(RecapLine(RecapKind.DAMAGE_DEALT, "Vous infligez ${e.amount} dégâts à ${n(e.targetInstanceId)}$spare."))
                    } else {
                        if (e.roomIndex in taken.indices) taken[e.roomIndex] += e.amount
                        lines.getOrNull(e.roomIndex)?.add(RecapLine(RecapKind.DAMAGE_TAKEN, "${n(e.targetInstanceId)} subit ${e.amount} dégâts de l'adversaire$spare."))
                    }
                }
                is CardFlopped -> lines.getOrNull(e.roomIndex)?.add(
                    RecapLine(
                        RecapKind.FLOP,
                        if (e.side == Side.A) "FLOP : votre ${n(e.instanceId)} garde sa place mais ne compte plus."
                        else "FLOP : ${n(e.instanceId)} (adversaire) garde sa place mais ne compte plus.",
                    ),
                )
                // Règles §7 : la capture n'a lieu qu'à la fin du dernier tour. Le moteur n'émet RoomCaptured qu'à ce moment ;
                // on ne le raconte pas avant, quoi qu'il arrive.
                is RoomCaptured -> if (turn >= config.turns) lines.getOrNull(e.roomIndex)?.add(
                    RecapLine(
                        RecapKind.CAPTURE,
                        when (e.winner) {
                            Side.A -> "Salle prise par vous (${e.pvA} PV contre ${e.pvB})."
                            Side.B -> "Salle prise par l'adversaire (${e.pvB} PV contre ${e.pvA})."
                            null -> "Égalité de PV (${e.pvA}) : personne ne prend la salle."
                        },
                    ),
                )
                else -> Unit
            }
        }

        val intro = if (actOneSkips > 0) "Acte I : pas de combat avant le tour ${config.combatStartTurn}. On prépare le terrain." else null
        val rooms = List(roomCount) { i ->
            val roomLines = lines[i].toList()
            RecapRoom(
                roomIndex = i,
                title = "Salle ${i + 1} · ${roomLabels.getOrElse(i) { "?" }}",
                lines = roomLines,
                damageSummary = if (dealt[i] + taken[i] > 0 || roomLines.any { it.kind == RecapKind.DAMAGE_DEALT || it.kind == RecapKind.DAMAGE_TAKEN }) {
                    "Dégâts infligés ${dealt[i]} · subis ${taken[i]}"
                } else null,
                standing = standings.getOrNull(i)?.let(::standingText) ?: "",
                bilan = standings.getOrNull(i)?.let { bilanText(i, it) } ?: "",
            )
        }
        return TurnRecap(turn, "Tour $turn · ce qui s'est passé", intro, rooms, footer)
    }

    private fun turnOfReveal(roomIndex: Int, config: BattleConfig): Int = config.roomRevealTurns.getOrElse(roomIndex) { 0 }

    internal fun bilanText(roomIndex: Int, s: RoomStanding): String = "Salle ${roomIndex + 1} : " + when {
        s.myPv > s.theirPv -> "vous menez ${s.myPv} PV à ${s.theirPv}"
        s.myPv < s.theirPv -> "l'adversaire mène ${s.theirPv} PV à ${s.myPv}"
        else -> "égalité ${s.myPv} PV partout"
    }

    internal fun standingText(s: RoomStanding): String = when {
        s.myPv > s.theirPv -> "Vous menez ${s.myPv} PV à ${s.theirPv}"
        s.myPv < s.theirPv -> "L'adversaire mène ${s.theirPv} PV à ${s.myPv}"
        else -> "Égalité ${s.myPv} PV partout"
    }
}
