package com.saturne.cut.ui.screens.packopening.components.reveal

import com.saturne.cut.domain.model.CardRarity

/**
 * Couleur du fond à symboles plein écran derrière la pile. Limité aux raretés visibles : les légendaires et les
 * mythiques n'ont pas de fond (choix de l'utilisateur), et un type fermé empêche d'en demander un par erreur.
 */
internal enum class RevealBackgroundStyle(val rarity: CardRarity) {
    COMMON(CardRarity.COMMON),
    RARE(CardRarity.RARE),
    EPIC(CardRarity.EPIC),
}

/**
 * Ce que le fond doit devenir. Les deux absences de fond se distinguent par leur sortie : devant une carte cachée, le
 * fond doit avoir disparu bien avant que sa séquence ne démarre, pour que celle-ci reste strictement inchangée ; à la
 * fin du pack ou au « PASSER », rien ne presse.
 */
internal sealed interface RevealBackgroundTarget {
    /** Fond aux couleurs de [style]. */
    data class Shown(val style: RevealBackgroundStyle) : RevealBackgroundTarget

    /** Une légendaire ou une mythique (même chemin pour les deux) arrive sur le dessus : sortie rapide. */
    data object HiddenCard : RevealBackgroundTarget

    /** Plus de carte, saut automatique ou hors révélation : sortie normale. */
    data object None : RevealBackgroundTarget
}

/** Style affiché, ou null si la cible est une absence de fond. */
internal val RevealBackgroundTarget.style: RevealBackgroundStyle?
    get() = (this as? RevealBackgroundTarget.Shown)?.style

/**
 * Rareté de la carte qui donne sa couleur au fond : la suivante dès que celle du dessus est éjectée, pour que le fondu
 * accompagne l'éjection ; null après la dernière carte.
 */
internal fun backgroundRarity(rarities: List<CardRarity>, currentIndex: Int, isEjecting: Boolean): CardRarity? =
    rarities.getOrNull(if (isEjecting) currentIndex + 1 else currentIndex)

/**
 * Fond à afficher pour la carte [topRarity] (null s'il n'y a plus de carte). Rien pendant le saut automatique : un seul
 * fondu de sortie plutôt qu'un défilé des couleurs des cartes passées. Les légendaires et les mythiques donnent la même
 * cible, pour rester indiscernables avant leur révélation.
 */
internal fun revealBackgroundTarget(topRarity: CardRarity?, autoSkipping: Boolean): RevealBackgroundTarget {
    if (autoSkipping) return RevealBackgroundTarget.None
    return when (topRarity) {
        null -> RevealBackgroundTarget.None
        CardRarity.COMMON -> RevealBackgroundTarget.Shown(RevealBackgroundStyle.COMMON)
        CardRarity.RARE -> RevealBackgroundTarget.Shown(RevealBackgroundStyle.RARE)
        CardRarity.EPIC -> RevealBackgroundTarget.Shown(RevealBackgroundStyle.EPIC)
        CardRarity.LEGENDARY, CardRarity.MYTHIC -> RevealBackgroundTarget.HiddenCard
    }
}
