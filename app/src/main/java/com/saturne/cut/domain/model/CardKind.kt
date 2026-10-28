package com.saturne.cut.domain.model

enum class CardKind(val label: String) {
    MOVIE("Film"),
    SERIES("Série"),
    ACTOR("Acteur"),
    DIRECTOR("Réalisateur");

    val isPerson: Boolean
        get() = this == ACTOR || this == DIRECTOR
}