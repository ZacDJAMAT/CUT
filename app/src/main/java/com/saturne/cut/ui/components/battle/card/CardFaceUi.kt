package com.saturne.cut.ui.components.battle.card

import androidx.compose.runtime.Immutable
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.mythic.MythicIntroOverlay

enum class CardStatus { ALIVE, FLOP, PENDING }

/**
 * Bonus d'une personne : +[amount] de base à la statistique [stat] (ATK pour un acteur, PV pour un réalisateur)
 * de chaque film et série de la salle, multiplié par [multiplier] (×1, ×2, ×3). [active] faux : bonus désactivé (Film Muet).
 */
@Immutable
data class PersonBonusUi(
    val amount: Int,
    val multiplier: Int = 1,
    val stat: StatKind = StatKind.PV,
    val active: Boolean = true,
)

/**
 * Autocollant posé sur un film ou une série quand un bonus s'applique : [POPCORN] pour chaque partenaire de saga compté, [STAR] pour chaque
 * acteur lié (lien de casting), [MEGAPHONE] pour chaque réalisateur lié.
 */
enum class StickerKind { POPCORN, STAR, MEGAPHONE }

/** Modèle d'affichage d'une carte (rempli par le mapper de la phase 2, jamais par un composable). */
@Immutable
data class CardFaceUi(
    val id: String,
    val title: String,
    val posterPath: String?,
    val cost: Int,
    val kind: CardKind,
    val rarity: CardRarity,
    val atk: Int,
    val pv: Int,
    val pvMax: Int,
    val status: CardStatus = CardStatus.ALIVE,
    val personBonus: PersonBonusUi? = null,
    /** Dégâts qui viennent d'être subis (rejeu du tour uniquement) : chiffre flottant « −n ». 0 = rien. */
    val hitAmount: Int = 0,
    val atkBase: Int = atk,
    val costBase: Int = cost,
    /** Carte de la main : coût le plus bas parmi les salles quand l'une d'elles fait une remise ; null sinon. */
    val playCost: Int? = null,
    /** PV d'origine de la carte, sans bonus de salle ni aura : référence du chiffre de PV (vert au-dessus, rouge en dessous). */
    val pvBase: Int = pvMax,
    /** Dessinée par un vol (Cinéma Ambulant) : son siège reste vide à l'écran. */
    val inFlight: Boolean = false,
    /** Pose en attente qui remplace un flop (Doublure) : la face remplacée, montrée en coin sous la carte. */
    val covering: CardFaceUi? = null,
    /** Autocollants des bonus de saga et de casting appliqués à ce film ou cette série (en salle ou en attente de pose) ; vide en main et pour un flop. */
    val stickers: List<StickerKind> = emptyList(),
    /** Carte adverse cachée (Cassette retrouvée) : ni titre, ni stats, ni affiche. */
    val hidden: Boolean = false,
    /** Bonus gagnés à l'instant par une capacité mythique (rejeu du tour uniquement) : chiffres flottants « +n ATK » / « +n PV ». 0 = rien. */
    val boostAtk: Int = 0,
    val boostPv: Int = 0,
    /** Délai (ms) avant que ces bonus jaillissent : une vague qui traverse le plateau les fait apparaître carte après carte. */
    val boostDelayMillis: Int = 0,
    /** Temps figé (rejeu du tour uniquement) : la carte se couvre d'un verre vert et d'une pause quand l'onde de gel l'atteint. */
    val frozen: Boolean = false,
    /**
     * Jeu mortel (rejeu du tour uniquement) : instant (ms depuis le début de la scène) où le laser tire sur la carte et où elle éclate en pixels ;
     * 0 = pas visée. Elle n'est marquée flop qu'à l'image suivante.
     */
    val eliminatedAtMs: Int = 0,
    /**
     * Stats avant la capacité ou l'attaque qui vient de les changer (rejeu du tour uniquement) : la carte les garde affichées pendant
     * [statsDelayMillis], puis passe à [atk] et [pv] à l'instant où l'effet la touche. Null : la stat n'a pas bougé.
     */
    val atkBefore: Int? = null,
    val pvBefore: Int? = null,
    val statsDelayMillis: Int = 0,
    /** Carte dont la capacité mythique s'active à cet instant (rejeu du tour uniquement) : halo rouge qui pulse. */
    val spotlight: Boolean = false,
    /** Jeton qui vient d'être créé par une capacité (rejeu du tour uniquement) : il surgit avec un anneau rouge. */
    val spawned: Boolean = false,
    /** Carte déplacée par une capacité (rejeu uniquement) : salle d'origine moins salle d'arrivée, la carte glisse depuis son côté. 0 = pas déplacée. */
    val movedFrom: Int = 0,
    /** Mythique qui vient d'être révélée (rejeu du tour uniquement) : embrasement (flash, ondes de choc, braises). */
    val igniting: Boolean = false,
    /** Le pouvoir de la mythique agit en ce moment (voir `MythicPower`) : seul cas où ses flammes brûlent, avec la révélation et l'annonce de la capacité. */
    val powerActive: Boolean = false,
    /** Jeton Figurine (Produits dérivés) : pas d'affiche, la carte montre un stormtrooper sur fond d'espace ([FigurinePoster]). */
    val figurine: Boolean = false,
    /** Jeton Navet (Infiltration) : pas d'affiche, la carte montre le logo des Razzie Awards sur fond or ([NavetPoster]). */
    val navet: Boolean = false,
    /** Sans pellicule : la carte est immunisée aux effets de salle, un champ de force l'entoure tant qu'elle est en jeu. */
    val shielded: Boolean = false,
    /** Rejeu du tour uniquement : instant (ms depuis le début de la scène) où le champ de force se déploie ; 0 = déjà en place. */
    val shieldDelayMillis: Int = 0,
    /** Mythique en cours de présentation (rejeu du tour uniquement) : son siège reste vide, c'est la présentation qui la montre ([MythicIntroOverlay]). */
    val onStage: Boolean = false,
) {
    val damage: Int get() = (pvMax - pv).coerceAtLeast(0)
    val isPerson: Boolean get() = kind.isPerson
    /** Un acteur a son bonus d'ATK (ambre). Le réalisateur affiche un bonus de PV vert distinct. */
    val showsAtk: Boolean get() = kind != CardKind.DIRECTOR
    /** Seuls les films et séries ont une barre/badge de PV propre au bas de la carte. */
    val showsPv: Boolean get() = !kind.isPerson
}

