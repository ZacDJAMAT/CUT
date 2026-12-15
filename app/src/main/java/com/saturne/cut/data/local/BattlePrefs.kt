package com.saturne.cut.data.local

import android.content.Context
import androidx.core.content.edit

/** Réglages de combat gardés sur l'appareil. */
class BattlePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Dernier niveau d'adversaire choisi (1 au départ). */
    var level: Int
        get() = prefs.getInt(KEY_LEVEL, 1)
        set(value) = prefs.edit { putInt(KEY_LEVEL, value) }

    /** Force du deck adverse choisie : rang de [com.saturne.cut.domain.deck.OpponentDeckSetting] (équivalent au départ). */
    var deckSetting: Int
        get() = prefs.getInt(KEY_DECK_SETTING, 1)
        set(value) = prefs.edit { putInt(KEY_DECK_SETTING, value) }

    private companion object {
        const val NAME = "battle_settings"
        const val KEY_LEVEL = "ai_level"
        const val KEY_DECK_SETTING = "ai_deck_setting"
    }
}
