package com.saturne.cut.ui.screens.profile

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.data.account.SignOutResult
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.domain.account.AccessPolicy
import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.domain.account.ReauthProof
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.accountErrorKind
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.collection.ShowcasePicker
import com.saturne.cut.ui.screens.auth.AccountErrorMessages
import com.saturne.cut.ui.screens.auth.GoogleTokenResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Profil du compte connecté : identité, statistiques, vitrine et actions du compte. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.appContainer
    private val sessions = container.sessionRepository
    private val catalog = container.catalog
    private val collection = CollectionRepository(application)

    /** Entrée de [AccessPolicy] : le droit de gérer les rôles n'en dépend pas, mais la politique reste la seule source des droits. */
    private val debuggableBuild = (application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { sessions.state.collect(::onSession) }
        viewModelScope.launch { observeStats().collect { stats -> _uiState.update { it.copy(stats = stats) } } }
        viewModelScope.launch { observeShowcase().collect { showcase -> _uiState.update { it.copy(showcase = showcase) } } }
    }

    fun onEditNameClick() = _uiState.update { state ->
        state.identity?.let { state.copy(dialog = ProfileDialog.EditName(it.displayName), notice = null) } ?: state
    }

    fun onNameDraftChange(draft: String) = _uiState.update { state ->
        val dialog = state.dialog as? ProfileDialog.EditName ?: return@update state
        state.copy(dialog = dialog.copy(draft = draft, error = null))
    }

    fun onSaveName() {
        val dialog = _uiState.value.dialog as? ProfileDialog.EditName ?: return
        DisplayNameRules.validate(dialog.draft)?.let { issue ->
            _uiState.update { it.copy(dialog = dialog.copy(error = AccountErrorMessages.forDisplayName(issue))) }
            return
        }
        runBusy {
            sessions.updateDisplayName(dialog.draft).fold(
                onSuccess = { _uiState.update { it.copy(dialog = null) } },
                onFailure = { error ->
                    _uiState.update { it.copy(dialog = dialog.copy(error = AccountErrorMessages.forKind(error.accountErrorKind))) }
                },
            )
        }
    }

    /** Déconnexion : si des cartes n'ont pas pu partir à temps, on demande confirmation au lieu de les perdre. */
    fun onSignOutClick() = runBusy { handleSignOut(sessions.signOut()) }

    fun onConfirmSignOut() = runBusy { handleSignOut(sessions.signOut(force = true)) }

    fun onResetPasswordClick() {
        val email = _uiState.value.identity?.email ?: return
        runBusy {
            val notice = sessions.sendPasswordReset(email).fold(
                onSuccess = { "E-mail de réinitialisation envoyé à $email." },
                onFailure = { AccountErrorMessages.forKind(it.accountErrorKind) },
            )
            _uiState.update { it.copy(notice = notice) }
        }
    }

    fun onDeleteAccountClick() = _uiState.update { state ->
        val withGoogle = state.identity?.authMethod == AuthMethod.GOOGLE
        state.copy(dialog = ProfileDialog.DeleteAccount(withGoogle = withGoogle), notice = null)
    }

    fun onDeletePasswordChange(password: String) = _uiState.update { state ->
        val dialog = state.dialog as? ProfileDialog.DeleteAccount ?: return@update state
        state.copy(dialog = dialog.copy(password = password, error = null))
    }

    /** Le compte supprimé, la session passe en invité : le profil disparaît de lui-même. */
    fun onConfirmDelete() {
        val dialog = _uiState.value.dialog as? ProfileDialog.DeleteAccount ?: return
        if (dialog.password.isEmpty()) {
            _uiState.update { it.copy(dialog = dialog.copy(error = "Saisissez votre mot de passe.")) }
            return
        }
        runBusy { deleteAccount(ReauthProof.Password(dialog.password), dialog, AccountErrorMessages::forPasswordConfirmation) }
    }

    /**
     * Le sélecteur Google s'ouvre pour confirmer la suppression : les actions sont figées jusqu'à son issue.
     * @return faux si une opération est déjà en cours (double appui) : le sélecteur ne doit pas s'ouvrir
     */
    fun onDeleteGoogleRequestStarted(): Boolean {
        if (_uiState.value.busy) return false
        _uiState.update { it.copy(busy = true, notice = null) }
        return true
    }

    /** Issue de la confirmation par Google ; une fermeture du sélecteur laisse simplement le dialogue ouvert. */
    fun onDeleteGoogleResult(result: GoogleTokenResult) {
        // Dialogue fermé entre-temps (déconnexion) : la suppression n'est plus demandée
        val dialog = _uiState.value.dialog as? ProfileDialog.DeleteAccount ?: return _uiState.update { it.copy(busy = false) }
        when (result) {
            is GoogleTokenResult.Token ->
                launchBusy { deleteAccount(ReauthProof.GoogleToken(result.idToken), dialog, AccountErrorMessages::forGoogle) }
            GoogleTokenResult.Cancelled -> _uiState.update { it.copy(busy = false) }
            is GoogleTokenResult.Failed ->
                _uiState.update { it.copy(busy = false, dialog = dialog.copy(error = AccountErrorMessages.forGoogle(result.kind))) }
        }
    }

    fun onDismissDialog() = _uiState.update { if (it.busy) it else it.copy(dialog = null) }

    // ---------------------------------------------------------------------------------------------

    private fun handleSignOut(result: SignOutResult) = when (result) {
        SignOutResult.Done -> _uiState.update { it.copy(dialog = null) }
        is SignOutResult.PendingCards -> _uiState.update { it.copy(dialog = ProfileDialog.PendingSignOut(result.count)) }
    }

    /** Suppression confirmée par [proof] ; un échec reste affiché dans le dialogue, traduit par [messageFor]. */
    private suspend fun deleteAccount(
        proof: ReauthProof,
        dialog: ProfileDialog.DeleteAccount,
        messageFor: (AccountErrorKind) -> String,
    ) {
        sessions.deleteAccount(proof).onFailure { error ->
            _uiState.update { it.copy(dialog = dialog.copy(password = "", error = messageFor(error.accountErrorKind))) }
        }
    }

    /** Une seule opération de compte à la fois : les actions sont figées pendant [block]. */
    private fun runBusy(block: suspend () -> Unit) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, notice = null) }
        launchBusy(block)
    }

    /** Exécute [block] alors que l'état est déjà « occupé », et le libère à la fin, même en cas d'échec. */
    private fun launchBusy(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /** Un changement de phase (connexion, déconnexion) ferme les dialogues de la phase précédente. */
    private fun onSession(session: SessionState) = _uiState.update { state ->
        val phase = session.toPhase()
        val reset = if (phase != state.phase) state.copy(dialog = null, notice = null) else state
        reset.copy(
            phase = phase,
            identity = (session as? SessionState.SignedIn)?.toIdentity(),
            canManageRoles = AccessPolicy.resolve((session as? SessionState.SignedIn)?.profile?.role, debuggableBuild).manageRoles,
        )
    }

    private fun observeStats(): Flow<ProfileStats> {
        val progress = flow { emit(catalog.catalogGroupCounts()) }
            .flatMapLatest { catalogCounts -> collection.observeProgress(catalogCounts) }
            .catch { emit(CollectionProgress.EMPTY) }
        return combine(collection.observeCollectionCount(), collection.observeTotalCardCount(), progress) { unique, total, tally ->
            ProfileStats(uniqueCards = unique, totalCards = total ?: 0, progress = tally)
        }
    }

    /**
     * Vitrine enregistrée, privée des cartes qui ne sont plus possédées (sans remplacement) ; les cartes
     * ne sont rechargées que si elle change. Ouvrir des packs ne la modifie donc pas.
     */
    private fun observeShowcase(): Flow<ProfileShowcase> {
        val saved = sessions.state.map { (it as? SessionState.SignedIn)?.profile?.showcase }.distinctUntilChanged()
        return combine(saved, container.collectionSync.observeRanking()) { choice, owned ->
            ShowcasePicker.resolve(choice, owned).map { it.id }
        }
            .distinctUntilChanged()
            .mapLatest { ids -> ProfileShowcase(catalog.getCardsByCollectionIds(ids)) }
    }
}

private fun SessionState.toPhase(): ProfilePhase = when (this) {
    SessionState.Unavailable -> ProfilePhase.UNAVAILABLE
    SessionState.Guest -> ProfilePhase.GUEST
    is SessionState.SignedIn -> ProfilePhase.SIGNED_IN
}

/** Avant la lecture du profil, l'e-mail suffit à montrer un profil provisoire. */
private fun SessionState.SignedIn.toIdentity(): ProfileIdentity {
    val name = shownDisplayName
    return ProfileIdentity(
        displayName = name,
        avatarInitial = ProfileLabels.avatarInitial(name),
        email = profile?.email?.takeIf { it.isNotBlank() } ?: user.email,
        roleLabel = ProfileLabels.role(profile?.role ?: Role.PLAYER),
        memberSince = ProfileLabels.memberSince(profile?.createdAtMillis),
        profileLoaded = profile != null,
        authMethod = user.method,
    )
}
