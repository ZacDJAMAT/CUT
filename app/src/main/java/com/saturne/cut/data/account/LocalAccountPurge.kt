package com.saturne.cut.data.account

import android.content.Context
import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.local.TutorialPrefs
import com.saturne.cut.data.local.user.UserDatabase
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.LocalAccountData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Données de compte de l'appareil hors collection : les decks (base utilisateur), l'avancement du tutoriel et la pity. Ne touche ni
 * au catalogue, ni aux réglages du combat, ni aux préférences de session.
 */
class LocalAccountPurge(context: Context) : LocalAccountData {
    private val decks = UserDatabase.getDatabase(context).deckDao()
    private val tutorial = TutorialPrefs(context)
    private val gachaState = GachaStatePrefs(context)

    override suspend fun purge() = withContext(Dispatchers.IO) {
        decks.deleteAll()
        tutorial.reset()
        // La pity d'un compte ne passe pas à un autre
        gachaState.reset()
    }

    override suspend fun adoptTutorialProgress(remote: AccountTutorialProgress) = withContext(Dispatchers.IO) {
        tutorial.adopt(remote)
    }
}
