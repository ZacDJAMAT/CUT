package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.wallet.DuplicateReward

/** Cartes jamais possédées d'un pack et billets de chacun de ses doublons. */
internal class PackOwnership(val newCardIds: Set<String>, val duplicateRewards: Map<String, Int>)

/**
 * Cartes nouvelles du pack et billets de chacun de ses doublons, calculés sans rien écrire (avant la découpe du sachet).
 * Un doublon est une carte déjà possédée ; un pack de départ n'en rapporte jamais.
 */
internal suspend fun CollectionRepository.packOwnership(pack: BoosterPackResult, isStarter: Boolean): PackOwnership {
    val owned = getOwnedCountsForIds(pack.cards.map { it.id })
    val (known, unknown) = pack.cards.partition { (owned[it.id] ?: 0) > 0 }
    val rewards = if (isStarter) emptyMap() else known.associate { it.id to DuplicateReward.billets(it.rarity) }
    // « Nouvelle » : jamais possédée, et jamais en même temps que « doublon »
    return PackOwnership(newCardIds = unknown.mapTo(HashSet()) { it.id }, duplicateRewards = rewards)
}

/**
 * Plus de pack à ouvrir : aucune carte n'est tirée. L'écran garde un sachet décoratif, sans contenu, avec les boutons
 * grisés et le temps avant le prochain pack.
 */
internal fun PackOpeningUiState.recharging() = copy(
    phase = PackPhase.RECHARGING,
    currentPack = null,
    revealPack = null,
    bundleSize = 1,
    preparingBundle = false,
    currentCardIndex = 0,
    isAutoSkipping = false,
    starterPackNumber = null,
)

internal fun PackOpeningUiState.withNewPack(pack: BoosterPackResult, ownership: PackOwnership, starterPackNumber: Int?) = copy(
    phase = PackPhase.SEALED_PACK,
    currentPack = pack,
    currentCardIndex = 0,
    isAutoSkipping = false,
    billetsBeforePack = 0,
    starterPackNumber = starterPackNumber,
).withSinglePack(pack, ownership)

/** Le sachet du premier plan s'ouvre seul (pack neuf, ou groupe abandonné avant la découpe). */
internal fun PackOpeningUiState.withSinglePack(pack: BoosterPackResult, ownership: PackOwnership) = copy(
    bundleSize = 1,
    revealPack = pack,
    preparingBundle = false,
    newCardIdsInCurrentPack = ownership.newCardIds,
    duplicateRewards = ownership.duplicateRewards,
)

/** Groupe prêt : la découpe ouvrira tous ses packs ; le jeton demande à l'écran d'approcher le sachet. */
internal fun PackOpeningUiState.withBundle(bundle: PreparedBundle) =
    withBundleContents(bundle.size, bundle.revealPack, bundle.ownership).copy(bundleRequest = bundleRequest + 1)

/** Contenu d'un groupe de [size] packs : ce que montrent la lumière, la révélation et le bilan. */
internal fun PackOpeningUiState.withBundleContents(size: Int, revealPack: BoosterPackResult, ownership: PackOwnership) = copy(
    bundleSize = size,
    revealPack = revealPack,
    preparingBundle = false,
    newCardIdsInCurrentPack = ownership.newCardIds,
    duplicateRewards = ownership.duplicateRewards,
)

/** Carte suivante de la pile, ou le récapitulatif après la dernière. */
internal fun PackOpeningUiState.nextCardOrSummary(): PackOpeningUiState {
    val pack = revealPack ?: return this
    val nextIndex = currentCardIndex + 1
    return if (nextIndex < pack.cards.size) {
        copy(currentCardIndex = nextIndex)
    } else {
        copy(phase = PackPhase.SUMMARY, isAutoSkipping = false)
    }
}

/** Saut au récapitulatif : pendant la révélation, les cartes restantes sont éjectées (animation) ; sinon, tout de suite. */
internal fun PackOpeningUiState.skippedToSummary(): PackOpeningUiState =
    if (phase == PackPhase.CARD_REVEAL) copy(isAutoSkipping = true) else copy(phase = PackPhase.SUMMARY)
