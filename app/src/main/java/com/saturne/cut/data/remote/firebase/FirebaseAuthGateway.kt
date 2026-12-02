package com.saturne.cut.data.remote.firebase

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AuthGateway
import com.saturne.cut.domain.account.AuthUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

/** Compte CUT : Firebase Auth par e-mail et mot de passe (aucun autre fournisseur). */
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

    override suspend fun reauthenticate(password: String): Result<Unit> = firebaseCall {
        val user = auth.currentUser ?: throw AccountException(AccountErrorKind.INVALID_CREDENTIALS)
        val email = user.email ?: throw AccountException(AccountErrorKind.INVALID_CREDENTIALS)
        user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
        Unit
    }

    override suspend fun deleteCurrentUser(): Result<Unit> = firebaseCall {
        val user = auth.currentUser ?: throw AccountException(AccountErrorKind.INVALID_CREDENTIALS)
        user.delete().await()
        Unit
    }

    override fun signOut() = auth.signOut()

    private fun FirebaseUser.toAuthUser() = AuthUser(uid = uid, email = email.orEmpty())

    /** Firebase renvoie toujours l'utilisateur après une connexion réussie ; l'absence est une anomalie. */
    private fun FirebaseUser?.requireAuthUser(): AuthUser =
        this?.toAuthUser() ?: throw AccountException(AccountErrorKind.UNKNOWN)
}
