package com.saturne.cut.ui.screens.profile.showcase

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.accountErrorKind
import com.saturne.cut.domain.collection.ShowcaseSelection
import com.saturne.cut.ui.screens.auth.AccountErrorMessages
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Choix des cinq cartes de la vitrine parmi les cartes possédées. */
class ShowcaseEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.appContainer
    private val sessions = container.sessionRepository
    private val catalog = container.catalog

    private val _uiState = MutableStateFlow(ShowcaseEditorUiState())
    val uiState: StateFlow<ShowcaseEditorUiState> = _uiState.asStateFlow()

    private var loading: Job? = null

    /**
     * Ouverture de l'éditeur : la ViewModel survit d'une ouverture à l'autre (elle appartient à l'activité),
     * on repart donc de la vitrine actuelle et de la collection du moment.
     */
    fun onOpened() {
        loading?.cancel()
        _uiState.value = ShowcaseEditorUiState()
        loading = viewModelScope.launch {
            val owned = container.collectionSync.observeRanking().first()
            val saved = (sessions.state.value as? SessionState.SignedIn)?.profile?.showcase
            val cards = catalog.getCardsByCollectionIds(owned.map { it.id })
            _uiState.update {
                it.copy(loading = false, cards = cards, selection = ShowcaseSelection.initial(saved, owned))
            }
        }
    }

    /** Fermeture après enregistrement prise en compte : la prochaine ouverture ne doit pas se refermer aussitôt. */
    fun onFinishHandled() = _uiState.update { it.copy(finished = false) }

    /** Carte de la collection : ajout ou retrait ; vitrine pleine, elle attend la place à échanger (un second appui annule). */
    fun onCardToggle(cardId: String) = _uiState.update { state ->
        when {
            state.saving -> state
            state.full && cardId !in state.selection ->
                state.copy(replacingId = if (state.replacingId == cardId) null else cardId, error = null)
            else -> state.copy(selection = ShowcaseSelection.toggle(state.selection, cardId), replacingId = null, error = null)
        }
    }

    /** Place de la vitrine : reçoit la carte en attente d'échange, sinon se vide. */
    fun onSlotClick(slot: Int) = _uiState.update { state ->
        if (state.saving) return@update state
        val selection = ShowcaseSelection.replace(state.selection, slot, state.replacingId)
        state.copy(selection = selection, replacingId = null, error = null)
    }

    fun onCancelReplace() = _uiState.update { it.copy(replacingId = null) }

    fun onQueryChange(query: String) = _uiState.update { it.copy(query = query) }

    /** Enregistre la sélection telle quelle : une sélection vide donne une vitrine vide. */
    fun onSave() {
        val cardIds = ShowcaseSelection.toSaved(_uiState.value.selection)
        if (_uiState.value.saving) return
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val result = sessions.updateShowcase(cardIds)
            _uiState.update { state ->
                result.fold(
                    onSuccess = { state.copy(saving = false, finished = true) },
                    onFailure = { state.copy(saving = false, error = AccountErrorMessages.forKind(it.accountErrorKind)) },
                )
            }
        }
    }
}
