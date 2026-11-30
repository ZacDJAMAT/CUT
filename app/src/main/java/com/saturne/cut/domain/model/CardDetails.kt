package com.saturne.cut.domain.model

/** Une personne (avec son rôle) ou une œuvre (avec son année), illustrée par son image TMDB quand il y en a une. */
data class CardCredit(val name: String, val detail: String? = null, val imagePath: String? = null)

/** Une rubrique de la fiche d'une carte ; [title] est écrit au-dessus d'elle. */
sealed interface CardSection {
    val title: String

    /** Quelques lignes courtes : naissance, scénario, saga… */
    data class Lines(override val title: String, val lines: List<String>) : CardSection

    /** Synopsis ou biographie. */
    data class Story(override val title: String, val text: String) : CardSection

    /** Des personnes, en portraits. */
    data class People(override val title: String, val people: List<CardCredit>) : CardSection

    /** Des films et séries, en affiches. */
    data class Works(override val title: String, val works: List<CardCredit>) : CardSection
}

/** Tout ce que la fiche d'une carte affiche, en plus de ce qui est déjà écrit sur la carte. */
data class CardDetails(
    /** Courtes informations d'en-tête : date, durée, métier… */
    val headline: List<String> = emptyList(),
    val tagline: String? = null,
    val genres: List<String> = emptyList(),
    /** Les rubriques, dans l'ordre d'affichage. */
    val sections: List<CardSection> = emptyList(),
    /** Image horizontale TMDB de l'œuvre (pour une personne, de son œuvre la plus votée). */
    val backdropPath: String? = null,
)