/**
 * Carte liée (lien de casting ou autre film de la saga), affichée avec son affiche. [detail] : type (Film, Acteur...).
 * [location] : où elle se trouve dans la partie (« MAIN », « SALLE 1 », « DECK »...). [badges] : bonus qu'elle apporte, affichés avec les octogones ATK / PV.
 * [inDeck] : carte encore dans la pioche, affichée grisée et sans action.
 */
@Immutable
data class CastingLinkUi(
    val title: String,
    val posterPath: String?,
    val detail: String,
    val location: String? = null,
    val badges: List<LinkBadgeUi> = emptyList(),
    val inDeck: Boolean = false,
)

/** Bonus d'un lien : [value] d'ATK ou de PV (le signe « + » est ajouté à l'affichage). */
@Immutable
data class LinkBadgeUi(val kind: StatKind, val value: Int)

/**
 * Section Saga de la fiche. [atkPerPartner], [pvPerPartner] et [maxPartners] : la règle pour cette carte ; [bonusAtk] et [bonusPv] :
 * ce que les partenaires comptés donnent. [partners] : les autres films de la saga dans la partie (vide en main).
 */
@Immutable
data class SagaDetailUi(
    val name: String?,
    val atkPerPartner: Int,
    val pvPerPartner: Int,
    val maxPartners: Int,
    val bonusAtk: Int = 0,
    val bonusPv: Int = 0,
    val partners: List<CastingLinkUi> = emptyList(),
)

/** Contenu de la fiche détaillée (textes déjà formatés par le mapper : aucune règle ici). */
@Immutable
data class CardDetailUi(
    val face: CardFaceUi,
    val year: Int?,
    val atkBase: Int,
    val atkBonus: Int,
    /** PV max sans bonus de salle (valeur de base du film). */
    val pvBase: Int = face.pvMax,
    /** Ex. « Multiplicateur ×2 (dernier jour) », « Lien de casting : Nolan → Inception ». */
    val bonusLines: List<String> = emptyList(),
    val castingLinks: List<CastingLinkUi> = emptyList(),
    /** Non nul pour un film de saga. */
    val saga: SagaDetailUi? = null,
    /** Emplacement de la carte fiche : « MAIN » ou « SALLE n » ; nul si elle n'est pas en jeu. */
    val location: String? = null,
    /** Carte de base, sans dégâts ni bonus ni malus de salle : affichée quand on demande la carte initiale. */
    val baseFace: CardFaceUi = face,
    /** Non nul pour une carte mythique : son mythe et sa capacité. */
    val mythic: MythicDetailUi? = null,
)

/** Titre du mythe et capacité d'une carte mythique, déjà formatés. */
@Immutable
data class MythicDetailUi(
    val title: String?,
    val abilityName: String,
    val abilityText: String,
)

enum class CardSize(val widthDp: Float, val heightDp: Float) {
    HAND(88f, 126f),
    BOARD(58f, 74f),
    DETAIL(168f, 244f),
}
