package com.saturne.cut.ui.components.battle

import androidx.compose.ui.graphics.Color

/** Palette du plateau. Les couleurs ne portent jamais seules l'information (formes, textes, icônes). */
object BattleColors {
    val Ink = Color(0xFF0D0F17)
    val Panel = Color(0xFF1A1E2C)
    val OnDark = Color(0xFFF4F5FA)
    val OnDarkMuted = Color(0xFFB4B8C8)

    val Atk = Color(0xFFF08A24)
    val Pv = Color(0xFF2FA55F)
    val PvHurt = Color(0xFFE2A21B)
    val PvCritical = Color(0xFFE0533D)
    val Flop = Color(0xFF8A8D99)

    val Energy = Color(0xFF2E8BFF)
    val EnergyDeep = Color(0xFF0A3A8F)
    val EnergyGlow = Color(0xFF7FC1FF)

    val Action = Color(0xFF7A3CE0)
    val Danger = Color(0xFFC8372D)

    val Mine = Color(0xFF3AA8FF)
    val Theirs = Color(0xFFE0604D)
    val Gold = Color(0xFFFFD25A)
    val ValidDrop = Color(0xFF58D68D)

    // --- Capacités mythiques : le rouge rubis de la carte mythique (CardRarity.MYTHIC), du plus sombre au plus lumineux ---
    val MythicDeep = Color(0xFF8E2C27)
    val Mythic = Color(0xFFE5483D)
    val MythicGlow = Color(0xFFFF8A7A)
    val MythicPale = Color(0xFFF0B8B0)

    // --- Palette Booster CUT (Cinéma & Métal) ---
    val CinemaPetrol = Color(0xFF09141B)
    val CinemaPetrolLight = Color(0xFF132832)
    val CinemaAmber = Color(0xFFC89552)
    val CinemaAmberGlow = Color(0xFFFFBE6A)
    val CinemaSilver = Color(0xFFD6DBDF)
    val CinemaSilverDark = Color(0xFF8A959E)
    val CinemaChrome = Color(0xFFF2F4F7)
    val FilmPerforation = Color(0xFF070E14)

    // --- Feedback Stats (Vert si bonus, Rouge si malus) ---
    val StatBonus = Color(0xFF2ECC71)
    val StatMalus = Color(0xFFE74C3C)
}
