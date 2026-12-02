package com.saturne.cut.domain.account

/** Raison du refus d'un pseudo. */
enum class DisplayNameIssue { TOO_SHORT, TOO_LONG }

/**
 * Règles du pseudo, identiques à celles de `firestore.rules` (3 à 20 caractères) :
 * les vérifier ici évite un aller-retour réseau refusé par le serveur.
 */
object DisplayNameRules {
    const val MIN_LENGTH_CHARS = 3
    const val MAX_LENGTH_CHARS = 20

    /** Pseudo de repli quand l'adresse e-mail ne donne rien d'exploitable. */
    const val FALLBACK_NAME = "Cinéphile"

    private val WHITESPACE = Regex("\\s+")
    private val NOT_NAME_CHAR = Regex("[^\\p{L}\\p{N}_\\- ]")

    /** Retire les espaces superflus : « Jean   Luc » et « Jean Luc » sont le même pseudo. */
    fun clean(raw: String): String = raw.trim().replace(WHITESPACE, " ")

    /**
     * @return null si le pseudo nettoyé est valide, sinon la raison du refus.
     * La longueur se compte en caractères Unicode (points de code), comme `size()` dans les règles Firestore :
     * un emoji compte pour un, pas pour deux.
     */
    fun validate(raw: String): DisplayNameIssue? {
        val length = clean(raw).codePointLength()
        return when {
            length < MIN_LENGTH_CHARS -> DisplayNameIssue.TOO_SHORT
            length > MAX_LENGTH_CHARS -> DisplayNameIssue.TOO_LONG
            else -> null
        }
    }

    /**
     * Pseudo proposé à l'inscription : le début de l'adresse e-mail, débarrassé des caractères
     * spéciaux (« jean.dupont+cut@… » donne « jeandupontcut »), tronqué à la longueur maximale.
     */
    fun defaultFor(email: String): String {
        val prefix = clean(email.substringBefore('@').replace(NOT_NAME_CHAR, ""))
            .takeCodePoints(MAX_LENGTH_CHARS)
            .trim()
        return if (validate(prefix) == null) prefix else FALLBACK_NAME
    }

    /** Initiale de l'avatar (premier caractère Unicode, en majuscule) ; null pour un pseudo vide. */
    fun initialOf(displayName: String): String? {
        val trimmed = displayName.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.takeCodePoints(1).uppercase()
    }

    private fun String.codePointLength(): Int = codePointCount(0, length)

    private fun String.takeCodePoints(count: Int): String =
        if (codePointLength() <= count) this else substring(0, offsetByCodePoints(0, count))
}
