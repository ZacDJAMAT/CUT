package com.saturne.cut.ui.screens.auth

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.saturne.cut.appContainer
import com.saturne.cut.domain.account.AccountErrorKind
import kotlinx.coroutines.launch

/** Issue d'une demande de compte Google : seul le jeton d'identité sort de l'interface. */
sealed interface GoogleTokenResult {

    /** Jeton d'identité à transmettre à Firebase ; jamais affiché dans les journaux. */
    class Token(val idToken: String) : GoogleTokenResult {
        override fun toString() = "Token(***)"
    }

    /** Le joueur a fermé le sélecteur : rien à signaler. */
    data object Cancelled : GoogleTokenResult

    data class Failed(val kind: AccountErrorKind) : GoogleTokenResult
}

/**
 * Sélecteur de comptes Google (Credential Manager). Il s'affiche par-dessus l'écran : il lui faut le contexte
 * de l'Activity, qui reste donc ici, côté interface, et n'atteint jamais une ViewModel.
 */
class GoogleCredentialRequest(private val activityContext: Context, private val serverClientId: String) {

    private val credentialManager = CredentialManager.create(activityContext)

    /** Bouton explicite « Continuer avec Google » : le choix du compte est toujours proposé. */
    suspend fun requestIdToken(): GoogleTokenResult {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId).build())
            .build()
        return try {
            val credential = credentialManager.getCredential(activityContext, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleTokenResult.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                GoogleTokenResult.Failed(AccountErrorKind.GOOGLE_UNAVAILABLE)
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleTokenResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleTokenResult.Failed(AccountErrorKind.NO_GOOGLE_ACCOUNT)
        } catch (_: GetCredentialException) {
            GoogleTokenResult.Failed(AccountErrorKind.GOOGLE_UNAVAILABLE)
        } catch (_: GoogleIdTokenParsingException) {
            GoogleTokenResult.Failed(AccountErrorKind.GOOGLE_UNAVAILABLE)
        }
    }
}

/**
 * Lanceur du sélecteur de comptes Google, ou null si la build n'est pas configurée pour Google (le bouton
 * est alors masqué). [onStarted] fige l'écran pendant le choix et peut refuser la demande (opération déjà
 * en cours, double appui) : le sélecteur ne s'ouvre alors pas. [onResult] reçoit toujours une issue,
 * même si l'écran disparaît entre-temps ([GoogleTokenResult.Cancelled]) : rien ne reste figé.
 *
 * Rotation pendant le sélecteur : acceptée telle quelle. La portée de composition est annulée, la demande
 * se termine en [GoogleTokenResult.Cancelled] et le joueur rappuie sur le bouton ; aucun jeton n'est perdu
 * en cours de connexion, car celle-ci tourne dans la ViewModel une fois le jeton reçu.
 */
@Composable
fun rememberGoogleSignInLauncher(
    onStarted: () -> Boolean,
    onResult: (GoogleTokenResult) -> Unit,
): (() -> Unit)? {
    val context = LocalContext.current
    // Configuration lue comme le chargeur d'images partagé : une donnée de la build, pas un état d'écran
    val request = remember(context) {
        context.appContainer.googleServerClientId?.let { GoogleCredentialRequest(context, it) }
    }
    val scope = rememberCoroutineScope()
    val currentOnStarted by rememberUpdatedState(onStarted)
    val currentOnResult by rememberUpdatedState(onResult)
    return remember(request, scope) {
        request?.let { googleRequest ->
            val launch: () -> Unit = launcher@{
                // Demande refusée (opération déjà en cours) : pas de second sélecteur
                if (!currentOnStarted()) return@launcher
                scope.launch {
                    var result: GoogleTokenResult = GoogleTokenResult.Cancelled
                    try {
                        result = googleRequest.requestIdToken()
                    } finally {
                        currentOnResult(result)
                    }
                }
            }
            launch
        }
    }
}
