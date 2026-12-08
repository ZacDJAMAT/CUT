package com.saturne.cut.ui.screens.deck

import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.ui.components.battle.card.CardDetailUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CastingLinkUi
import com.saturne.cut.ui.components.battle.card.LinkBadgeUi
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.card.PersonBonusUi
import com.saturne.cut.ui.components.battle.card.SagaDetailUi
import com.saturne.cut.ui.components.battle.StatKind

internal const val DECK_LOCATION = "DECK"
internal const val LOCKED_LOCATION = "À DÉBLOQUER"

/** Face de combat d'une carte hors partie : ses stats de base, comme dans la main avant la pose. */
internal fun DeckCardItem.toFace(): CardFaceUi {
    val personStat = if (kind == CardKind.ACTOR) StatKind.ATK else StatKind.PV
    val value = bonus ?: 0
    val shownAtk = if (!kind.isPerson) atk ?: 0 else if (personStat == StatKind.ATK) value else 0
    val shownPv = if (!kind.isPerson) pv ?: 0 else if (personStat == StatKind.PV) value else 0
    return CardFaceUi(
        id = id.toString(), title = title, posterPath = posterPath, cost = rules.cost, kind = kind, rarity = rarity,
        atk = shownAtk, pv = shownPv, pvMax = shownPv,
        personBonus = if (kind.isPerson) PersonBonusUi(value, 1, personStat) else null,
    )
}

/** Une carte et sa définition de combat, pour composer sa fiche. */
internal data class DeckDetailEntry(val item: DeckCardItem, val def: CardDef, val year: Int?)

/**
 * La fiche de combat d'une carte pendant la construction d'un deck : sa capacité mythique, puis la saga et le casting qu'elle
 * trouve parmi les [companions] (les autres cartes du deck). Les bonus affichés viennent des règles du moteur.
 */
internal fun deckCardDetail(
    card: DeckDetailEntry,
    companions: List<DeckDetailEntry>,
    location: String?,
    config: BattleConfig,
): CardDetailUi {
    val def = card.def
    fun link(other: DeckDetailEntry, badges: List<LinkBadgeUi>) =
        CastingLinkUi(other.item.title, other.item.posterPath, other.item.kind.label, DECK_LOCATION, badges)

    fun castingBadge(person: PersonDef, film: FilmDef): LinkBadgeUi {
        val gain = person.bonus * AuraCalculator.multiplier(person, film, RoomEffect.NEUTRAL, 1, config)
        return LinkBadgeUi(if (person.kind == CardKind.ACTOR) StatKind.ATK else StatKind.PV, gain)
    }

    val casting = companions.mapNotNull { other ->
        val otherDef = other.def
        when {
            def is FilmDef && otherDef is PersonDef && def.id in otherDef.castingLinks -> link(other, listOf(castingBadge(otherDef, def)))
            def is PersonDef && otherDef is FilmDef && otherDef.id in def.castingLinks -> link(other, listOf(castingBadge(def, otherDef)))
            else -> null
        }
    }
    val saga = (def as? FilmDef)?.takeIf { it.sagaId != null }?.let { film ->
        val values = config.sagaValues
        val partners = companions.filter { (it.def as? FilmDef)?.sagaId == film.sagaId }
        SagaDetailUi(
            film.sagaName, values.atkFor(film.cost), values.pvFor(film.cost), values.maxPartners,
            partners = partners.mapIndexed { index, partner ->
                val badges = if (index >= values.maxPartners) emptyList() else {
                    listOf(LinkBadgeUi(StatKind.ATK, values.atkFor(film.cost)), LinkBadgeUi(StatKind.PV, values.pvFor(film.cost)))
                }
                link(partner, badges)
            },
        )
    }
    val face = card.item.toFace()
    val mythic = (def as? FilmDef)?.let { film -> film.ability?.let { MythicDetailUi(film.mythicTitle, it.label, it.text) } }
    return CardDetailUi(
        face, card.year,
        atkBase = if (def is PersonDef) def.bonus else face.atk, atkBonus = 0,
        castingLinks = casting, saga = saga, location = location, mythic = mythic,
    )
}
