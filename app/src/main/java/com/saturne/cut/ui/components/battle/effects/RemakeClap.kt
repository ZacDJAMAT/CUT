package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.board.drawStripedBar
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Carte qui revient : son siège ([index] dans la grille de son camp) et sa face flop [before]. */
@Immutable
data class RevivedSeat(val mine: Boolean, val index: Int, val before: CardFaceUi)

/** Remake : les cartes qui reviennent. [frozenAtMs] : instant figé de l'animation, pour les aperçus ; null en partie. */
@Immutable
data class RemakeUi(val revived: List<RevivedSeat>, val frozenAtMs: Int? = null)

/*
 * Partition de l'animation, en ms : une aura dorée s'éveille autour de la carte, le clap arrive et claque, un flash de flashball aveugle et
 * avale le clap, la vue revient sur la carte encore flop, puis le tampon se décolle, s'envole et la carte revit.
 */
internal const val REMAKE_MILLIS = 2800L
/** Le tampon se décolle : la face flop laisse place à la carte revenue (et les totaux de la salle changent). */
internal const val REMAKE_SWAP_MILLIS = 1450
private const val AURA_ON = 350
private const val CLAP_IN_START = 220
private const val CLAP_IN_END = 520
private const val SLAM_START = 620
private const val SLAM = 750
/** Fin de l'aveuglement total : le clap a disparu sous le blanc, la vue commence à revenir. */
private const val BLIND_END = 920
private const val FLASH_END = 1420
private const val STAMP_FLY = 1620
private const val STAMP_GONE = 2050
private const val COLOR_END = 2100
private const val PV_START = 1650
private const val PV_END = 2300
private const val AURA_OUT_START = 2400

private const val OPEN_DEG = -32f
private const val SPARKS = 26
private const val RAYS = 12
private const val MOTES = 14

private fun span(ms: Float, start: Int, end: Int): Float = ((ms - start) / (end - start)).coerceIn(0f, 1f)

private fun eased(ms: Float, start: Int, end: Int): Float = FastOutSlowInEasing.transform(span(ms, start, end))

/** Horloge de l'animation (ms) : repart de zéro à chaque nouveau Remake ; à la fin sans Remake ou sans animations. */
@Composable
internal fun rememberRemakeClock(ui: RemakeUi?, motion: Boolean): State<Float> {
    val end = REMAKE_MILLIS.toFloat()
    val clock = remember(ui) { Animatable(ui?.frozenAtMs?.toFloat() ?: if (ui == null || !motion) end else 0f) }
    LaunchedEffect(clock) {
        if (ui != null && ui.frozenAtMs == null && motion) clock.animateTo(end, tween(REMAKE_MILLIS.toInt(), easing = LinearEasing))
    }
    return clock.asState()
}

/**
 * La carte qui revient, vue depuis son siège : flop jusqu'à ce que le tampon se décolle, puis vivante sous un voile gris
 * qui s'efface (les couleurs reviennent) pendant que ses PV remontent de zéro.
 */
@Composable
internal fun RevivingCard(card: CardFaceUi, before: CardFaceUi, clock: State<Float>, width: Dp, modifier: Modifier = Modifier) {
    val back by remember(clock) { derivedStateOf { clock.value >= REMAKE_SWAP_MILLIS } }
    val veiled by remember(clock) { derivedStateOf { clock.value < COLOR_END } }
    val pv by remember(clock, card.pv) { derivedStateOf { (card.pv * eased(clock.value, PV_START, PV_END)).roundToInt() } }
    Box(modifier) {
        if (!back) {
            BattleCard(card = before, size = CardSize.BOARD, width = width)
        } else {
            BattleCard(card = card.copy(pv = pv), size = CardSize.BOARD, width = width)
            if (veiled) BattleCard(
                card = before, size = CardSize.BOARD, width = width, flopStamp = false,
                modifier = Modifier
                    .graphicsLayer { alpha = 1f - eased(clock.value, REMAKE_SWAP_MILLIS, COLOR_END) }
                    .clearAndSetSemantics {},
            )
        }
    }
}

