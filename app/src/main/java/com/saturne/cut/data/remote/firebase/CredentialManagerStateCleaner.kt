package com.saturne.cut.data.remote.firebase

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import com.saturne.cut.domain.account.CredentialStateCleaner

/**
 * Oublie le compte Google retenu par Credential Manager : après une déconnexion, la connexion suivante
 * repropose le choix du compte. Le contexte de l'application suffit, aucune fenêtre n'est affichée.
 */
class CredentialManagerStateCleaner(context: Context) : CredentialStateCleaner {

    private val credentialManager = CredentialManager.create(context.applicationContext)

    override suspend fun clear() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: ClearCredentialException) {
            // Toléré : la session Firebase est déjà fermée, seul le choix automatique du compte pourrait revenir
        }
    }
}
