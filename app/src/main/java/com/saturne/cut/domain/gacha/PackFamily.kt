package com.saturne.cut.domain.gacha

/**
 * Type de cartes d'un pack : il ne tire que dans le pool de ce type. Un pack sans famille (`null`, packs gratuits) tire
 * dans tout le catalogue.
 */
enum class PackFamily { MOVIES, SERIES, PEOPLE }
