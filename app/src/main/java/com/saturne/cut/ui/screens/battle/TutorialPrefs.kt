package com.saturne.cut.ui.screens.battle

import android.content.Context

/**
 * Mémorise que le tutoriel a été vu (SharedPreferences, sans nouvelle dépendance).
 * Toute erreur de stockage est avalée : on retombe sur une mémoire de processus.
 */
object TutorialPrefs {
    private const val FILE = "cineclap_prefs"
    private const val KEY_SEEN = "battle_tutorial_seen"
    @Volatile private var memorySeen = false

    fun hasSeen(context: Context): Boolean {
        if (memorySeen) return true
        return try {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_SEEN, false).also { memorySeen = it }
        } catch (_: Throwable) {
            false
        }
    }

    fun markSeen(context: Context) {
        memorySeen = true
        try {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_SEEN, true).apply()
        } catch (_: Throwable) {
            // Stockage indisponible : la mémoire de processus suffit pour cette session
        }
    }
}