/** Force du flash (0 à 1) : montée sèche, aveuglement tenu, puis la vue revient lentement. */
private fun flashPower(now: Float): Float {
    if (now < SLAM || now >= FLASH_END) return 0f
    if (now < BLIND_END) return span(now, SLAM, SLAM + 35)
    val fade = 1f - span(now, BLIND_END, FLASH_END)
    return fade * fade
}

/** Part du blanc posé sur tout l'écran au plus fort du flash. */
private const val WASH_ALPHA = 0.68f

/** Le voile blanc plein écran du flash : c'est lui qui éblouit au-delà de la salle. Même horloge que la salle. */
@Composable
internal fun RemakeFlashWash(ui: RemakeUi, modifier: Modifier = Modifier) {
    val clock = rememberRemakeClock(ui, motion = true)
    Spacer(modifier.drawBehind {
        val power = flashPower(clock.value)
        if (power > 0f) drawRect(Color.White, alpha = WASH_ALPHA * power)
    })
}

private val AuraGold = Color(0xFFFFC94A)
private val AuraPale = Color(0xFFFFEFB8)
private val SlateTop = Color(0xFF2A2F36)
private val SlateBottom = Color(0xFF07090C)
private val GiltLight = Color(0xFFF3DB94)

/**
 * Aura dorée, clap, flash aveuglant et tampon arraché, dessinés par-dessus la salle aux places exactes des cartes ; la
 * lumière déborde volontairement de la colonne. [slotW], [slotH] et [gap] : les mesures de la grille des sièges.
 */
