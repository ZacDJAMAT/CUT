package com.saturne.cut.domain.model

/** Une information révélée pendant l'animation d'une carte légendaire (ex. « GENRE » / « Drame · Crime »). */
data class LegendaryInfoItem(
    val label: String,
    val value: String,
    /** Vrai quand [value] est un emoji de drapeau : affiché en très grand. */
    val isFlag: Boolean = false,
    /** Version courte affichée pendant le défilement de la pellicule (l'année d'une date) ; [value] sinon. */
    val shortValue: String? = null
)
