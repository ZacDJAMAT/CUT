package com.saturne.cut.ui.screens.packopening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackRefill
import com.saturne.cut.domain.gacha.model.PackStock
import kotlinx.coroutines.delay

private const val MINUTE_MS = 60_000L

/** Rafraîchissement maximal du compte à rebours : il suit l'heure murale, même après une mise en veille. */
private const val COUNTDOWN_TICK_MS = 1_000L

private val RECHARGING_SPACING_DP = 8.dp
private val RECHARGING_PADDING_DP = 24.dp
private const val SECONDARY_TEXT_ALPHA = 0.7f

/**
 * Minutes affichées avant [nextPackAtMs], arrondies au-dessus : « 1 min » tant qu'il reste du temps, jamais « 0 min ».
 * Le délai déjà écoulé donne aussi 1 : le pack arrive à l'instant, l'écran change de lui-même.
 */
internal fun minutesLeft(nextPackAtMs: Long, nowMs: Long): Int {
    val remainingMs = (nextPackAtMs - nowMs).coerceAtLeast(0L)
    return ((remainingMs + MINUTE_MS - 1) / MINUTE_MS).toInt().coerceAtLeast(1)
}

/** Minutes avant [nextPackAtMs], recalculées localement à chaque changement de minute ; null sans prochain pack. */
@Composable
private fun rememberMinutesLeft(nextPackAtMs: Long?): Int? {
    val minutes by produceState(nextPackAtMs?.let { minutesLeft(it, System.currentTimeMillis()) }, nextPackAtMs) {
        if (nextPackAtMs == null) {
            value = null
            return@produceState
        }
        while (true) {
            val nowMs = System.currentTimeMillis()
            value = minutesLeft(nextPackAtMs, nowMs)
            val remainingMs = nextPackAtMs - nowMs
            if (remainingMs <= 0L) break
            // Jusqu'au prochain changement de minute affichée, sans dépasser le pas de rafraîchissement
            delay((((remainingMs - 1) % MINUTE_MS) + 1).coerceAtMost(COUNTDOWN_TICK_MS))
        }
    }
    return minutes
}

/** « Packs 4/5 · prochain dans 6 min » (ou « Packs 5/5 » plein) ; null en illimité et tant que le stock n'est pas connu. */
@Composable
internal fun stockHeaderLabel(stock: PackStock): String? {
    val minutes = rememberMinutesLeft((stock as? PackStock.Limited)?.nextPackAtMs)
    return when (stock) {
        PackStock.Unlimited, PackStock.Unknown -> null
        is PackStock.Limited -> if (minutes == null) {
            stringResource(R.string.pack_refill_header_full, stock.available, PackRefill.MAX_STOCK)
        } else {
            stringResource(R.string.pack_refill_header, stock.available, PackRefill.MAX_STOCK, minutes)
        }
    }
}

/** Plus de pack en réserve : le compte à rebours seul, sans sachet ni relance. Stock du compte inconnu : sa lecture. */
@Composable
internal fun RechargingView(stock: PackStock, modifier: Modifier = Modifier) {
    val minutes = rememberMinutesLeft((stock as? PackStock.Limited)?.nextPackAtMs)
    Column(
        modifier = modifier.padding(RECHARGING_PADDING_DP),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RECHARGING_SPACING_DP),
    ) {
        when (stock) {
            is PackStock.Limited -> {
                if (minutes != null) {
                    Text(
                        stringResource(R.string.pack_refill_next, minutes),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    stringResource(R.string.pack_refill_count, stock.available, PackRefill.MAX_STOCK),
                    style = MaterialTheme.typography.titleMedium,
                    color = PackOpeningColors.Gold,
                )
            }
            // L'illimité n'attend jamais : seul le compte pas encore lu arrive ici
            PackStock.Unknown, PackStock.Unlimited -> {
                CircularProgressIndicator(color = PackOpeningColors.Gold)
                Text(
                    stringResource(R.string.pack_refill_reading_account),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = SECONDARY_TEXT_ALPHA),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
