package com.saturne.cut.data.account

import android.content.Context
import androidx.core.content.edit
import com.saturne.cut.domain.account.CollectionOwnershipStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Propriétaire de la collection locale et session de publication, dans les préférences de l'appareil.
 *
 * Deux fichiers : le propriétaire suit la collection dans la sauvegarde Android, mais l'identifiant de session
 * est exclu de la sauvegarde (`backup_rules.xml`, `data_extraction_rules.xml`). Sinon un appareil restauré
 * publierait sous la même session que l'appareil d'origine et les deux s'écraseraient. Un propriétaire sans
 * session signale donc une restauration.
 *
 * Écritures synchrones (`commit`) : le propriétaire doit être sur disque avant que la synchronisation démarre,
 * sinon un arrêt brutal ferait reprendre la collection du compte pour une collection invitée.
 */
class AccountPrefs(context: Context) : CollectionOwnershipStore {
    private val ownerPrefs = context.applicationContext.getSharedPreferences(OWNER_PREFS_NAME, Context.MODE_PRIVATE)
    private val devicePrefs = context.applicationContext.getSharedPreferences(DEVICE_PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun ownerUid(): String? = withContext(Dispatchers.IO) { ownerPrefs.getString(KEY_OWNER_UID, null) }

    override suspend fun sessionId(): String? = withContext(Dispatchers.IO) { devicePrefs.getString(KEY_SESSION_ID, null) }

    override suspend fun attach(uid: String, sessionId: String) = withContext(Dispatchers.IO) {
        // Session d'abord : un arrêt entre les deux écritures laisse au pire une session orpheline, jamais
        // un propriétaire sans session (qui serait pris pour une restauration)
        devicePrefs.edit(commit = true) { putString(KEY_SESSION_ID, sessionId) }
        ownerPrefs.edit(commit = true) { putString(KEY_OWNER_UID, uid) }
    }

    override suspend fun detach() = withContext(Dispatchers.IO) {
        ownerPrefs.edit(commit = true) { remove(KEY_OWNER_UID) }
        devicePrefs.edit(commit = true) { remove(KEY_SESSION_ID) }
    }

    private companion object {
        /** Sauvegardé avec la collection. */
        const val OWNER_PREFS_NAME = "account_session"

        /** Propre à l'appareil : exclu de la sauvegarde (même nom dans les règles XML). */
        const val DEVICE_PREFS_NAME = "account_device_session"
        const val KEY_OWNER_UID = "owner_uid"
        const val KEY_SESSION_ID = "session_id"
    }
}
