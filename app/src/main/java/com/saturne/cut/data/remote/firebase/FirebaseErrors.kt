package com.saturne.cut.data.remote.firebase

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import kotlin.coroutines.cancellation.CancellationException

/** Code d'erreur Firebase Auth d'une adresse mal formée (les autres identifiants invalides sont confondus exprès). */
private const val ERROR_INVALID_EMAIL = "ERROR_INVALID_EMAIL"

/**
 * Exécute un appel Firebase et range son échec dans une [AccountErrorKind] : le reste de l'app
 * ne voit jamais d'exception Firebase. L'annulation de la coroutine, elle, se propage.
 */
internal suspend inline fun <T> firebaseCall(crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Result.failure(AccountException(error.toAccountErrorKind(), error))
    }

internal fun Throwable.toAccountErrorKind(): AccountErrorKind = when (this) {
    is AccountException -> kind
    // Sous-classe d'identifiants invalides : à tester avant elle
    is FirebaseAuthWeakPasswordException -> AccountErrorKind.WEAK_PASSWORD
    is FirebaseAuthInvalidCredentialsException ->
        if (errorCode == ERROR_INVALID_EMAIL) AccountErrorKind.INVALID_EMAIL else AccountErrorKind.INVALID_CREDENTIALS
    is FirebaseAuthInvalidUserException -> AccountErrorKind.INVALID_CREDENTIALS
    is FirebaseAuthUserCollisionException -> AccountErrorKind.EMAIL_ALREADY_IN_USE
    is FirebaseAuthRecentLoginRequiredException -> AccountErrorKind.RECENT_LOGIN_REQUIRED
    is FirebaseTooManyRequestsException -> AccountErrorKind.TOO_MANY_REQUESTS
    is FirebaseNetworkException -> AccountErrorKind.NETWORK
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> AccountErrorKind.PERMISSION_DENIED
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> AccountErrorKind.NETWORK
        else -> AccountErrorKind.UNKNOWN
    }
    else -> AccountErrorKind.UNKNOWN
}
