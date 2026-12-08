package com.saturne.cut.data.local

import android.content.Context
import androidx.core.content.edit
import com.saturne.cut.domain.tutorial.TutorialStage
import com.saturne.cut.domain.tutorial.TutorialStageStore

/** Avancement du tutoriel CinéClap, gardé sur l'appareil (stockage privé de l'app). */
class TutorialPrefs(context: Context) : TutorialStageStore {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Une valeur inconnue (version plus récente, fichier abîmé) relance le tutoriel depuis le début plutôt que de planter. */
    override var stage: TutorialStage
        get() = prefs.getString(KEY_STAGE, null)
            ?.let { saved -> TutorialStage.entries.firstOrNull { it.name == saved } }
            ?: TutorialStage.NOT_STARTED
        set(value) = prefs.edit { putString(KEY_STAGE, value.name) }

    private companion object {
        const val NAME = "tutorial_settings"
        const val KEY_STAGE = "stage"
    }
}
