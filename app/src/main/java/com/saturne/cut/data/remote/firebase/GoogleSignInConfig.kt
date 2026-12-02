package com.saturne.cut.data.remote.firebase

import android.annotation.SuppressLint
import android.content.Context

/**
 * Identifiant du client OAuth « web » du projet Firebase, exigé par Google pour délivrer un jeton
 * que Firebase accepte.
 *
 * Il vient de la ressource `default_web_client_id`, générée par le plugin google-services seulement si
 * `google-services.json` contient ce client (fournisseur Google activé). La référencer à la compilation
 * casserait la build sans ce fichier : elle est donc cherchée par son nom à l'exécution.
 */
object GoogleSignInConfig {

    private const val WEB_CLIENT_ID_RESOURCE = "default_web_client_id"

    /**
     * Recherche par nom voulue (d'où la suppression de l'avertissement) : la ressource n'existe que
     * dans les builds configurées pour Google.
     * @return l'identifiant, ou null si la build n'en a pas : la connexion Google est alors masquée
     */
    @SuppressLint("DiscouragedApi")
    fun serverClientId(context: Context): String? {
        val resourceId = context.resources.getIdentifier(WEB_CLIENT_ID_RESOURCE, "string", context.packageName)
        if (resourceId == 0) return null
        return context.getString(resourceId).takeIf { it.isNotBlank() }
    }
}
