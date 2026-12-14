package com.saturne.cut.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.account.AppGate
import com.saturne.cut.ui.components.CutLoadingState
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.screens.auth.SignInScreen

/**
 * Connexion obligatoire : l'écran de connexion en plein écran (sans barre de navigation) tant que personne n'est connecté,
 * une attente pendant le rattachement de la collection, puis l'app, dans la portée de la session [sessionKey].
 */
@Composable
internal fun SessionGate(
    gate: AppGate,
    sessionKey: String?,
    content: @Composable () -> Unit,
) {
    val stores: SessionStores = viewModel()
    // L'app quittée (déconnexion, autre compte) : ses ViewModels sont vidés, le compte suivant repart d'écrans neufs
    LaunchedEffect(gate, sessionKey) { if (gate != AppGate.READY || sessionKey == null) stores.release() }
    when (gate) {
        AppGate.LOADING -> SessionLoading()
        // Plein écran sans barre de navigation de l'app : le bas du formulaire évite la barre système
        AppGate.SIGN_IN -> SignInScreen(
            title = stringResource(R.string.app_name),
            bottomInsets = WindowInsets.navigationBars,
        )
        AppGate.READY -> if (sessionKey == null) SessionLoading() else SessionScope(stores, sessionKey, content)
    }
}

/** Attente avant l'app : fond sombre du thème (la fenêtre est claire, l'indicateur or y serait illisible). */
@Composable
private fun SessionLoading() {
    CutLoadingState(
        modifier = Modifier.background(SheetColors.Background),
        message = stringResource(R.string.session_loading),
    )
}

/**
 * Portée d'une session : les `viewModel()` du contenu vivent dans la réserve de la session, pas dans celle de l'activité,
 * et l'état composé est recréé quand la session change ([key]). Les ViewModels sont créés comme avant (fabrique et
 * paramètres de l'activité).
 */
@Composable
private fun SessionScope(stores: SessionStores, sessionKey: String, content: @Composable () -> Unit) {
    val parent = LocalViewModelStoreOwner.current
    val owner = remember(stores, sessionKey, parent) { SessionStoreOwner(stores.storeFor(sessionKey), parent) }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
        key(sessionKey) { content() }
    }
}

/** Réserve de ViewModels de la session en cours, gardée à la portée de l'activité (elle survit à sa recréation). */
internal class SessionStores : ViewModel() {
    private var key: String? = null
    private var store = ViewModelStore()

    /** Réserve de la session [sessionKey] ; celle d'une autre session est d'abord vidée. */
    fun storeFor(sessionKey: String): ViewModelStore {
        if (key != sessionKey) {
            release()
            key = sessionKey
        }
        return store
    }

    /** Vide la réserve : ses ViewModels sont nettoyés (`onCleared`). */
    fun release() {
        store.clear()
        store = ViewModelStore()
        key = null
    }

    override fun onCleared() = store.clear()
}

/** Propriétaire de la réserve de session ; fabrique et paramètres de création repris de l'activité. */
private class SessionStoreOwner(
    override val viewModelStore: ViewModelStore,
    private val parent: ViewModelStoreOwner?,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = (parent as? HasDefaultViewModelProviderFactory)?.defaultViewModelProviderFactory
            ?: ViewModelProvider.NewInstanceFactory()

    override val defaultViewModelCreationExtras: CreationExtras
        get() = (parent as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
}
