package com.saturne.cut.ui.screens.profile

import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.model.CutCardModel

/** Ce que montre l'onglet Profil, selon la session. */
enum class ProfilePhase {
    /** Session pas encore connue. */
    LOADING,

    /** Build sans comptes : message dédié, on joue en invité. */
    UNAVAILABLE,

    /** Aucun compte : formulaire de connexion. */
    GUEST,

    /** Compte connecté : profil. */
    SIGNED_IN,
}

/**
 * Identité du compte, déjà mise en forme.
 * @property memberSince date d'inscription ; null tant que le serveur ne l'a pas fixée
 * @property profileLoaded faux tant que le profil distant n'est pas lu : le pseudo n'est pas encore modifiable
 */
data class ProfileIdentity(
    val displayName: String,
    val avatarInitial: String,
    val memberSince: String?,
    val profileLoaded: Boolean,
)

/**
 * Statistiques de la collection.
 * @property uniqueCards nombre de cartes possédées
 * @property progress progression par rareté et par type ; null tant que le catalogue n'est pas compté
 */
data class ProfileStats(
    val uniqueCards: Int = 0,
    val progress: CollectionProgress? = null,
)

/** Vitrine du profil : ses places dans l'ordre d'affichage, null pour une place vide. */
data class ProfileShowcase(
    val cards: List<CutCardModel?> = emptyList(),
)

/** Dialogue ouvert par-dessus le profil (un seul à la fois). */
sealed interface ProfileDialog {
    data class EditName(val draft: String, val error: String? = null) : ProfileDialog

    /** Des cartes ne sont pas encore envoyées au compte : la déconnexion les perdrait. */
    data class PendingSignOut(val pendingCards: Int) : ProfileDialog

    /** Demande de confirmation avant la déconnexion. */
    data object ConfirmSignOut : ProfileDialog
}

/**
 * État de l'onglet Profil.
 * @property busy une opération de compte est en cours : les actions sont figées
 * @property notice confirmation ou erreur d'une action, à afficher sous les actions du compte
 * @property canOpenTestTools accès aux outils de test (testeurs et administrateurs)
 * @property canRefillPacks option « Recharger mes packs » (testeurs et administrateurs)
 * @property friendRequests demandes d'ami reçues en attente de réponse, pour la ligne « Amis »
 */
data class ProfileUiState(
    val phase: ProfilePhase = ProfilePhase.LOADING,
    val identity: ProfileIdentity? = null,
    val stats: ProfileStats = ProfileStats(),
    val showcase: ProfileShowcase = ProfileShowcase(),
    val canManageRoles: Boolean = false,
    val canOpenTestTools: Boolean = false,
    val canRefillPacks: Boolean = false,
    val friendRequests: Int = 0,
    val dialog: ProfileDialog? = null,
    val busy: Boolean = false,
    val notice: String? = null,
)
