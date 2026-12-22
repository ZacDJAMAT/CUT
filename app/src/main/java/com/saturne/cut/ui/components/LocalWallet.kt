package com.saturne.cut.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.saturne.cut.domain.wallet.Wallet
import kotlinx.coroutines.flow.StateFlow

/** Le portefeuille du joueur, posé par la coque de l'app ; null hors de l'app (aperçus, tests). Chaque écran le lit lui-même. */
val LocalWallet = staticCompositionLocalOf<StateFlow<Wallet>?> { null }
