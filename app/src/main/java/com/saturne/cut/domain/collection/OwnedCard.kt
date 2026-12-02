package com.saturne.cut.domain.collection

/**
 * Carte de la collection locale, avec son état de synchronisation.
 * @property count exemplaires possédés, tous appareils confondus
 * @property localCount exemplaires obtenus pendant la session de cet appareil (la part qu'il publie)
 * @property dirty [localCount] n'a pas encore été envoyé au compte
 */
data class OwnedCard(
    val id: String,
    val count: Int,
    val localCount: Int,
    val acquiredAt: Long,
    val mediaType: Int,
    val rarityId: Int,
    val notorietyScore: Double,
    val title: String,
    val releaseYear: Int?,
    val dirty: Boolean,
)

/**
 * Carte de la collection du compte. Chaque session (une connexion sur un appareil) écrit sa propre part,
 * jamais celle des autres : les écritures sont idempotentes et deux appareils ne se contredisent pas.
 * @property counts exemplaires par session
 * @property firstAt première obtention par session
 */
data class RemoteCard(
    val id: String,
    val counts: Map<String, Int>,
    val firstAt: Map<String, Long>,
    val mediaType: Int,
    val rarityId: Int,
    val notorietyScore: Double,
    val title: String,
    val releaseYear: Int?,
) {
    val totalCount: Int get() = counts.values.sum()
}
