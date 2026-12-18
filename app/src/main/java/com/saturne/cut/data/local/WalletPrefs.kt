package com.saturne.cut.data.local

import android.content.Context
import androidx.core.content.edit
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.LocalWalletStore
import com.saturne.cut.domain.wallet.Wallet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Portefeuille de l'appareil dans les préférences privées de l'app : celui du joueur invité. */
class WalletPrefs(context: Context) : LocalWalletStore {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val _wallet = MutableStateFlow(Wallet(prefs.getInt(KEY_BILLETS, 0), prefs.getInt(KEY_STATUETTES, 0)))

    override val wallet: StateFlow<Wallet> = _wallet.asStateFlow()

    override suspend fun adjust(billets: Int, statuettes: Int) = mutex.withLock {
        val current = _wallet.value
        val next = current
            .with(Currency.BILLET, current.billets + billets)
            .with(Currency.STATUETTE, current.statuettes + statuettes)
        withContext(Dispatchers.IO) {
            prefs.edit(commit = true) {
                putInt(KEY_BILLETS, next.billets)
                putInt(KEY_STATUETTES, next.statuettes)
            }
        }
        _wallet.value = next
    }

    private companion object {
        const val NAME = "wallet_settings"
        const val KEY_BILLETS = "billets"
        const val KEY_STATUETTES = "statuettes"
    }
}
