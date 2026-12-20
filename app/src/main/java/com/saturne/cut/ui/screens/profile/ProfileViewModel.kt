package com.saturne.cut.ui.screens.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.R
import com.saturne.cut.appContainer
import com.saturne.cut.data.account.SignOutResult
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.domain.account.AccessPolicy
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.accountErrorKind
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.gacha.PackRefill
import com.saturne.cut.domain.collection.ShowcasePicker
import com.saturne.cut.ui.screens.auth.AccountErrorMessages
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChanged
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

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { sessions.state.collect(::onSession) }
        viewModelScope.launch { observeStats().collect { stats -> _uiState.update { it.copy(stats = stats) } } }
        viewModelScope.launch { observeShowcase().collect { showcase -> _uiState.update { it.copy(showcase = showcase) } } }
        viewModelScope.launch { observeFriendRequests().collect { count -> _uiState.update { it.copy(friendRequests = count) } } }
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

    fun onSignOutClick() = _uiState.update { it.copy(dialog = ProfileDialog.ConfirmSignOut, notice = null) }

    /** Déconnexion confirmée : si des cartes n'ont pas pu partir à temps, on redemande au lieu de les perdre. */
    fun onConfirmSignOut() {
        val force = _uiState.value.dialog is ProfileDialog.PendingSignOut
        runBusy { handleSignOut(sessions.signOut(force = force)) }
    }

    /** Testeurs et admins : remet le stock de packs au maximum (5), sur cet appareil. */
    fun onRefillPacks() = runBusy {
        val refilled = container.packStock.refillFull()
        val context = getApplication<Application>()
        val message = if (refilled) context.getString(R.string.profile_refill_packs_done, PackRefill.MAX_STOCK) else context.getString(R.string.profile_refill_packs_failed)
        _uiState.update { it.copy(notice = message) }
    }

    fun onDismissDialog() = _uiState.update { if (it.busy) it else it.copy(dialog = null) }

    // ---------------------------------------------------------------------------------------------

    private fun handleSignOut(result: SignOutResult) = when (result) {
        SignOutResult.Done -> _uiState.update { it.copy(dialog = null) }
        is SignOutResult.PendingCards -> _uiState.update { it.copy(dialog = ProfileDialog.PendingSignOut(result.count)) }
    }

    /** Une seule opération de compte à la fois : les actions sont figées pendant [block]. */
    private fun runBusy(block: suspend () -> Unit) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, notice = null) }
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
        // La politique reste la seule source des droits, même si ceux du profil ne dépendent pas de la build
        val access = AccessPolicy.resolve((session as? SessionState.SignedIn)?.profile?.role, container.debuggableBuild)
        reset.copy(
            phase = phase,
            identity = (session as? SessionState.SignedIn)?.toIdentity(),
            canManageRoles = access.manageRoles,
            canOpenTestTools = access.devTab,
            canRefillPacks = access.canRefillPacks,
        )
    }

    /** Demandes d'ami reçues du compte connecté ; 0 sans compte, sans Firebase ou si l'écoute échoue. */
    private fun observeFriendRequests(): Flow<Int> {
        val friends = container.friends ?: return flowOf(0)
        return sessions.state
            .map { (it as? SessionState.SignedIn)?.user?.uid }
            .distinctUntilChanged()
            .flatMapLatest { uid ->
                if (uid == null) flowOf(0) else friends.observeIncoming().map { it.size }.catch { emit(0) }
            }
    }

    private fun observeStats(): Flow<ProfileStats> {
        val progress = flow { emit(catalog.catalogGroupCounts()) }
            .flatMapLatest { catalogCounts -> collection.observeProgress(catalogCounts) }
            .catch { emit(CollectionProgress.EMPTY) }
        return combine(collection.observeCollectionCount(), progress) { unique, tally -> ProfileStats(uniqueCards = unique, progress = tally) }
    }

    /**
     * Vitrine enregistrée, place par place : une carte qui n'est plus possédée laisse sa place vide (sans remplacement).
     * Les cartes ne sont rechargées que si elle change. Ouvrir des packs ne la modifie donc pas.
     */
    private fun observeShowcase(): Flow<ProfileShowcase> {
        val saved = sessions.state.map { (it as? SessionState.SignedIn)?.profile?.showcase }.distinctUntilChanged()
        return combine(saved, container.collectionSync.observeRanking()) { choice, owned ->
            ShowcasePicker.resolve(choice, owned).map { it?.id }
        }
            .distinctUntilChanged()
            .mapLatest { ids ->
                val byId = catalog.getCardsByCollectionIds(ids.filterNotNull()).associateBy { it.id }
                ProfileShowcase(ids.map { id -> id?.let(byId::get) })
            }
    }
}

private fun SessionState.toPhase(): ProfilePhase = when (this) {
    SessionState.Unavailable -> ProfilePhase.UNAVAILABLE
    SessionState.Guest -> ProfilePhase.GUEST
    is SessionState.SignedIn -> ProfilePhase.SIGNED_IN
}

/** Avant la lecture du profil, le pseudo proposé suffit à montrer un profil provisoire. */
private fun SessionState.SignedIn.toIdentity(): ProfileIdentity {
    val name = shownDisplayName
    return ProfileIdentity(
        displayName = name,
        avatarInitial = ProfileLabels.avatarInitial(name),
        memberSince = ProfileLabels.memberSince(profile?.createdAtMillis),
        profileLoaded = profile != null,
    )
}
