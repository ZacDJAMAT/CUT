package com.saturne.cut.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import com.saturne.cut.ui.components.sheet.SheetColors

/**
 * Coque commune d'une page d'onglet (Collection, Profil et leurs sous-pages) : fond des écrans, marge sous la barre
 * d'état et sur les côtés, puis [topBar] et [content] empilés.
 *
 * Le bas n'est pas traité ici : la coque de l'app y place la barre de navigation et en consomme l'inset
 * (`tabOwnsShellInsets`). Les insets du haut sont consommés ici, pour que [AppTopBar] ne les ajoute pas une seconde fois.
 * Le combat et l'ouverture de packs gèrent leurs propres insets et n'utilisent pas cette coque.
 *
 * @param expandSignal chaque nouvelle valeur redéploie la barre repliée (ex. quand plus rien ne défile pour la faire revenir) ;
 * laissé à sa valeur par défaut, il ne change rien
 */
@Composable
fun CutTabScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    expandSignal: Any? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // La barre se replie quand on descend dans le contenu et réapparaît dès qu'on remonte
    var barHeightPx by remember { mutableIntStateOf(0) }
    var barOffsetPx by remember { mutableFloatStateOf(0f) }
    val collapseConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val newOffset = (barOffsetPx + available.y).coerceIn(-barHeightPx.toFloat(), 0f)
                val consumed = newOffset - barOffsetPx
                barOffsetPx = newOffset
                return Offset(0f, consumed)
            }
        }
    }
    LaunchedEffect(expandSignal) { barOffsetPx = 0f }
    Column(
        modifier
            .fillMaxSize()
            .background(SheetColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .nestedScroll(collapseConnection),
    ) {
        Box(
            Modifier
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val offset = barOffsetPx.roundToInt()
                    layout(placeable.width, (placeable.height + offset).coerceAtLeast(0)) {
                        placeable.placeRelative(0, offset)
                    }
                },
        ) {
            Box(Modifier.onSizeChanged { barHeightPx = it.height }) { topBar() }
        }
        content()
    }
}
