package com.saturne.cut.data.local

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Identifiant de combat d'une carte de la base : `c<id de la base>`. */
fun battleId(cardId: Int): String = "c$cardId"

/**
 * Définition de combat d'une carte de la base, lue dans les stats précalculées (CineClap/03-stats/calcul-stats.md).
 * Renvoie null sans stats : base non traitée par `apply_card_stats.py`. Une mythique a ses stats (coût de son équivalent + 1)
 * mais pas encore sa capacité (CineClap/02-regles/mythiques.md).
 * Une personne joue [personRole] si fourni, sinon sa spécialité de la base (`person_role`), sinon acteur.
 * [castingWorkIds] : ids (de la base) des films et séries de son deck avec lesquels elle a un lien de casting réel
 * (voir [CardDao.linksAmong]) ; ignoré pour un film ou une série.
 */
fun CardEntity.toBattleDef(personRole: CardKind? = null, castingWorkIds: Collection<Int> = emptyList()): CardDef? {
    require(personRole == null || personRole.isPerson) { "personRole doit être ACTOR ou DIRECTOR : $personRole" }
    val cardCost = cost ?: return null
    val rarity = CardRarity.entries[rarityId - 1]
    val defId = battleId(id)
    return if (mediaType == MediaTypeCode.PERSON) {
        val role = personRole ?: if (this.personRole == PersonRoleCode.DIRECTOR) CardKind.DIRECTOR else CardKind.ACTOR
        val bonus = (if (role == CardKind.ACTOR) actorBonus else directorBonus) ?: return null
        PersonDef(defId, title, rarity, cardCost, role, bonus, castingWorkIds.mapTo(HashSet()) { battleId(it) })
    } else {
        val kind = if (mediaType == MediaTypeCode.MOVIE) CardKind.MOVIE else CardKind.SERIES
        FilmDef(defId, title, rarity, cardCost, kind, atk ?: return null, pv ?: return null, sagaId, sagaName)
    }
}
