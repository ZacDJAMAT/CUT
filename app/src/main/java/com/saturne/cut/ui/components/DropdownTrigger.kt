package com.saturne.cut.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft

private val TRIGGER_MIN_HEIGHT = 48.dp
private val TRIGGER_CORNER = 12.dp
private val TRIGGER_START_PADDING = 10.dp
private val TRIGGER_END_PADDING = 4.dp
private val LEADING_ICON_SIZE = 20.dp
private val LEADING_ICON_SPACING = 8.dp
private val TRIGGER_LABEL_SIZE = 15.sp
private const val DISABLED_ALPHA = 0.4f

/**
 * Zone qui ouvre un menu déroulant : icône facultative, [label], puis flèche vers le bas.
 * La flèche est décorative : le rôle « liste déroulante » et [onClickLabel] disent aux lecteurs d'écran ce que fait le tap.
 * Le menu lui-même est posé par l'appelant, à côté, dans un même `Box`.
 * @param contentDescription remplace [label] pour les lecteurs d'écran quand le libellé visible est trop court (un nombre seul)
 * @param stateDescription état annoncé par les lecteurs d'écran (menu déplié ou replié)
 */
@Composable
fun DropdownTrigger(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    onClickLabel: String? = null,
    contentDescription: String? = null,
    stateDescription: String? = null,
) {
    Row(
        modifier
            .heightIn(min = TRIGGER_MIN_HEIGHT)
            .accessibilityOverrides(contentDescription, stateDescription)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(RoundedCornerShape(TRIGGER_CORNER))
            .clickable(enabled = enabled, onClickLabel = onClickLabel, role = Role.DropdownList, onClick = onClick)
            .padding(start = TRIGGER_START_PADDING, end = TRIGGER_END_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingIcon?.let {
            Icon(it, contentDescription = null, tint = SheetColors.Accent, modifier = Modifier.size(LEADING_ICON_SIZE))
            Spacer(Modifier.width(LEADING_ICON_SPACING))
        }
        // Tronqué plutôt que de pousser la flèche hors de la barre quand le texte est agrandi
        Text(
            label,
            color = SheetColors.OnDark,
            fontSize = TRIGGER_LABEL_SIZE,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = SheetSoft)
    }
}

/** Descriptions facultatives ; sans elles, rien n'est ajouté et le comportement des autres appelants ne change pas. */
private fun Modifier.accessibilityOverrides(description: String?, state: String?): Modifier =
    if (description == null && state == null) {
        this
    } else {
        semantics {
            description?.let { contentDescription = it }
            state?.let { stateDescription = it }
        }
    }
