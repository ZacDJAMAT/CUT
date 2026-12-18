package com.saturne.cut.data.remote.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.domain.wallet.WalletRules

/*
 * Conversion à la main entre documents Firestore et modèles du domaine.
 * Pas de `toObject()` par réflexion : R8 renomme les champs en release, des Map explicites ne cassent pas.
 * Les noms de champs sont ceux de `firestore.rules`.
 */

internal const val USERS_COLLECTION = "users"
internal const val CARDS_COLLECTION = "cards"

internal object UserFields {
    const val DISPLAY_NAME = "displayName"
    const val EMAIL = "email"
    const val ROLE = "role"
    const val CREATED_AT = "createdAt"
    const val UPDATED_AT = "updatedAt"
    const val SHOWCASE = "showcase"
    const val AUTH_METHOD = "authMethod"
    const val TUTORIAL_STAGE = "tutorialStage"
    const val STARTER_PACKS_OPENED = "starterPacksOpened"
    const val BILLETS = "billets"
    const val STATUETTES = "statuettes"
    const val PACKS_REFILL_AT = "packsRefillAt"
}

/** Bornes des champs d'avancement du tutoriel (mêmes que `firestore.rules`) : rang de l'étape et packs ouverts. */
internal const val TUTORIAL_PROGRESS_MAX = 3

internal object CardFields {
    const val COUNTS = "counts"
    const val FIRST_AT = "firstAt"
    const val RARITY_ID = "rarityId"
    const val MEDIA_TYPE = "mediaType"
    const val NOTORIETY_SCORE = "notorietyScore"
    const val TITLE = "title"
    const val RELEASE_YEAR = "releaseYear"
}

/** Profil lu ; null si le document n'existe pas (encore). */
internal fun DocumentSnapshot.toUserProfile(): UserProfile? {
    if (!exists()) return null
    return UserProfile(
        uid = id,
        displayName = getString(UserFields.DISPLAY_NAME).orEmpty(),
        email = getString(UserFields.EMAIL).orEmpty(),
        role = Role.fromStorage(getString(UserFields.ROLE)),
        // Horodatage serveur pas encore revenu : null (comportement par défaut de getTimestamp)
        createdAtMillis = getTimestamp(UserFields.CREATED_AT)?.toDate()?.time,
        showcase = (get(UserFields.SHOWCASE) as? List<*>)?.filterIsInstance<String>(),
        authMethod = AuthMethod.fromStorage(getString(UserFields.AUTH_METHOD)),
        tutorial = AccountTutorialProgress(progressField(UserFields.TUTORIAL_STAGE), progressField(UserFields.STARTER_PACKS_OPENED)),
        wallet = Wallet(balanceField(UserFields.BILLETS), balanceField(UserFields.STATUETTES)),
        packsRefillAtMillis = getTimestamp(UserFields.PACKS_REFILL_AT)?.toDate()?.time,
    )
}

/** Solde absent (profil ancien) ou hors bornes : ramené entre 0 et le plafond plutôt que de faire échouer la lecture. */
private fun DocumentSnapshot.balanceField(field: String): Int =
    (getLong(field) ?: 0L).coerceIn(0L, WalletRules.MAX_BALANCE.toLong()).toInt()

/** Champ d'avancement absent ou hors bornes : ramené entre 0 et [TUTORIAL_PROGRESS_MAX] plutôt que de faire échouer la lecture. */
private fun DocumentSnapshot.progressField(field: String): Int =
    (getLong(field) ?: 0L).coerceIn(0L, TUTORIAL_PROGRESS_MAX.toLong()).toInt()

/** Avancement du tutoriel à écrire, borné comme l'exigent les règles. */
internal fun AccountTutorialProgress.toFields(): Map<String, Any> = mapOf(
    UserFields.TUTORIAL_STAGE to stage.coerceIn(0, TUTORIAL_PROGRESS_MAX),
    UserFields.STARTER_PACKS_OPENED to starterPacksOpened.coerceIn(0, TUTORIAL_PROGRESS_MAX),
)

/**
 * Nouveau profil : toujours joueur, seul rôle accepté par les règles à la création. La méthode de connexion
 * y est figée (les règles la comparent au fournisseur du jeton) : deux comptes de même e-mail restent distincts.
 */
internal fun newProfileFields(email: String, displayName: String, authMethod: AuthMethod): Map<String, Any> = mapOf(
    UserFields.DISPLAY_NAME to displayName,
    UserFields.EMAIL to email,
    UserFields.AUTH_METHOD to authMethod.storageKey,
    UserFields.ROLE to Role.PLAYER.storageKey,
    UserFields.CREATED_AT to FieldValue.serverTimestamp(),
    UserFields.UPDATED_AT to FieldValue.serverTimestamp(),
)

internal fun DocumentSnapshot.toRemoteCard(): RemoteCard = RemoteCard(
    id = id,
    counts = numberMap(CardFields.COUNTS).mapValues { it.value.toInt() },
    firstAt = numberMap(CardFields.FIRST_AT).mapValues { it.value.toLong() },
    mediaType = getLong(CardFields.MEDIA_TYPE)?.toInt() ?: 0,
    rarityId = getLong(CardFields.RARITY_ID)?.toInt() ?: 0,
    notorietyScore = getDouble(CardFields.NOTORIETY_SCORE) ?: 0.0,
    title = getString(CardFields.TITLE).orEmpty(),
    releaseYear = getLong(CardFields.RELEASE_YEAR)?.toInt(),
)

/**
 * Part de la session [sessionId] pour une carte, à écrire en fusion (`SetOptions.merge()`) :
 * seules les clés de cette session changent dans `counts` et `firstAt`, les autres sessions restent intactes.
 */
internal fun OwnedCard.toSessionFields(sessionId: String): Map<String, Any?> = mapOf(
    CardFields.COUNTS to mapOf(sessionId to localCount),
    CardFields.FIRST_AT to mapOf(sessionId to acquiredAt),
    CardFields.RARITY_ID to rarityId,
    CardFields.MEDIA_TYPE to mediaType,
    CardFields.NOTORIETY_SCORE to notorietyScore,
    CardFields.TITLE to title,
    CardFields.RELEASE_YEAR to releaseYear,
)

/** Map de nombres par session ; les entrées mal typées sont ignorées plutôt que de faire échouer la lecture. */
private fun DocumentSnapshot.numberMap(field: String): Map<String, Number> =
    (get(field) as? Map<*, *>).orEmpty().entries
        .mapNotNull { (key, value) -> if (key is String && value is Number) key to value else null }
        .toMap()
