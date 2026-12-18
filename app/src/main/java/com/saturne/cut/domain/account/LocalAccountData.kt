package com.saturne.cut.domain.account

/**
 * Avancement du tutoriel tel que le compte le garde (`users/{uid}`) : rang de l'étape (0 à 3, voir `TutorialStage`) et
 * packs de bienvenue ouverts (0 à 3). Les deux ne font que croître.
 */
data class AccountTutorialProgress(val stage: Int, val starterPacksOpened: Int) {
    /** Le plus avancé des deux, champ par champ. */
    fun max(other: AccountTutorialProgress) =
        AccountTutorialProgress(maxOf(stage, other.stage), maxOf(starterPacksOpened, other.starterPacksOpened))

    companion object {
        val NONE = AccountTutorialProgress(0, 0)
    }
}

/**
 * Ce que l'appareil garde d'un compte hors de la collection : decks et avancement du tutoriel. Effacé au changement de
 * compte, pour qu'un compte ne reparte jamais avec les données d'un autre ; le catalogue et les réglages restent.
 */
interface LocalAccountData {
    /** Efface les decks, l'avancement du tutoriel et les compteurs de pity. */
    suspend fun purge()

    /** Reprend l'avancement du compte, sans jamais reculer l'avancement local. */
    suspend fun adoptTutorialProgress(remote: AccountTutorialProgress)

    companion object {
        /** Rien à effacer ni à reprendre (tests de la collection seule). */
        val NONE = object : LocalAccountData {
            override suspend fun purge() = Unit
            override suspend fun adoptTutorialProgress(remote: AccountTutorialProgress) = Unit
        }
    }
}