@Composable
internal fun RemakeOverlay(ui: RemakeUi, ms: () -> Float, slotW: Dp, slotH: Dp, gap: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    Spacer(
        modifier.drawWithCache {
            val sw = slotW.toPx()
            val sh = slotH.toPx()
            val g = gap.toPx()
            // Même géométrie que la grille : l'adverse (en haut) est retournée, la rangée près de la stèle se remplit en premier
            val centers = ui.revived.map { seat ->
                val x = size.width / 2f + (seat.index % 2 - 0.5f) * (sw + g)
                val y = if (seat.mine) size.height - (2 * sh + g) + (seat.index / 2 + 0.5f) * sh + (seat.index / 2) * g
                else (1 - seat.index / 2 + 0.5f) * sh + (1 - seat.index / 2) * g
                Offset(x, y)
            }
            // Aura : une clarté ovale centrée sur la carte et de fins rayons qui s'en échappent
            val glowR = sw * 1.15f
            val glow = Brush.radialGradient(
                0f to Color.Transparent, 0.45f to AuraGold.copy(alpha = 0.38f), 0.7f to AuraGold.copy(alpha = 0.13f),
                1f to Color.Transparent, center = Offset.Zero, radius = glowR,
            )
            val rayR = sw * 1.45f
            val ray = Path().apply {
                moveTo(0f, 0f)
                lineTo(-sw * 0.07f, -rayR)
                lineTo(sw * 0.07f, -rayR)
                close()
            }
            val rayLight = Brush.radialGradient(
                // Rien sur l'affiche : les rayons naissent au bord de la carte
                0f to Color.Transparent, 0.42f to Color.Transparent, 0.62f to AuraPale, 1f to Color.Transparent, center = Offset.Zero, radius = rayR,
            )

            // Clap : un peu plus large que la carte, centré sur elle
            val clapW = sw * 1.22f
            val barH = clapW * 0.15f
            val bodyH = clapW * 0.62f
            val radius = CornerRadius(4.dp.toPx())
            val slate = Brush.verticalGradient(listOf(SlateTop, SlateBottom), startY = 0f, endY = bodyH)
            val gilt = Brush.linearGradient(listOf(GiltLight, BattleColors.Gold, Color(0xFF5E4214), BattleColors.Gold))
            val sheen = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.18f), Color.Transparent), start = Offset.Zero, end = Offset(clapW * 0.7f, bodyH),
            )
            // Le même tampon que celui de la carte, pour que le relais soit invisible
            val stamp = measurer.measure(
                "FLOP", TextStyle(color = BattleColors.PvCritical, fontSize = 11.sp, fontWeight = FontWeight.Black),
                softWrap = false, maxLines = 1,
            )

            // Flash : un cœur blanc opaque, un halo qui noie la salle et ses voisines, des traînées d'objectif
            // Le halo tient dans le plateau, qui couperait net ce qui le dépasse : au-delà, c'est le voile plein écran
            val haloR = sw * 2.4f
            val halo = Brush.radialGradient(
                0f to Color.White, 0.22f to Color.White.copy(alpha = 0.92f), 0.45f to Color(0xFFFFF4DC).copy(alpha = 0.55f),
                0.72f to Color(0xFFCFE4FF).copy(alpha = 0.18f), 1f to Color.Transparent,
                center = Offset.Zero, radius = haloR,
            )
            val coreR = sw * 1.8f
            val core = Brush.radialGradient(
                0f to Color.White, 0.3f to Color.White, 0.62f to Color.White.copy(alpha = 0.72f), 1f to Color.Transparent,
                center = Offset.Zero, radius = coreR,
            )
            val streakR = sw * 5.5f
            val streak = Brush.radialGradient(
                0f to Color.White, 0.35f to Color(0xFFDDEBFF).copy(alpha = 0.6f), 1f to Color.Transparent,
                center = Offset.Zero, radius = streakR,
            )
            val rim = Stroke(1.8.dp.toPx())
            val thin = Stroke(1.dp.toPx())

            /** L'aura divine : elle s'éveille, respire pendant toute la scène puis s'éteint ; la carte reste lisible dessous. */
            fun DrawScope.drawAura(c: Offset, now: Float) {
                val strength = eased(now, 0, AURA_ON) * (1f - eased(now, AURA_OUT_START, REMAKE_MILLIS.toInt()))
                if (strength <= 0f) return
                val breath = 0.9f + 0.1f * sin(now / 190f)
                translate(c.x, c.y) {
                    scale(1f, 1.3f, pivot = Offset.Zero) { drawCircle(glow, glowR, Offset.Zero, alpha = strength * breath, blendMode = BlendMode.Plus) }
                    rotate(now / 90f, pivot = Offset.Zero) {
                        for (i in 0 until RAYS) rotate(i * 360f / RAYS, pivot = Offset.Zero) {
                            // Un rayon sur deux plus discret et plus court
                            scale(if (i % 2 == 0) 1f else 0.74f, pivot = Offset.Zero) {
                                drawPath(ray, rayLight, alpha = (if (i % 2 == 0) 0.55f else 0.35f) * strength * breath, blendMode = BlendMode.Plus)
                            }
                        }
                    }
                }
                // Halo qui épouse la carte : des contours de plus en plus larges et légers, sans flou coûteux
                val step = 1.8.dp.toPx()
                for (i in 0..5) {
                    val out = step * i
                    drawRoundRect(
                        if (i == 0) AuraPale else AuraGold, Offset(c.x - sw / 2f - out, c.y - sh / 2f - out), Size(sw + 2 * out, sh + 2 * out),
                        CornerRadius(5.dp.toPx() + out), style = Stroke(step), alpha = strength * breath * (0.85f - 0.14f * i),
                        blendMode = BlendMode.Plus,
                    )
                }
                // Grains de lumière qui s'élèvent autour de la carte
                for (i in 0 until MOTES) {
                    val seed = (i * 0.618034f) % 1f
                    val rise = (seed + now / (1300f + 500f * ((i % 3) / 3f))) % 1f
                    val x = c.x + ((i * 0.754877f) % 1f - 0.5f) * sw * 1.5f + sin(now / 260f + i) * 2.dp.toPx()
                    val y = c.y + sh * (0.6f - 1.4f * rise)
                    drawCircle(
                        if (i % 3 == 0) Color.White else AuraPale, (0.7f + seed) * density, Offset(x, y),
                        alpha = strength * sin(rise * PI.toFloat()), blendMode = BlendMode.Plus,
                    )
                }
            }

            fun DrawScope.drawStamp(c: Offset, now: Float) {
                if (now < REMAKE_SWAP_MILLIS) return
                // Il se décolle en tremblant, puis s'arrache : il s'envole en tournant et retombe en s'effaçant
                val lift = eased(now, REMAKE_SWAP_MILLIS, STAMP_FLY)
                val t = span(now, STAMP_FLY, STAMP_GONE)
                val alpha = 1f - t * t
                if (alpha <= 0f) return
                val tremble = if (t == 0f) sin(now / 9f) * 5f * lift else 0f
                val dx = t * sw * 0.9f
                val dy = -lift * 6.dp.toPx() - sh * 1.1f * t + sh * 1.4f * t * t
                translate(c.x + dx, c.y + dy) {
                    rotate(-18f + tremble + 210f * t, pivot = Offset.Zero) {
                        scale(1f + 0.45f * lift - 0.3f * t, pivot = Offset.Zero) {
                            val w = stamp.size.width + 8.dp.toPx()
                            val h = stamp.size.height + 2.dp.toPx()
                            val corner = CornerRadius(3.dp.toPx())
                            // L'ombre s'écarte à mesure que le tampon quitte la carte
                            drawRoundRect(
                                Color.Black, Offset(-w / 2f + 3.dp.toPx() * lift, -h / 2f + 5.dp.toPx() * lift), Size(w, h), corner,
                                alpha = 0.35f * lift * alpha,
                            )
                            drawRoundRect(Color.Black, Offset(-w / 2f, -h / 2f), Size(w, h), corner, alpha = 0.55f * alpha)
                            drawRoundRect(BattleColors.PvCritical, Offset(-w / 2f, -h / 2f), Size(w, h), corner, style = rim, alpha = alpha)
                            drawText(stamp, topLeft = Offset(-stamp.size.width / 2f, -stamp.size.height / 2f), alpha = alpha)
                        }
                    }
                }
                // Poussière d'or arrachée avec lui
                val dust = span(now, STAMP_FLY, STAMP_GONE + 150)
                if (dust > 0f && dust < 1f) for (i in 0 until 12) {
                    val angle = i * 0.5236f + 0.3f * (i % 3)
                    val reach = sw * (0.25f + 0.65f * dust) * (0.7f + 0.3f * (i % 2))
                    drawCircle(
                        if (i % 3 == 0) Color.White else BattleColors.Gold, (2.2f - 1.4f * dust) * density,
                        Offset(c.x + cos(angle) * reach, c.y + sin(angle) * reach + sh * 0.35f * dust * dust), alpha = 1f - dust,
                    )
                }
            }

            fun DrawScope.drawClap(c: Offset, now: Float) {
                val enter = eased(now, CLAP_IN_START, CLAP_IN_END)
                // Il disparaît au plus fort du flash : on ne le voit jamais partir
                if (enter <= 0f || now >= BLIND_END - 60) return
                // Il se lève un peu puis claque d'un coup
                val angle = if (now < SLAM_START) OPEN_DEG else OPEN_DEG * (1f - FastOutLinearInEasing.transform(span(now, SLAM_START, SLAM)))
                val alpha = (enter * 3f).coerceAtMost(1f)
                translate(c.x - clapW / 2f, c.y - bodyH / 2f) {
                    scale(1.7f - 0.7f * enter, pivot = Offset(clapW / 2f, bodyH / 2f)) {
                        // Ombre portée puis ardoise noire à double filet
                        drawRoundRect(Color.Black, Offset(2.dp.toPx(), 4.dp.toPx()), Size(clapW, bodyH), radius, alpha = 0.45f * alpha)
                        drawRoundRect(slate, size = Size(clapW, bodyH), cornerRadius = radius, alpha = alpha)
                        drawRoundRect(sheen, size = Size(clapW, bodyH), cornerRadius = radius, alpha = alpha)
                        drawRoundRect(gilt, size = Size(clapW, bodyH), cornerRadius = radius, style = rim, alpha = alpha)
                        val inset = 3.dp.toPx()
                        drawRoundRect(
                            gilt, Offset(inset, barH + inset), Size(clapW - 2 * inset, bodyH - barH - 2 * inset), CornerRadius(2.dp.toPx()),
                            style = thin, alpha = 0.7f * alpha,
                        )
                        // Les lignes d'une ardoise de tournage, sans texte
                        val fieldTop = barH + inset
                        val fieldH = bodyH - fieldTop - inset
                        for (k in 1..2) {
                            val y = fieldTop + fieldH * k / 3f
                            drawLine(Color.White, Offset(inset * 2, y), Offset(clapW - inset * 2, y), thin.width, alpha = 0.35f * alpha)
                        }
                        val split = clapW * 0.5f
                        drawLine(Color.White, Offset(split, fieldTop + fieldH * 2 / 3f), Offset(split, bodyH - inset), thin.width, alpha = 0.35f * alpha)
                        if (alpha >= 0.5f) {
                            drawStripedBar(left = 0f, top = 0f, width = clapW, height = barH, stripeCount = 5)
                            rotate(angle, pivot = Offset(3.dp.toPx(), barH / 2f)) {
                                drawStripedBar(left = 0f, top = -barH * 0.95f, width = clapW, height = barH, stripeCount = 5)
                            }
                        }
                        drawCircle(GiltLight, 2.6.dp.toPx(), Offset(3.5.dp.toPx(), 0f), alpha = alpha)
                    }
                }
            }

            fun DrawScope.drawFlash(c: Offset, now: Float) {
                val power = flashPower(now)
                if (power <= 0f) return
                val grow = FastOutSlowInEasing.transform(span(now, SLAM, BLIND_END))
                translate(c.x, c.y) {
                    scale(0.45f + 0.55f * grow, pivot = Offset.Zero) { drawCircle(halo, haloR, Offset.Zero, alpha = power) }
                    drawCircle(core, coreR, Offset.Zero, alpha = power)
                    scale(1f, 0.045f, pivot = Offset.Zero) { drawCircle(streak, streakR, Offset.Zero, alpha = power, blendMode = BlendMode.Plus) }
                    scale(0.04f, 0.4f, pivot = Offset.Zero) { drawCircle(streak, streakR, Offset.Zero, alpha = power, blendMode = BlendMode.Plus) }
                    for (turn in 0..1) rotate(if (turn == 0) 38f else -38f, pivot = Offset.Zero) {
                        scale(0.55f, 0.018f, pivot = Offset.Zero) { drawCircle(streak, streakR, Offset.Zero, alpha = power, blendMode = BlendMode.Plus) }
                    }
                }
            }

            /** L'explosion qui accompagne le flash : deux ondes de choc et une gerbe d'étincelles qui retombent. */
            fun DrawScope.drawExplosion(c: Offset, now: Float) {
                val t = span(now, SLAM, FLASH_END)
                if (now < SLAM || t >= 1f) return
                val grow = 1f - (1f - t) * (1f - t) * (1f - t)
                val fade = 1f - t
                for (ring in 0..1) {
                    drawCircle(
                        if (ring == 0) Color.White else BattleColors.Gold, sw * (0.7f + (2.4f - 0.7f * ring) * grow), c,
                        alpha = 0.7f * fade * fade * fade, style = Stroke((3.5f - 1.5f * ring) * density * fade + 0.5f),
                    )
                }
                for (i in 0 until SPARKS) {
                    val a = (i * 0.618034f) % 1f
                    val angle = i * (2f * PI.toFloat() / SPARKS) + a * 0.5f
                    val dirX = cos(angle)
                    val dirY = sin(angle)
                    val travel = sw * (0.5f + grow * (1.3f + 1.5f * ((i * 0.754877f) % 1f)))
                    val head = Offset(c.x + dirX * travel, c.y + dirY * travel + t * t * sh * 0.8f * (0.4f + a))
                    val tail = (6f + 12f * a) * density * fade
                    drawLine(
                        if (i % 3 == 0) Color.White else BattleColors.Gold, Offset(head.x - dirX * tail, head.y - dirY * tail), head,
                        strokeWidth = (1.2f + 1.6f * a) * density * fade + 0.4f, alpha = fade,
                    )
                }
            }

            onDrawBehind {
                val now = ms()
                centers.forEach { drawAura(it, now) }
                centers.forEach { drawStamp(it, now) }
                centers.forEach { drawClap(it, now) }
                centers.forEach { drawFlash(it, now) }
                centers.forEach { drawExplosion(it, now) }
            }
        },
    )
}
