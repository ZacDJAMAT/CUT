package com.saturne.cut.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.tutorial.TutorialStage
import com.saturne.cut.domain.tutorial.TutorialStageStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Avancement du tutoriel, gardé sur l'appareil (stockage privé de l'app) et recopié sur le compte connecté. */
class TutorialPrefs(context: Context) : TutorialStageStore {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Une valeur inconnue (version plus récente, fichier abîmé) relance le tutoriel depuis le début plutôt que de planter. */
    override var stage: TutorialStage
        get() = prefs.getString(KEY_STAGE, null)
            ?.let { saved -> TutorialStage.entries.firstOrNull { it.name == saved } }
            ?: TutorialStage.NOT_STARTED
        set(value) = prefs.edit { putString(KEY_STAGE, value.name) }

    /** Packs de départ déjà coupés (voir `StarterPacks`) : les cartes sont alors dans la collection. */
    override var starterPacksOpened: Int
        get() = prefs.getInt(KEY_STARTER_PACKS, 0)
        set(value) = prefs.edit { putInt(KEY_STARTER_PACKS, value) }

    /** L'avancement tel que le compte le garde (rang de l'étape). */
    val progress: AccountTutorialProgress
        get() = AccountTutorialProgress(stage.ordinal, starterPacksOpened)

    /** Émis à chaque changement d'avancement, en commençant par l'actuel. */
    fun observeProgress(): Flow<AccountTutorialProgress> = callbackFlow {
        // Gardé ici : les préférences ne tiennent leurs écouteurs que par une référence faible
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(progress) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(progress)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    /** Reprend [remote] sans jamais reculer ; un rang inconnu est ignoré. Écriture synchrone : lue juste après. */
    fun adopt(remote: AccountTutorialProgress) {
        val merged = progress.max(remote)
        val mergedStage = TutorialStage.entries.getOrNull(merged.stage) ?: stage
        prefs.edit(commit = true) {
            putString(KEY_STAGE, mergedStage.name)
            putInt(KEY_STARTER_PACKS, merged.starterPacksOpened)
        }
    }

    /** Changement de compte : tutoriel et packs de bienvenue repartent de zéro. Écriture synchrone. */
    fun reset() = prefs.edit(commit = true) { clear() }

    private companion object {
        const val NAME = "tutorial_settings"
        const val KEY_STAGE = "stage"
        const val KEY_STARTER_PACKS = "starter_packs_opened"
    }
}
