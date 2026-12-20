package com.saturne.cut.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * Compteurs de pity gardés sur l'appareil : ils survivent à un redémarrage de l'app. Les cartes possédées
 * (`ownedCardIds`) n'y sont pas : l'anti-doublon les lit dans la collection elle-même.
 *
 * La pity est enregistrée avec son propriétaire (`PackOwner`) : une sauvegarde partie avant un changement de compte et
 * arrivée après la remise à zéro n'est jamais reprise par le compte suivant.
 */
class GachaStatePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Pity de [owner] ; celle d'un autre propriétaire compte pour zéro. */
    suspend fun load(owner: String): PlayerGachaState = withContext(Dispatchers.IO) {
        if (prefs.getString(KEY_OWNER, null) != owner) return@withContext PlayerGachaState()
        PlayerGachaState(
            totalPacksOpened = prefs.getInt(KEY_TOTAL, 0),
            packsSinceLastRare = prefs.getInt(KEY_SINCE_RARE, 0),
            packsSinceLastEpic = prefs.getInt(KEY_SINCE_EPIC, 0),
        )
    }

    suspend fun save(state: PlayerGachaState, owner: String) = withContext(Dispatchers.IO) {
        prefs.edit(commit = true) {
            putString(KEY_OWNER, owner)
            putInt(KEY_TOTAL, state.totalPacksOpened)
            putInt(KEY_SINCE_RARE, state.packsSinceLastRare)
            putInt(KEY_SINCE_EPIC, state.packsSinceLastEpic)
        }
    }

    /**
     * Émet après chaque écriture de la pity, faite par n'importe quelle instance (toutes partagent le même fichier) :
     * un pack acheté en boutique périme le sachet préparé dans l'onglet Boosters.
     */
    fun changes(): Flow<Unit> = callbackFlow {
        // Tenu ici : les préférences ne gardent qu'une référence faible vers leurs écouteurs
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

    /** Changement de compte : la pity repart de zéro. Écriture synchrone, appelée hors du fil principal. */
    fun reset() = prefs.edit(commit = true) { clear() }

    private companion object {
        const val NAME = "gacha_state"
        const val KEY_OWNER = "owner"
        const val KEY_TOTAL = "total_packs_opened"
        const val KEY_SINCE_RARE = "packs_since_last_rare"
        const val KEY_SINCE_EPIC = "packs_since_last_epic"
    }
}
