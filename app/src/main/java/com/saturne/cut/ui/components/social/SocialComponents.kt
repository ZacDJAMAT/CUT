package com.saturne.cut.ui.components.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.AvatarRules
import com.saturne.cut.domain.social.DuelRecord
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.screens.profile.components.showcaseStage

/*
 * Briques communes des écrans sociaux (salon en ligne, amis, invitations) : un seul avatar, une seule ligne de joueur,
 * un seul message d'attente et un seul encart de retour, pour que ces écrans se lisent comme ceux du Profil.
 */

private val AVATAR_SIZE = 44.dp
private val PRESENCE_DOT = 12.dp
private val ROW_CORNER = 14.dp
private val ACTION_CORNER = 12.dp
private const val DISABLED_ALPHA = 0.4f
private const val AVATAR_BACKGROUND_SATURATION = 0.25f
private const val AVATAR_BACKGROUND_LIGHTNESS = 0.26f
private const val AVATAR_LETTER_SATURATION = 0.45f
private const val AVATAR_LETTER_LIGHTNESS = 0.86f

/** Fond de l'avatar du joueur [name] : sa teinte ([AvatarRules.hue]), sombre et peu saturée. */
fun avatarBackground(name: String): Color = Color.hsl(AvatarRules.hue(name).toFloat(), AVATAR_BACKGROUND_SATURATION, AVATAR_BACKGROUND_LIGHTNESS)

/** Couleur de l'initiale sur [avatarBackground] : la même teinte, claire. */
fun avatarLetter(name: String): Color = Color.hsl(AvatarRules.hue(name).toFloat(), AVATAR_LETTER_SATURATION, AVATAR_LETTER_LIGHTNESS)

/**
 * Avatar rond : l'initiale du pseudo sur une teinte tirée de ses caractères ([AvatarRules.hue]), la même pour tous.
 * [online] ajoute le point vert de présence (annoncé par la ligne qui porte l'avatar, jamais par l'avatar lui-même).
 */
@Composable
fun PlayerAvatar(name: String, modifier: Modifier = Modifier, online: Boolean = false, size: Dp = AVATAR_SIZE) {
    Box(modifier.size(size).clearAndSetSemantics {}) {
        Box(
            Modifier.size(size).background(avatarBackground(name), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                AvatarRules.initial(name), color = avatarLetter(name),
                fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Bold,
            )
        }
        if (online) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(PRESENCE_DOT)
                    .background(BattleColors.ValidDrop, CircleShape)
                    .border(2.dp, SheetColors.Background, CircleShape),
            )
        }
    }
}

/**
 * Une ligne de joueur sur sa scène : avatar, pseudo (jusqu'à trois lignes à 200 % de police), puis [actions]. Le pseudo
 * annonce « en ligne » quand [online].
 */
@Composable
fun PlayerRowCard(name: String, modifier: Modifier = Modifier, online: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    val spoken = if (online) stringResource(R.string.friend_online_description, name) else name
    Row(
        modifier.fillMaxWidth().showcaseStage().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp).heightIn(min = AVATAR_SIZE),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlayerAvatar(name, online = online)
        Text(
            name, color = SheetColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { contentDescription = spoken },
        )
        actions()
    }
}

/** Action d'une ligne ou d'une carte : cadre doré discret, libellé doré. Cible de 44 dp au moins. */
@Composable
fun SocialOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = SheetColors.Gold,
) {
    val shape = RoundedCornerShape(ACTION_CORNER)
    Box(
        modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .border(BorderStroke(1.dp, color.copy(alpha = 0.55f)), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Bouton « plus d'actions » (trois points) d'une ligne ; [description] nomme le joueur pour TalkBack. */
@Composable
fun MoreActionsButton(description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier.size(48.dp)) {
        Icon(Icons.Filled.MoreVert, contentDescription = description, tint = BattleColors.OnDarkMuted)
    }
}

/** Attente : l'indicateur et ce qui se passe, annoncé poliment par TalkBack quand le texte change. */
@Composable
fun SocialBusy(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        CircularProgressIndicator(Modifier.size(22.dp), color = SheetColors.Gold, strokeWidth = 2.5.dp)
        Text(text, color = SheetColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Retour d'une action : échec (liseré rouge, annoncé tout de suite) ou information (annoncée poliment). [onRetry] :
 * « Réessayer », proposé seulement après un échec réseau.
 */
@Composable
fun SocialNoticeCard(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(ROW_CORNER)
    Column(
        modifier.fillMaxWidth().border(BorderStroke(1.dp, if (isError) SheetColors.Error else SheetColors.Outline), shape).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Seul le message est annoncé, sans les libellés des boutons
        Text(
            text, color = SheetColors.OnDark, fontSize = 15.sp, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        )
        if (onRetry != null) SheetLinkButton(stringResource(R.string.action_retry), onRetry, Modifier.heightIn(min = 48.dp), color = SheetColors.Gold)
        SheetLinkButton(stringResource(R.string.friends_notice_dismiss), onDismiss, Modifier.heightIn(min = 48.dp))
    }
}

/** Feuille d'un ami (bouton « plus d'actions ») : son bilan de duels derrière « Voir ses statistiques », et son retrait. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendActionsSheet(
    name: String,
    online: Boolean,
    record: DuelRecord,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showStats by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColors.Background,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PlayerAvatar(name, online = online)
                Text(
                    name, color = SheetColors.OnDark, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Text(
                    stringResource(if (online) R.string.friend_status_online else R.string.friend_status_offline),
                    color = if (online) BattleColors.ValidDrop else BattleColors.OnDarkMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                )
            }
            if (showStats) DuelStats(name, record) else SheetItem(stringResource(R.string.friend_stats_show), SheetColors.OnDark) { showStats = true }
            SheetItem(stringResource(R.string.friend_remove_action), SheetColors.Danger, onRemove)
        }
    }
}

@Composable
private fun SheetItem(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, color = color, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

/** Bilan des duels contre [name] : victoires, défaites, égalités. */
@Composable
private fun DuelStats(name: String, record: DuelRecord) {
    val summary = stringResource(R.string.friend_stats_description, name, record.wins, record.losses, record.draws)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (record.total == 0) {
            Text(stringResource(R.string.friend_stats_none), color = BattleColors.OnDarkMuted, fontSize = 15.sp)
        } else {
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile(record.wins, stringResource(R.string.friend_stats_wins), BattleColors.ValidDrop, Modifier.weight(1f))
                StatTile(record.losses, stringResource(R.string.friend_stats_losses), BattleColors.Theirs, Modifier.weight(1f))
                StatTile(record.draws, stringResource(R.string.friend_stats_draws), BattleColors.OnDarkMuted, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatTile(value: Int, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.showcaseStage().padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value.toString(), color = color, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text(label, color = SheetColors.OnDark, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}
