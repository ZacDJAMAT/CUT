package com.saturne.cut.data.local

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Définition de combat d'une carte de la base, lue dans les stats précalculées (CineClap/03-stats/calcul-stats.md).
 * Renvoie null sans stats : base non traitée par `apply_card_stats.py`. Une mythique a ses stats (coût de son équivalent + 1) mais
 * pas encore sa capacité (CineClap/02-regles/mythiques.md).
 * La base ne distingue pas encore acteur et réalisateur : [personRole] dit lequel jouer pour une personne.
 * L'identifiant de combat est `c<id de la base>`.
 */
fun CardEntity.toBattleDef(personRole: CardKind = CardKind.ACTOR): CardDef? {
    require(personRole.isPerson) { "personRole doit être ACTOR ou DIRECTOR : $personRole" }
    val cardCost = cost ?: return null
    val rarity = CardRarity.entries[rarityId - 1]
    val battleId = "c$id"
    return if (mediaType == MediaTypeCode.PERSON) {
        val bonus = (if (personRole == CardKind.ACTOR) actorBonus else directorBonus) ?: return null
        PersonDef(battleId, title, rarity, cardCost, personRole, bonus)
    } else {
        val kind = if (mediaType == MediaTypeCode.MOVIE) CardKind.MOVIE else CardKind.SERIES
        FilmDef(battleId, title, rarity, cardCost, kind, atk ?: return null, pv ?: return null)
    }
}
