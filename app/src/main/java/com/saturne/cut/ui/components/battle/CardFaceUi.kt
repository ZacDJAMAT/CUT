package com.saturne.cut.ui.components.battle

import androidx.compose.runtime.Immutable
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

enum class CardStatus { ALIVE, FLOP, PENDING }

/**
 * Bonus d'une personne : +[amount] de base à la statistique [stat] (ATK pour un acteur, PV pour un réalisateur)
 * de chaque film et série de la salle, multiplié par [multiplier] (×1, ×2, ×3). [active] faux : bonus désactivé (Film Muet).
 */
@Immutable
data class PersonBonusUi(val amount: Int, val multiplier: Int = 1, val stat: StatKind = StatKind.PV, val active: Boolean = true)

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
    /** PV d'origine de la carte, sans bonus de salle ni aura : référence du chiffre de PV (vert au-dessus, rouge en dessous). */
    val pvBase: Int = pvMax,
) {
    val damage: Int get() = (pvMax - pv).coerceAtLeast(0)
    val isPerson: Boolean get() = kind.isPerson
    /** Un acteur a son bonus d'ATK (ambre). Le réalisateur affiche un bonus de PV vert distinct. */
    val showsAtk: Boolean get() = kind != CardKind.DIRECTOR
    /** Seuls les films et séries ont une barre/badge de PV propre au bas de la carte. */
    val showsPv: Boolean get() = !kind.isPerson
}

/** Lien de casting affiché avec l'affiche de l'œuvre ou de la personne liée (texte formaté par le mapper). */
@Immutable
data class CastingLinkUi(val title: String, val posterPath: String?, val detail: String)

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
    /** Carte de base, sans dégâts ni bonus ni malus de salle : affichée quand on demande la carte initiale. */
    val baseFace: CardFaceUi = face,
)

enum class CardSize(val widthDp: Float, val heightDp: Float) {
    HAND(88f, 126f),
    BOARD(58f, 74f),
    DETAIL(168f, 244f),
}
