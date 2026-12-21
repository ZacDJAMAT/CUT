package com.saturne.cut.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackTier

/**
 * Configuration visuelle d'un Booster Pack : dégradé du logo « CUT » et, pour les niveaux précieux, la matière
 * complète du sachet.
 *
 * @property material matière du sachet (fond, cadre, bandes de fermeture et reflet réglés ensemble) ; null = sachet
 * d'origine (fond cinéma et aluminium sans filtre), celui du pack Standard.
 */
data class BoosterStyle(
    val name: String,
    val metallicBrush: Brush, // Pinceau dégradé appliqué au logo CUT et au sous-titre
    val material: PackMaterial? = null
) {
    companion object {
        val Silver = BoosterStyle(
            name = "Silver Standard",
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFD0D0D0),
                    Color(0xFFFFFFFF),
                    Color(0xFFA0A0A0),
                    Color(0xFFE5E5E5)
                )
            )
        )

        /** Or poli : jaune doré franc, contre-reflet sombre qui alterne avec le reflet, bandes de fermeture dorées. */
        val Gold = BoosterStyle(
            name = "Gold Edition",
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFFFF2),
                    Color(0xFFFFD84D),
                    Color(0xFFFFFFFF),
                    Color(0xFFB87E0C),
                    Color(0xFFFFE58A)
                )
            ),
            material = PackMaterial(
                backgroundShadow = Color(0xFF3A1C00),
                backgroundMid = Color(0xFFEAAE20),
                frameShadow = Color(0xFF4A2A00),
                frameLight = Color(0xFFFFE48A),
                sheen = Color(0xFFFFF8DC).copy(alpha = 0.30f),
                shade = Color(0xFF3A1C00).copy(alpha = 0.55f)
            )
        )

        /** Glace : sachet clair et froid, chrome bleuté, reflet plus franc. */
        val Diamond = BoosterStyle(
            name = "Diamond Pass",
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFD8F3FF),
                    Color(0xFF9ED8F2),
                    Color(0xFFFFFFFF),
                    Color(0xFFB8D6F0)
                )
            ),
            material = PackMaterial(
                backgroundShadow = Color(0xFF0A1826),
                backgroundMid = Color(0xFF92C4DC),
                frameShadow = Color(0xFF163040),
                frameLight = Color(0xFFE6F7FF),
                sheen = Color(0xFFE8F8FF).copy(alpha = 0.28f)
            )
        )

        /** Rubis : cramoisi profond (pas la brique de la rareté Mythique), bandes rosées, reflet le plus vif. */
        val Ruby = BoosterStyle(
            name = "Ruby Collector",
            metallicBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFE3E8),
                    Color(0xFFFF9AAE),
                    Color(0xFFFFFFFF),
                    Color(0xFFE0566F),
                    Color(0xFFFFD0DA)
                )
            ),
            material = PackMaterial(
                backgroundShadow = Color(0xFF1A0008),
                backgroundMid = Color(0xFFB0103A),
                frameShadow = Color(0xFF4A0614),
                frameLight = Color(0xFFFFB8C6),
                sheen = Color(0xFFFFB0C4).copy(alpha = 0.32f)
            )
        )
    }
}

/** Style du pack (logo et fond) de ce niveau ; source unique partagée par la boutique et l'ouverture. */
fun PackTier.boosterStyle(): BoosterStyle = when (this) {
    PackTier.STANDARD -> BoosterStyle.Silver
    PackTier.GOLD -> BoosterStyle.Gold
    PackTier.DIAMOND -> BoosterStyle.Diamond
    PackTier.RUBY -> BoosterStyle.Ruby
}

// Limites (fraction de la hauteur du cadre) des bandes de fermeture sans fond : ajuster au besoin
internal const val SEAL_TOP_FRACTION = 0.065f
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
    val material = style.material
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
            colorFilter = material?.backgroundFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithCache {
                    val sheen = material?.sheenBrush(size)
                    val shade = material?.shadeBrush(size)
                    onDrawWithContent {
                        // Les bandes de fermeture (haut/bas) sont exclues : elles gardent la couleur du cadre
                        clipRect(
                            top = size.height * SEAL_TOP_FRACTION,
                            bottom = size.height * SEAL_BOTTOM_FRACTION
                        ) {
                            this@onDrawWithContent.drawContent()
                            sheen?.let { drawRect(it, blendMode = BlendMode.Screen) }
                            shade?.let { drawRect(it, blendMode = BlendMode.Multiply) }
                            drawImage(
                                image = frameMask,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    }
                }
        )

        // --- COUCHE 2 : Cadre 3D (aluminium, ou métal du niveau) dessiné PAR-DESSUS en BlendMode.Multiply ---
        // Ses plis ombrent le fond. Les bandes de fermeture (haut et bas) gardent l'aluminium d'origine quel que soit le
        // niveau : seule la partie entre elles prend le métal du niveau.
        FrameLayer(colorFilter = null, sealsOnly = material != null)
        if (material != null) FrameLayer(colorFilter = material.frameFilter, sealsOnly = false, betweenSeals = true)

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

@Preview(showBackground = true, backgroundColor = 0xFF121212, widthDp = 1180)
@Composable
fun BoosterPackTemplatePreview() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(16.dp)
    ) {
        PackTier.entries.forEach { BoosterPackTemplate(style = it.boosterStyle()) }
    }
}

/**
 * Cadre 3D posé en Multiply. [sealsOnly] : seulement les bandes de fermeture ; [betweenSeals] : seulement la partie entre
 * elles ; ni l'un ni l'autre : tout le cadre.
 */
@Composable
private fun FrameLayer(colorFilter: ColorFilter?, sealsOnly: Boolean, betweenSeals: Boolean = false) {
    Image(
        painter = painterResource(id = R.drawable.frame_booster_3d),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        colorFilter = colorFilter,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { blendMode = BlendMode.Multiply }
            .drawWithContent {
                val top = size.height * SEAL_TOP_FRACTION
                val bottom = size.height * SEAL_BOTTOM_FRACTION
                when {
                    betweenSeals -> clipRect(top = top, bottom = bottom) { this@drawWithContent.drawContent() }
                    sealsOnly -> {
                        clipRect(bottom = top) { this@drawWithContent.drawContent() }
                        clipRect(top = bottom) { this@drawWithContent.drawContent() }
                    }
                    else -> drawContent()
                }
            },
    )
}
