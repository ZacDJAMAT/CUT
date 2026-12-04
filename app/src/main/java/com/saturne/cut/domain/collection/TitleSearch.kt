package com.saturne.cut.domain.collection

import java.text.Normalizer

/**
 * Recherche par titre sans tenir compte des accents ni de la casse : « aste » trouve « Astérix », « LEON » trouve « Léon ».
 * Kotlin pur ; la base SQLite reçoit un motif GLOB ([globPattern]) plutôt qu'une colonne normalisée, ce qui évite une migration.
 */
object TitleSearch {

    private val DIACRITICS = Regex("\\p{Mn}+")

    /** Variantes accentuées (minuscules) de chaque lettre de base ; les majuscules sont ajoutées à la construction du motif. */
    private val ACCENTED = mapOf(
        'a' to "àáâãäåā", 'c' to "çćč", 'e' to "èéêëēėę", 'i' to "ìíîïī", 'n' to "ñń",
        'o' to "òóôõöøō", 'u' to "ùúûüū", 'y' to "ýÿ", 's' to "šś", 'z' to "žźż",
    )

    /** Texte sans accents et en minuscules, pour comparer deux titres en mémoire. */
    fun fold(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase()

    /** Vrai si [title] contient [query], accents et casse ignorés ; une recherche vide trouve tout. */
    fun matches(title: String, query: String): Boolean = fold(title).contains(fold(query.trim()))

    /**
     * Motif GLOB SQLite (`title GLOB :motif`) qui trouve [query] n'importe où dans le titre : chaque lettre devient la classe
     * de toutes ses formes (« e » → `[eEèéêë…ÈÉÊË…]`), et les caractères spéciaux de GLOB (`*`, `?`, `[`) sont neutralisés.
     */
    fun globPattern(query: String): String = buildString {
        append('*')
        for (char in query.trim()) {
            val base = fold(char.toString()).singleOrNull()
            val variants = base?.let { ACCENTED[it] }
            when {
                char == '*' || char == '?' || char == '[' -> append('[').append(char).append(']')
                base != null && base.isLetter() -> {
                    val forms = base + (variants ?: "")
                    append('[').append(forms).append(forms.uppercase()).append(']')
                }
                else -> append(char)
            }
        }
        append('*')
    }
}
