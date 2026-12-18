package com.saturne.cut.data.repository

import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.toBattleDef
import com.saturne.cut.data.local.toDeckCard
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.deck.DeckRules

/**
 * Deck prêt à jouer à partir des ids de ses cartes, des cartes lues dans le catalogue ([byId]) et des liens de casting
 * entre elles ([links] : id de la personne -> ids des films et séries liés) ; null s'il manque une carte ou des stats, ou
 * si le deck est incomplet ou hors structure.
 *
 * Partagé par le deck du joueur ([DeckRepository.toBattleDeck]) et par le combat en ligne ([OnlineDeckLoader]) : les deux
 * appareils d'un match doivent construire exactement les mêmes définitions, dans le même ordre (films puis personnes, par
 * coût puis id), sinon la donne tirée de la graine commune diverge.
 */
internal fun assembleBattleDeck(
    ids: List<Int>,
    byId: Map<Int, CardEntity>,
    links: Map<Int, List<Int>>,
    deckId: String,
    name: String,
): NamedDeck? {
    val entities = ids.mapNotNull { byId[it] }
    if (entities.size != ids.size || !DeckRules.layout(entities.mapNotNull { it.toDeckCard() }).isComplete) return null
    val defs = entities
        .sortedWith(compareBy({ it.mediaType == MediaTypeCode.PERSON }, { it.cost }, { it.id }))
        .map { it.toBattleDef(castingWorkIds = links[it.id].orEmpty()) ?: return null }
    return NamedDeck(deckId, name, tier = 0, cards = defs)
}
