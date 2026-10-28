package com.saturne.cut.ui.theme

import androidx.compose.ui.graphics.Color
import com.saturne.cut.domain.model.CardRarity

data class RarityPalette(
    val background: Color,
    val accent: Color
)

fun CardRarity.toPalette(): RarityPalette = when (this) {
    CardRarity.COMMON -> RarityPalette(
        background = Color(0xFF70727A), // Gris Ardoise
        accent = Color(0xFFE3E4E8)
    )
    CardRarity.RARE -> RarityPalette(
        background = Color(0xFF4B73A3), // Bleu Saphir
        accent = Color(0xFFCFE0F3)
    )
    CardRarity.EPIC -> RarityPalette(
        background = Color(0xFF75599F), // Violet Améthyste
        accent = Color(0xFFE0D2F3)
    )
    CardRarity.LEGENDARY -> RarityPalette(
        background = Color(0xFFBF9A4A), // Or Impérial
        accent = Color(0xFFFFF1CF)
    )
    CardRarity.MYTHIC -> RarityPalette(
        background = Color(0xFF8E2C27), // Rouge Rubis
        accent = Color(0xFFF0B8B0)
    )
}