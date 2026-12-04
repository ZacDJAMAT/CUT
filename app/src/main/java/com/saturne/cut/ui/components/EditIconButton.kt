package com.saturne.cut.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.sheet.SheetSoft

/** Taille du crayon : discret à côté du texte qu'il modifie. */
private val EDIT_ICON_SIZE = 18.dp

/** Opacité du crayon désactivé (même valeur que les autres déclencheurs désactivés). */
private const val DISABLED_ALPHA = 0.4f

/** Crayon de modification (pseudo…) : petite icône argentée dans une cible tactile de 48 dp. */
@Composable
fun EditIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // La teinte passe par les couleurs du bouton, et non par l'icône, pour que l'état désactivé reste visible
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = SheetSoft,
            disabledContentColor = SheetSoft.copy(alpha = DISABLED_ALPHA),
        ),
    ) {
        Icon(Icons.Filled.Edit, contentDescription = contentDescription, modifier = Modifier.size(EDIT_ICON_SIZE))
    }
}
