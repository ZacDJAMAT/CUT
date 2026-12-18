package com.saturne.cut.ui.screens.friends.components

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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.friends.FriendsCode
import com.saturne.cut.ui.screens.profile.components.showcaseStage

/** Taille d'un groupe du code affiché : deux groupes de quatre se lisent et se dictent mieux qu'un bloc de huit. */
private const val CODE_GROUP = 4

private val CARD_PADDING = 16.dp
private val CARD_SPACING = 6.dp

/** Écart entre le titre et la scène, celui des autres rubriques de l'écran. */
private val TITLE_SPACING = 8.dp

/**
 * Mon code ami en grand, en deux groupes (à 200 % de police, le second passe à la ligne au lieu de déborder), avec
 * « Copier » et « Partager » (partage d'Android en texte simple, sans lien ni composant exporté). TalkBack lit le code
 * caractère par caractère. [onRetry] : relit le code quand sa lecture a échoué.
 */
@Composable
internal fun FriendCodeCard(code: FriendsCode, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    // Titre de rubrique au-dessus de la scène, comme les autres rubriques de l'écran ([FriendsSection])
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TITLE_SPACING)) {
        SheetTitle(stringResource(R.string.friends_my_code_title), SheetColors.Accent)
        Column(
            Modifier.fillMaxWidth().showcaseStage().padding(CARD_PADDING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(CARD_SPACING),
        ) {
            when (code) {
                FriendsCode.Loading -> LoadingCode()
                is FriendsCode.Failed -> {
                    Text(
                        stringResource(R.string.friends_code_failed), color = SheetColors.Error, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SheetLinkButton(stringResource(R.string.action_retry), onRetry, Modifier.heightIn(min = 48.dp), color = SheetColors.Gold)
                }
                is FriendsCode.Ready -> ReadyCode(code.code)
            }
        }
    }
}

@Composable
private fun LoadingCode() {
    Row(
        Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(Modifier.padding(2.dp), color = SheetColors.Gold, strokeWidth = 2.5.dp)
        Text(stringResource(R.string.friends_code_loading), color = SheetColors.OnDark, fontSize = 15.sp)
    }
}

@Composable
private fun ReadyCode(code: String) {
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    val description = stringResource(R.string.friends_code_description, code.toList().joinToString(" "))
    Text(
        code.chunked(CODE_GROUP).joinToString(" "),
        color = SheetColors.Gold, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black,
        fontFamily = FontFamily.Monospace, letterSpacing = 3.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
    )
    val shareTitle = stringResource(R.string.friends_share_title)
    val shareText = stringResource(R.string.friends_share_text, code)
    // Après la copie, l'étiquette change : TalkBack (région polie) annonce « Code ami copié »
    val copyLabel = stringResource(if (copied) R.string.friends_copied_description else R.string.friends_copy_description)
    val shareLabel = stringResource(R.string.friends_share_description)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetLinkButton(
            stringResource(if (copied) R.string.friends_copied else R.string.friends_copy),
            { copyCode(context, code); copied = true },
            Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = copyLabel; liveRegion = LiveRegionMode.Polite },
            color = SheetColors.Gold,
        )
        SheetLinkButton(
            stringResource(R.string.friends_share), { shareCode(context, shareTitle, shareText) },
            Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = shareLabel },
            color = SheetColors.Gold,
        )
    }
}

/** Copie le code dans le presse-papiers ; Android 13 et plus confirme lui-même, le bouton passe à « Copié » pour les autres. */
private fun copyCode(context: Context, code: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.friends_my_code_title), code))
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
