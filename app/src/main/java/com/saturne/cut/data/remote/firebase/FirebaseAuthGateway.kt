package com.saturne.cut.data.remote.firebase

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AuthGateway
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.ReauthProof
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

/** Firebase Auth : compte CUT (e-mail et mot de passe) ou compte Google (jeton obtenu par l'interface). */
class FirebaseAuthGateway(private val auth: FirebaseAuth) : AuthGateway {

    override val currentUser: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.toAuthUser()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override fun currentUserNow(): AuthUser? = auth.currentUser?.toAuthUser()

    override suspend fun signIn(email: String, password: String): Result<AuthUser> = firebaseCall {
        auth.signInWithEmailAndPassword(email.trim(), password).await().user.requireAuthUser()
    }

    override suspend fun signUp(email: String, password: String): Result<AuthUser> = firebaseCall {
        auth.createUserWithEmailAndPassword(email.trim(), password).await().user.requireAuthUser()
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = firebaseCall {
        // L'e-mail de réinitialisation est rédigé dans la langue de l'appareil
        auth.useAppLanguage()
        auth.sendPasswordResetEmail(email.trim()).await()
        Unit
    }

    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> = firebaseCall {
        auth.signInWithCredential(googleCredential(idToken)).await().user.requireAuthUser()
    }

    override suspend fun reauthenticate(proof: ReauthProof): Result<Unit> = firebaseCall {
        val user = auth.currentUser ?: throw AccountException(AccountErrorKind.INVALID_CREDENTIALS)
        val credential = when (proof) {
            is ReauthProof.Password -> {
                val email = user.email ?: throw AccountException(AccountErrorKind.INVALID_CREDENTIALS)
                EmailAuthProvider.getCredential(email, proof.password)
            }
            is ReauthProof.GoogleToken -> googleCredential(proof.idToken)
        }
        user.reauthenticate(credential).await()
        Unit
    }

    override suspend fun deleteCurrentUser(): Result<Unit> = firebaseCall {
        val user = auth.currentUser ?: throw AccountException(AccountErrorKind.INVALID_CREDENTIALS)
        user.delete().await()
        Unit
    }

    override fun signOut() = auth.signOut()

    /** Le jeton d'identité suffit : aucun jeton d'accès Google n'est demandé. */
    private fun googleCredential(idToken: String) = GoogleAuthProvider.getCredential(idToken, null)

    private fun FirebaseUser.toAuthUser() = AuthUser(
        uid = uid,
        email = accountEmail(),
        method = AuthMethod.fromProviders(providerData.map { it.providerId }),
        displayName = displayName ?: providerData.firstNotNullOfOrNull { it.displayName?.takeIf(String::isNotBlank) },
    )

    /**
     * E-mail du compte. Avec « un compte par fournisseur », Firebase ne remplit pas l'e-mail principal d'un compte
     * Google (`FirebaseUser.email` vaut null) : celui du fournisseur de connexion le remplace, à défaut une chaîne vide.
     */
    private fun FirebaseUser.accountEmail(): String =
        email?.takeIf(String::isNotBlank)
            ?: providerData.firstOrNull { it.providerId in SIGN_IN_PROVIDER_IDS }?.email?.takeIf(String::isNotBlank)
            ?: ""

    /** Firebase renvoie toujours l'utilisateur après une connexion réussie ; l'absence est une anomalie. */
    private fun FirebaseUser?.requireAuthUser(): AuthUser =
        this?.toAuthUser() ?: throw AccountException(AccountErrorKind.UNKNOWN)

    private companion object {
        /** Fournisseurs de connexion de CUT ; `providerData` contient aussi l'entrée « firebase », sans e-mail utile. */
        val SIGN_IN_PROVIDER_IDS = setOf(AuthMethod.GOOGLE_PROVIDER_ID, EmailAuthProvider.PROVIDER_ID)
    }
}
