package com.saturne.cut.data.local

import android.content.Context
import androidx.core.content.edit
import com.saturne.cut.domain.gacha.LocalPackRefillStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Ancres de recharge des packs de l'appareil, par propriétaire (préférences privées de l'app). */
class PackRefillPrefs(context: Context) : LocalPackRefillStore {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    private val _anchors = MutableStateFlow(
        prefs.all.entries
            .mapNotNull { (key, value) -> if (key.startsWith(KEY_PREFIX) && value is Long) key.removePrefix(KEY_PREFIX) to value else null }
            .toMap()
    )

    override val anchors: StateFlow<Map<String, Long>> = _anchors.asStateFlow()

    override suspend fun save(owner: String, anchorMs: Long) {
        withContext(Dispatchers.IO) { prefs.edit(commit = true) { putLong(KEY_PREFIX + owner, anchorMs) } }
        _anchors.update { it + (owner to anchorMs) }
    }

    private companion object {
        const val NAME = "pack_refill"
        const val KEY_PREFIX = "anchor:"
    }
}
