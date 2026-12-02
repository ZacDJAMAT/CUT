package com.saturne.cut.domain.collection

/** Calcul de la collection locale à partir de la collection du compte (fusion à la connexion, mises à jour distantes). */
object CollectionMerge {

    /**
     * Fusion à la première connexion de l'appareil : les cartes invitées deviennent la part de la nouvelle session,
     * les parts déjà présentes dans le compte s'y ajoutent.
     * La part invitée est [OwnedCard.localCount] : égale au total pour une vraie collection invitée, elle évite de compter
     * deux fois le compte si une fusion déjà écrite est rejouée (arrêt de l'app avant l'enregistrement du propriétaire).
     * @return la collection locale complète ; les cartes invitées sont à envoyer (dirty)
     */
    fun mergeGuest(guest: List<OwnedCard>, remote: List<RemoteCard>): List<OwnedCard> {
        val guestById = guest.associateBy { it.id }
        val remoteById = remote.associateBy { it.id }
        return (guestById.keys + remoteById.keys).mapNotNull { id ->
            val local = guestById[id]
            val distant = remoteById[id]
            val localCount = local?.localCount ?: 0
            val count = (distant?.totalCount ?: 0) + localCount
            val base = local ?: distant?.toOwnedCard()
            if (count <= 0 || base == null) return@mapNotNull null
            base.copy(
                count = count,
                localCount = localCount,
                acquiredAt = earliest(local?.acquiredAt, distant?.firstAt?.values),
                dirty = localCount > 0,
            )
        }
    }

    /**
     * Applique une carte reçue du compte pendant une session ouverte.
     * La part de cette session ne diminue jamais : le serveur peut renvoyer une valeur plus ancienne que la locale
     * (écriture pas encore arrivée), et une base restaurée peut connaître une part plus grande que la locale.
     * @return la carte à enregistrer ; null si elle n'a aucun exemplaire
     */
    fun applyRemote(local: OwnedCard?, remote: RemoteCard, sessionId: String): OwnedCard? {
        val localCount = maxOf(local?.localCount ?: 0, remote.counts[sessionId] ?: 0)
        val othersCount = remote.counts.filterKeys { it != sessionId }.values.sum()
        val count = othersCount + localCount
        if (count <= 0) return null
        val base = local ?: remote.toOwnedCard()
        return base.copy(
            count = count,
            localCount = localCount,
            acquiredAt = earliest(local?.acquiredAt, remote.firstAt.values),
            dirty = local?.dirty ?: false,
        )
    }

    /** Date d'obtention la plus ancienne connue ; 0 si aucune (donnée incohérente, ne doit pas arriver). */
    private fun earliest(local: Long?, remote: Collection<Long>?): Long =
        (listOfNotNull(local) + remote.orEmpty()).minOrNull() ?: 0L

    private fun RemoteCard.toOwnedCard() = OwnedCard(
        id = id,
        count = totalCount,
        localCount = 0,
        acquiredAt = 0L,
        mediaType = mediaType,
        rarityId = rarityId,
        notorietyScore = notorietyScore,
        title = title,
        releaseYear = releaseYear,
        dirty = false,
    )
}
