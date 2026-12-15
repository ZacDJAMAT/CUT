package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import kotlin.random.Random

/**
 * Ce que l'IA imagine de l'adversaire. Elle ne connaît ni son deck ni sa main : seulement la structure de deck imposée
 * (composition-decks.md), les cartes déjà posées, le nombre de cartes en main et les cartes qu'un effet a montrées.
 * Les stats d'une carte imaginée sont celles d'une carte équilibrée de son coût (calcul-stats.md, sections 3 et 5).
 */
internal class OpponentModel(private val view: PlayerView) {
    /** Cartes encore imaginables : une par case de la structure, moins celles qu'expliquent les cartes déjà visibles. */
    private val unseen: List<CardDef> = run {
        val films = DeckStructure.FILM_MAX_COSTS.toMutableList()
        val persons = DeckStructure.PERSON_MAX_COSTS.toMutableList()
        val visible = view.rooms.flatMap { r -> r.theirs.map { it.card.def } } + view.knownOpponentCards.map { it.def }
        for (def in visible) {
            val slots = if (def is PersonDef) persons else films
            // La plus petite case qui accepte la carte ; un jeton n'en occupe pas
            if (def.cost > 0) slots.filter { it >= def.cost }.minOrNull()?.let { slots.remove(it) }
        }
        films.map { film(it) } + persons.map { person(it) }
    }

    /** [count] mains possibles, de la taille de la main adverse, les cartes montrées comprises. */
    fun sampleHands(count: Int, random: Random): List<List<CardInstance>> = List(count) { sampleWorld(random).first }

    /**
     * Un monde possible : une main adverse (les cartes montrées comprises) et une pioche, tirées parmi les cartes encore
     * imaginables. La pioche a la taille de la pioche adverse, ou moins s'il ne reste pas assez de cartes imaginables.
     */
    fun sampleWorld(random: Random): Pair<List<CardInstance>, List<CardInstance>> {
        val hidden = (view.opponentHandSize - view.knownOpponentCards.size).coerceAtLeast(0)
        val drawn = unseen.shuffled(random).take(hidden + view.opponentDeckSize).mapIndexed { i, def ->
            val role = if (def is PersonDef && random.nextBoolean()) def.copy(kind = CardKind.DIRECTOR) else def
            CardInstance(FIRST_ID + i, role)
        }
        return (view.knownOpponentCards + drawn.take(hidden)) to drawn.drop(hidden)
    }

    private fun film(cost: Int): CardDef {
        val i = cost.coerceIn(1, FILM_ATK.size) - 1
        return FilmDef("imagined-f$cost", "Carte imaginée", CardRarity.COMMON, cost, CardKind.MOVIE, FILM_ATK[i], FILM_PV[i])
    }

    private fun person(cost: Int): PersonDef =
        PersonDef("imagined-p$cost", "Personne imaginée", CardRarity.COMMON, cost, CardKind.ACTOR, PERSON_BONUS[cost.coerceIn(1, PERSON_BONUS.size) - 1])

    private companion object {
        /** Identifiants des cartes imaginées, loin de ceux des decks et des jetons. */
        const val FIRST_ID = 5_000
        val FILM_ATK = intArrayOf(6, 9, 14, 25, 40)
        val FILM_PV = intArrayOf(10, 15, 23, 30, 32)
        /** Entre le bonus d'acteur et celui de réalisateur du même coût. */
        val PERSON_BONUS = intArrayOf(4, 6, 7, 10, 13)
    }
}
