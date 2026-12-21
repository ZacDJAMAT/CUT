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
 * Nombre de packs ouverts, gardé sur l'appareil : chaque écriture signale qu'un tirage a eu lieu (un sachet préparé
 * avant devient périmé). Les cartes possédées (`ownedCardIds`) n'y sont pas : l'anti-doublon les lit dans la collection.
 * Les anciens compteurs de pity (supprimée) sont ignorés à la lecture et effacés à la prochaine écriture.
 *
 * L'état est enregistré avec son propriétaire (`PackOwner`) : une sauvegarde partie avant un changement de compte et
 * arrivée après la remise à zéro n'est jamais reprise par le compte suivant.
 */
class GachaStatePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** État de [owner] ; celui d'un autre propriétaire compte pour zéro. */
    suspend fun load(owner: String): PlayerGachaState = withContext(Dispatchers.IO) {
        if (prefs.getString(KEY_OWNER, null) != owner) return@withContext PlayerGachaState()
        PlayerGachaState(totalPacksOpened = prefs.getInt(KEY_TOTAL, 0))
    }

    suspend fun save(state: PlayerGachaState, owner: String) = withContext(Dispatchers.IO) {
        prefs.edit(commit = true) {
            putString(KEY_OWNER, owner)
            putInt(KEY_TOTAL, state.totalPacksOpened)
            remove(LEGACY_KEY_SINCE_RARE)
            remove(LEGACY_KEY_SINCE_EPIC)
        }
    }

    /**
     * Émet après chaque écriture de l'état, faite par n'importe quelle instance (toutes partagent le même fichier) :
     * un pack acheté en boutique périme le sachet préparé dans l'onglet Boosters.
     */
    fun changes(): Flow<Unit> = callbackFlow {
        // Tenu ici : les préférences ne gardent qu'une référence faible vers leurs écouteurs
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

    /** Changement de compte : l'état repart de zéro. Écriture synchrone, appelée hors du fil principal. */
    fun reset() = prefs.edit(commit = true) { clear() }

    private companion object {
        const val NAME = "gacha_state"
        const val KEY_OWNER = "owner"
        const val KEY_TOTAL = "total_packs_opened"
        /** Compteurs de l'ancienne pity, effacés à l'écriture. */
        const val LEGACY_KEY_SINCE_RARE = "packs_since_last_rare"
        const val LEGACY_KEY_SINCE_EPIC = "packs_since_last_epic"
    }
}
