package com.saturne.cut.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetText

/** Élément de gauche de la barre du haut : logo à la racine d'un onglet, flèche de retour dans une sous-page. */
sealed interface AppTopBarNavigation {
    /** Racine d'un onglet : logo CUT. */
    data object Root : AppTopBarNavigation

    /** Sous-page : flèche de retour qui appelle [onBack]. */
    data class Back(val onBack: () -> Unit) : AppTopBarNavigation
}

/** Valeurs par défaut de [AppTopBar]. */
object AppTopBarDefaults {
    /** Hauteur fixe : la barre ne bouge pas d'un onglet à l'autre, quel que soit son contenu. */
    val Height = 64.dp

    /**
     * Insets du haut et des côtés. Posée dans un [CutTabScaffold], la barre ne les ajoute pas une seconde fois :
     * la coque les a déjà consommés.
     */
    val windowInsets: WindowInsets
        @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
}

/** Hauteur du logo CUT à la racine d'un onglet. */
private val ROOT_LOGO_HEIGHT = 36.dp

/** Marge avant le logo, et après la dernière action. */
private val BAR_EDGE_PADDING = 16.dp

/** Marge avant la flèche de retour : sa cible tactile de 48 dp porte déjà son propre espace. */
private val BACK_EDGE_PADDING = 4.dp

/** Espace entre le logo et le titre. */
private val TITLE_SPACING = 10.dp

/** Largeur occupée par la flèche de retour : la cible tactile minimale de Material 3. */
private val BACK_BUTTON_SIZE = 48.dp

/**
 * Espace entre la flèche de retour et le titre, calculé pour que le titre démarre au même x qu'à la racine :
 * racine = 16 (marge) + 36 × 1533,79 / 1812,5 ≈ 30,46 (largeur du logo) + 10 = 56,46 dp ;
 * retour = 4 (marge) + 48 (flèche) + cet espace, soit ≈ 4,46 dp.
 */
private val BACK_TITLE_SPACING =
    BAR_EDGE_PADDING + ROOT_LOGO_HEIGHT * LOGO_ASPECT_RATIO + TITLE_SPACING - BACK_EDGE_PADDING - BACK_BUTTON_SIZE

/** Largeur maximale des actions : au-delà, c'est le titre qui manquerait de place (texte agrandi, écran étroit). */
private val ACTIONS_MAX_WIDTH = 160.dp

/**
 * Barre du haut commune (D3) : logo CUT ou flèche de retour, titre (nom de l'onglet, D5), actions à droite.
 * Le titre est tronqué sur une ligne plutôt que d'agrandir la barre.
 */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigation: AppTopBarNavigation = AppTopBarNavigation.Root,
    windowInsets: WindowInsets = AppTopBarDefaults.windowInsets,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(windowInsets)
            .height(AppTopBarDefaults.Height)
            .padding(end = BAR_EDGE_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (navigation) {
            AppTopBarNavigation.Root -> {
                Spacer(Modifier.width(BAR_EDGE_PADDING))
                // Décoratif : le titre voisin annonce déjà l'onglet, inutile que TalkBack lise « CUT » à chaque fois
                CutLogo(height = ROOT_LOGO_HEIGHT, contentDescription = null)
                Spacer(Modifier.width(TITLE_SPACING))
            }
            is AppTopBarNavigation.Back -> {
                Spacer(Modifier.width(BACK_EDGE_PADDING))
                IconButton(onClick = navigation.onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.top_bar_back),
                        tint = SheetColors.OnDark,
                    )
                }
                Spacer(Modifier.width(BACK_TITLE_SPACING))
            }
        }
        Text(
            title,
            style = SheetText.HeaderName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Row(Modifier.widthIn(max = ACTIONS_MAX_WIDTH), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}
