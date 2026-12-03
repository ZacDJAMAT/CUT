package com.saturne.cut.data.local

import com.saturne.cut.domain.battle.fixtures.CardVisual
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.deck.BuilderCard
import com.saturne.cut.domain.deck.DeckCard

/** Identifiant de combat d'une carte de la base : `c<id de la base>`. */
fun battleId(cardId: Int): String = "c$cardId"

/** Capacité de chaque mythique, par id de la base (CineClap/02-regles/mythiques.md). */
private val MYTHIC_ABILITIES: Map<Int, MythicAbility> = mapOf(
    20402 to MythicAbility.PORTE_FERMEE,
    20403 to MythicAbility.PETIT_BUDGET,
    20404 to MythicAbility.INFILTRATION,
    20405 to MythicAbility.PERFORMANCE_CAPTUREE,
    20406 to MythicAbility.DEUX_ACTEURS_UN_ROLE,
    20407 to MythicAbility.PRODUITS_DERIVES,
    20408 to MythicAbility.TEMPS_FIGE,
    20409 to MythicAbility.VAGUE_3D,
    20410 to MythicAbility.CAP_DU_MILLIARD,
    20411 to MythicAbility.SCENE_POST_GENERIQUE,
    20412 to MythicAbility.TROIS_DIMENSIONS,
    20413 to MythicAbility.FIN_DU_STOP_MOTION,
    20414 to MythicAbility.SORTIE_ESTIVALE,
    20415 to MythicAbility.RACCORD_INVISIBLE,
    20416 to MythicAbility.ILS_GRANDISSENT,
    20417 to MythicAbility.SACRE,
    20418 to MythicAbility.SEPT_NAINS,
    20419 to MythicAbility.TRUCAGE,
    20420 to MythicAbility.SANS_PELLICULE,
    20421 to MythicAbility.CHOISIS_TON_HISTOIRE,
    20422 to MythicAbility.CASSETTE_RETROUVEE,
    20423 to MythicAbility.SANS_TRUCAGE,
    20424 to MythicAbility.RECETTE_DU_JOUR,
    20425 to MythicAbility.IMAGE_PAR_IMAGE,
    20426 to MythicAbility.FLOP_CULTE,
    20427 to MythicAbility.PREMIERS_MOTS,
    20428 to MythicAbility.RATTRAPAGE,
    20429 to MythicAbility.DIRECT_PLANETAIRE,
    20430 to MythicAbility.JEU_MORTEL,
    20431 to MythicAbility.SATIRE,
    20432 to MythicAbility.SALAIRE_EGAL,
    20433 to MythicAbility.DETRONER_LES_RESEAUX,
    20434 to MythicAbility.VISION_DAUTEUR,
    20435 to MythicAbility.TOUT_D_UN_COUP,
    20436 to MythicAbility.CHAQUE_SECONDE_COMPTE,
    20437 to MythicAbility.PRIME_TIME,
    20438 to MythicAbility.PUBLIC_EN_DIRECT,
    20439 to MythicAbility.SAISON_EVENEMENT,
    20440 to MythicAbility.CLIFFHANGER,
)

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
        FilmDef(
            defId, title, rarity, cardCost, kind, atk ?: return null, pv ?: return null, sagaId, sagaName,
            MYTHIC_ABILITIES[id], mythicTitle, mythicDescription, releaseYear,
        )
    }
}

/** Type de la carte, une personne jouant sa spécialité de la base (acteur si inconnue). */
fun CardEntity.cardKind(): CardKind = when (mediaType) {
    MediaTypeCode.MOVIE -> CardKind.MOVIE
    MediaTypeCode.TV -> CardKind.SERIES
    else -> if (personRole == PersonRoleCode.DIRECTOR) CardKind.DIRECTOR else CardKind.ACTOR
}

/** La carte vue par les règles de deck ; null sans coût (base sans stats). */
fun CardEntity.toDeckCard(): DeckCard? = cost?.let {
    DeckCard(id, isPerson = mediaType == MediaTypeCode.PERSON, cost = it, isMythic = rarityId - 1 == CardRarity.MYTHIC.ordinal)
}

/** La carte vue par le constructeur automatique, une personne jouant sa spécialité ; null sans coût. */
fun CardEntity.toBuilderCard(castingWorkIds: Collection<Int> = emptyList()): BuilderCard? {
    val deckCard = toDeckCard() ?: return null
    val director = cardKind() == CardKind.DIRECTOR
    return BuilderCard(
        deckCard, atk = atk ?: 0, pv = pv ?: 0, bonus = (if (director) directorBonus else actorBonus) ?: 0,
        isDirector = director, sagaId = sagaId, linkedWorks = castingWorkIds.toHashSet(),
    )
}

fun CardEntity.toVisual(): CardVisual = CardVisual(title, imagePath, releaseYear, cardKind(), tmdbId)
