package com.saturne.cut.ui.screens.online

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.screens.profile.components.showcaseStage

/** Taille d'un groupe du code affiché : deux groupes de trois se lisent et se dictent mieux qu'un bloc de six. */
private const val CODE_GROUP = 3

/**
 * Le code du salon en grand, en deux groupes (à 200 % de police, le second passe à la ligne au lieu de déborder), avec
 * « Copier » et « Partager » (partage d'Android en texte simple). TalkBack lit le code caractère par caractère. Même
 * carte que le code ami de l'écran Amis.
 */
@Composable
internal fun LobbyCodeCard(code: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    val shareTitle = stringResource(R.string.online_lobby_share_title)
    val shareText = stringResource(R.string.online_lobby_share_text, code)
    val description = stringResource(R.string.online_lobby_code_description, code.toList().joinToString(" "))
    Column(
        modifier.fillMaxWidth().showcaseStage().padding(horizontal = 14.dp).padding(top = 14.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.online_lobby_code_label).uppercase(), color = SheetColors.Outline, fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
        )
        Text(
            code.chunked(CODE_GROUP).joinToString(" "),
            color = SheetColors.Gold, fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace, letterSpacing = 3.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clearAndSetSemantics { contentDescription = description },
        )
        // Après la copie, l'étiquette change : TalkBack (région polie) annonce « Code copié »
        val copyLabel = stringResource(if (copied) R.string.online_lobby_copied else R.string.online_lobby_copy)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetLinkButton(
                copyLabel, { copyCode(context, code); copied = true },
                Modifier.weight(1f).heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = SheetColors.Gold,
            )
            SheetLinkButton(
                stringResource(R.string.online_lobby_share), { shareCode(context, shareTitle, shareText) },
                Modifier.weight(1f).heightIn(min = 48.dp), color = SheetColors.Gold,
            )
        }
    }
}

/** Copie le code dans le presse-papiers ; Android 13 et plus confirme lui-même, le bouton passe à « Copié » pour les autres. */
private fun copyCode(context: Context, code: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.online_lobby_code_label), code))
}

/** Partage du code en texte simple (aucun lien ni composant exporté) ; sans application de partage, rien ne se passe. */
private fun shareCode(context: Context, title: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent.createChooser(send, title))
    } catch (e: ActivityNotFoundException) {
        // Aucun destinataire possible : le code reste affiché à l'écran
    }
}

@Preview(widthDp = 360, name = "Code du salon")
@Composable
private fun LobbyCodeCardPreview() = BattlePreviewSurface { LobbyCodeCard("ABC234") }

@Preview(widthDp = 360, fontScale = 2f, name = "Code du salon : police 200 %")
@Composable
private fun LobbyCodeCardLargeFontPreview() = BattlePreviewSurface { LobbyCodeCard("XK7P9Q") }
