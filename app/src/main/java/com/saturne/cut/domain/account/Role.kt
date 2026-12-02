package com.saturne.cut.domain.account

/**
 * Rôle d'un compte CUT, tel que stocké dans le profil distant (`users/{uid}.role`).
 * @property storageKey valeur écrite en base, indépendante du nom Kotlin (un renommage ne casse pas les données)
 */
enum class Role(val storageKey: String) {
    PLAYER("player"),
    TESTER("tester"),
    ADMIN("admin");

    companion object {
        /** Valeur inconnue ou absente : joueur, le rôle le moins privilégié (on ne donne jamais d'accès par erreur). */
        fun fromStorage(value: String?): Role = entries.firstOrNull { it.storageKey == value } ?: PLAYER
    }
}
