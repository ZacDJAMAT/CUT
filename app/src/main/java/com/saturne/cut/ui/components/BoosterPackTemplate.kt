package com.saturne.cut.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R

/**
 * Configuration visuelle d'un Booster Pack.
 * Teinte le cadre 3D aluminium, le texte principal et l'aura lumineuse.
 */
data class BoosterStyle(
    val name: String,
    val tintColor: Color?,           // Teinte appliquée au cadre 3D aluminium (null = Argenté d'origine)
    val metallicBrush: Brush,        // Pinceau dégradé pour le titre central "CUT"
    val glowColor: Color             // Couleur de l'aura lumineuse derrière le paquet
) {
    companion object {
        val Silver = BoosterStyle(
            name = "Silver Standard",
            tintColor = null, // Argent brut d'origine
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFD0D0D0),
                    Color(0xFFFFFFFF),
                    Color(0xFFA0A0A0),
                    Color(0xFFE5E5E5)
                )
            ),
            glowColor = Color(0xFF8A9EA7)
        )

        val Gold = BoosterStyle(
            name = "Gold Edition",
            tintColor = Color(0xFFFFC107), // Teinte dorée appliquée sur l'aluminium 3D
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFF8E1),
                    Color(0xFFFFD54F),
                    Color(0xFFFFB300),
                    Color(0xFFFFECB3),
                    Color(0xFFFF8F00)
                )
            ),
            glowColor = Color(0xFFFFC107)
        )

        val Diamond = BoosterStyle(
            name = "Diamond Pass",
            tintColor = Color(0xFF00E5FF), // Cyan Diamant Holographique
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE0F7FA),
                    Color(0xFF80DEEA),
                    Color(0xFF00E5FF),
                    Color(0xFFE1BEE7),
                    Color(0xFF80DEEA)
                )
            ),
            glowColor = Color(0xFF00E5FF)
        )

        val Ruby = BoosterStyle(
            name = "Ruby Collector",
            tintColor = Color(0xFFFF1744), // Rouge Rubis Intense
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFF8A80),
                    Color(0xFFFF5252),
                    Color(0xFFFF1744),
                    Color(0xFFFF8A80)
                )
            ),
            glowColor = Color(0xFFFF1744)
        )
    }
}

// Limites (fraction de la hauteur du cadre) des bandes de fermeture sans fond : ajuster au besoin
private const val SEAL_TOP_FRACTION = 0.065f
private const val SEAL_BOTTOM_FRACTION = 0.9398f

/**
 * Composant Template du Booster Pack (Incrustation 3D du fond + Teintage des bandes).
 */
@Composable
fun BoosterPackTemplate(
    style: BoosterStyle,
    modifier: Modifier = Modifier,
    title: String = "CUT",
    subtitle: String = "CINÉ ULTIMATE TEAM"
) {
    Box(
        modifier = modifier
            .width(270.dp)
            .height(465.dp)
            .clipToBounds()
            .graphicsLayer {
                // CompositingStrategy.Offscreen permet la fusion propre des calques (BlendMode.Multiply)
                compositingStrategy = CompositingStrategy.Offscreen
            },
        contentAlignment = Alignment.Center
    ) {
        // --- COUCHE 1 : Illustration de fond Cinema, découpée selon l'alpha du cadre (DstIn) ---
        // Là où le cadre est transparent (hors sachet, perforations), le fond disparaît.
        val frameMask = ImageBitmap.imageResource(id = R.drawable.frame_booster_3d)
        Image(
            painter = painterResource(id = R.drawable.bg_booster_cinema),
            contentDescription = "Fond de booster cinéma",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    // Les bandes de fermeture (haut/bas) sont exclues : elles gardent la couleur du cadre
                    clipRect(
                        top = size.height * SEAL_TOP_FRACTION,
                        bottom = size.height * SEAL_BOTTOM_FRACTION
                    ) {
                        this@drawWithContent.drawContent()
                        drawImage(
                            image = frameMask,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
        )

        // --- COUCHE 2 : Cadre 3D Aluminium unique dessiné PAR-DESSUS en BlendMode.Multiply ---
        Image(
            painter = painterResource(id = R.drawable.frame_booster_3d),
            contentDescription = "Cadre 3D Aluminium",
            contentScale = ContentScale.FillBounds,
            colorFilter = style.tintColor?.let { color ->
                ColorFilter.tint(color, BlendMode.Modulate)
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    blendMode = BlendMode.Multiply
                }
        )

        // --- COUCHE 3 : Typographie centrale "CUT" + Sous-titre avec ombre 3D ---
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = title,
                style = TextStyle(
                    brush = style.metallicBrush,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = 4.sp,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.9f),
                        offset = Offset(3f, 5f),
                        blurRadius = 8f
                    )
                )
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                style = TextStyle(
                    brush = style.metallicBrush,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.9f),
                        offset = Offset(2f, 3f),
                        blurRadius = 5f
                    )
                )
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
fun BoosterPackTemplatePreview() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(16.dp)
    ) {
        BoosterPackTemplate(style = BoosterStyle.Silver)
        BoosterPackTemplate(style = BoosterStyle.Gold)
        BoosterPackTemplate(style = BoosterStyle.Diamond)
    }
}