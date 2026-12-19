package com.saturne.cut.ui.screens.online

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.social.PlayerAvatar
import com.saturne.cut.ui.components.social.SocialBusy
import com.saturne.cut.ui.screens.profile.components.showcaseStage
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay

private val SLOT_AVATAR = 64.dp

/** Étapes d'un salon en cours : création, attente (code à partager), arrivée, préparation, reprise. */
@Composable
internal fun RoomContent(state: OnlineLobbyUiState, actions: LobbyActions) {
    when (val step = state.step) {
        LobbyStep.Home -> Unit
        LobbyStep.Creating -> BusyWithCancel(stringResource(R.string.online_lobby_creating), actions.onCancel)
        LobbyStep.Joining -> BusyWithCancel(stringResource(R.string.online_lobby_joining), actions.onCancel)
        LobbyStep.Searching -> BusyWithCancel(
            stringResource(R.string.online_lobby_searching), actions.onCancel, stringResource(R.string.online_lobby_search_cancel),
        )
        LobbyStep.Resuming -> BusyWithCancel(stringResource(R.string.online_lobby_resuming), actions.onCancel)
        LobbyStep.Starting -> SocialBusy(stringResource(R.string.online_lobby_starting))
        is LobbyStep.Hosting -> HostingRoom(state, step.code, actions)
        is LobbyStep.AwaitingHost -> BusyWithCancel(
            stringResource(R.string.online_lobby_awaiting_host, step.hostName), actions.onCancel,
            stringResource(R.string.online_lobby_leave),
        )
    }
}

/** Salle d'attente de l'hôte : moi contre un ami à venir, le code à partager, le temps restant, les amis à inviter. */
@Composable
private fun HostingRoom(state: OnlineLobbyUiState, code: String, actions: LobbyActions) {
    RoomScene(state.hostName)
    LobbyCodeCard(code)
    ExpiryBar(state.hostingExpiresAtMillis)
    LobbyInviteFriends(state, actions)
    SheetLinkButton(stringResource(R.string.online_lobby_cancel), actions.onCancel, Modifier.heightIn(min = 48.dp), color = SheetColors.Danger)
}

/** « Toi » à gauche, l'emplacement de l'invité à droite, « VS » entre les deux. Sans pseudo connu, l'avatar reste neutre. */
@Composable
private fun RoomScene(myName: String?) {
    Row(
        Modifier.fillMaxWidth().showcaseStage().padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slot(Modifier.weight(1f), stringResource(R.string.online_room_you), stringResource(R.string.online_room_deck_ready), BattleColors.ValidDrop) {
            PlayerAvatar(myName ?: "?", size = SLOT_AVATAR)
        }
        Text("VS", color = SheetColors.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Slot(Modifier.weight(1f), stringResource(R.string.online_room_waiting_title), stringResource(R.string.online_room_waiting_hint), BattleColors.OnDarkMuted) {
            EmptySeat()
        }
    }
}

@Composable
private fun Slot(modifier: Modifier, title: String, hint: String, hintColor: Color, avatar: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        avatar()
        Text(title, color = SheetColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        Text(hint, color = hintColor, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

/** Place de l'invité encore vide : un cercle en pointillés. */
@Composable
private fun EmptySeat() {
    Box(Modifier.size(SLOT_AVATAR).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(SLOT_AVATAR)) {
            val stroke = 2.dp.toPx()
            drawCircle(
                SheetColors.Gold.copy(alpha = 0.6f), radius = (size.minDimension - stroke) / 2f,
                style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
            )
        }
        Text("?", color = SheetColors.Gold, fontSize = 24.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * Temps restant avant l'expiration du salon : « 9 min 40 s » et une barre qui se vide. [expiresAtMillis] : horloge de
 * l'appareil. TalkBack ne lit que les minutes entières, pour ne pas annoncer chaque seconde.
 */
@Composable
private fun ExpiryBar(expiresAtMillis: Long?) {
    val expires = expiresAtMillis ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(expires) {
        while (true) {
            now = System.currentTimeMillis()
            delay(TimeUnit.SECONDS.toMillis(1))
        }
    }
    val total = TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong())
    val remaining = (expires - now).coerceIn(0L, total)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(remaining)
    val spoken = pluralMinutes(seconds)
    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.online_room_expires), color = BattleColors.OnDarkMuted, fontSize = 13.sp)
            Text(
                stringResource(R.string.online_room_countdown, seconds / 60, seconds % 60), color = SheetColors.OnDark,
                fontSize = 14.sp, fontWeight = FontWeight.Bold,
            )
        }
        LinearProgressIndicator(
            progress = { remaining.toFloat() / total },
            modifier = Modifier.fillMaxWidth().heightIn(min = 4.dp),
            color = SheetColors.Gold, trackColor = BattleColors.Ink,
        )
    }
}

@Composable
private fun pluralMinutes(seconds: Long): String {
    val minutes = ((seconds + 59) / 60).toInt()
    return pluralStringResource(R.plurals.online_room_expires_description, minutes, minutes)
}

@Preview(widthDp = 360, heightDp = 760, name = "Salle d'attente")
@Composable
private fun RoomPreview() = OnlineLobbyContent(
    OnlineLobbyUiState(
        access = LobbyAccess.READY, step = LobbyStep.Hosting("K79QXB"), hostName = "Lucas",
        hostingExpiresAtMillis = System.currentTimeMillis() + 580_000,
        friends = listOf(InvitableFriend("a", "Margot"), InvitableFriend("b", "Jean-Baptiste du Cinéma", sent = true)),
    ),
    LobbyActions(),
)
