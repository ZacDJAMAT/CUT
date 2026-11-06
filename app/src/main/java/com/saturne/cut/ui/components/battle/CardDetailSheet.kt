package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

/** Feuille du bas ouverte au toucher long, à mi-hauteur. `null` = fermée. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailSheet(detail: CardDetailUi?, onDismiss: () -> Unit) {
    if (detail == null) return
    // Le contenu ne dépasse jamais 80 % de la hauteur de l'écran : au-delà, il défile
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.8f).dp
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Pas d'ancre intermédiaire : la feuille prend la hauteur de son contenu, collée au bas de l'écran
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BattleColors.Panel,
        contentColor = BattleColors.OnDark,
    ) { CardDetailContent(detail, modifier = Modifier.heightIn(max = maxHeight)) }
}

/**
 * Contenu seul (prévisualisable sans feuille modale). Toutes les valeurs sont déjà calculées : aucune règle ici.
 * Toucher la carte bascule ses stats entre la valeur totale (avec bonus) et la valeur de base.
 */
@Composable
fun CardDetailContent(detail: CardDetailUi, modifier: Modifier = Modifier) {
    val c = detail.face
    var showBase by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // Pas de clip ici : les pastilles de la carte dépassent de ses bords, le padding leur laisse la place
            Box(Modifier.padding(16.dp).clickable(role = Role.Button) { showBase = !showBase }) {
                BattleCard(detail.displayFace(showBase), CardSize.DETAIL, width = 128.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Text(c.title, fontSize = 20.sp, fontWeight = FontWeight.Black, lineHeight = 24.sp)
                Text(listOfNotNull(c.kind.label, detail.year?.toString()).joinToString(" · "), color = BattleColors.OnDarkMuted, fontSize = 14.sp)
                RarityPill(c.rarity)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (detail.castingLinks.isNotEmpty()) Section("Casting") {
            detail.castingLinks.forEach { CastingRow(it, c.rarity, c.kind) }
        }
    }
}

/**
 * Face affichée par la carte de la fiche : totale (bonus compris) ou de base (sans bonus).
 * Seule la fiche la transforme : la carte du plateau et de la main gardent leurs valeurs.
 */
private fun CardDetailUi.displayFace(showBase: Boolean): CardFaceUi {
    val f = face
    val bonus = f.personBonus
    if (showBase) {
        return f.copy(
            atk = if (f.isPerson) bonus?.amount ?: f.atk else atkBase,
            atkBase = if (f.isPerson) bonus?.amount ?: f.atk else atkBase,
            pv = (pvBase - f.damage).coerceAtLeast(0),
            pvMax = pvBase,
            pvBase = pvBase,
            cost = f.costBase,
            personBonus = bonus?.copy(multiplier = 1),
        )
    }
    // Pastille du réalisateur : affiche le bonus total (base × multiplicateur) et non la seule base
    return f.copy(personBonus = bonus?.let { it.copy(amount = if (it.active) it.amount * it.multiplier else 0, multiplier = 1) })
}

@Composable
private fun RarityPill(rarity: CardRarity) {
    val palette = remember(rarity) { rarity.toPalette() }
    Text(
        rarity.label.uppercase(),
        fontSize = 11.sp, fontWeight = FontWeight.Black, color = palette.accent,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(palette.background.copy(alpha = 0.35f))
            .border(1.dp, palette.background, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Lien de casting : affiche (ou son remplacement si elle ne charge pas), titre et détail en texte. */
@Composable
private fun CastingRow(link: CastingLinkUi, rarity: CardRarity, kind: CardKind) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(BattleColors.CinemaPetrolLight).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PosterImage(
            posterPath = link.posterPath, title = link.title, rarity = rarity, kind = kind,
            displayWidth = 34.dp, displayHeight = 50.dp, tmdbSize = TmdbImageSize.W342,
            modifier = Modifier.size(34.dp, 50.dp).clip(RoundedCornerShape(4.dp)),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(link.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BattleColors.OnDark)
            Text(link.detail, fontSize = 12.sp, color = BattleColors.OnDarkMuted)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Black, color = BattleColors.Gold)
        content()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 800, name = "CardDetailContent")
@Composable
private fun CardDetailPreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Christopher Nolan", kind = CardKind.DIRECTOR, rarity = CardRarity.LEGENDARY, atk = 0, pv = 6, pvMax = 6, bonus = PersonBonusUi(3, 2)),
            year = null, atkBase = 3, atkBonus = 0,
            castingLinks = listOf(
                CastingLinkUi("Inception", null, "Film"),
                CastingLinkUi("Interstellar", null, "Film"),
            ),
        ),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 700, fontScale = 1.3f, name = "CardDetailContent police x1,3")
@Composable
private fun CardDetailBigFontPreview() {
    CardDetailContent(CardDetailUi(previewFace(atk = 4, pv = 3), 2010, 3, 1))
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 480, name = "Fiche mythique")
@Composable
private fun CardDetailMythicPreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Le Parrain", kind = CardKind.MOVIE, rarity = CardRarity.MYTHIC, cost = 6, costBase = 4, atk = 7, atkBase = 4, pv = 8, pvMax = 9),
            year = 1972, atkBase = 4, atkBonus = 3, pvBase = 6,
            castingLinks = listOf(CastingLinkUi("Francis Ford Coppola", null, "Réalisateur")),
        ),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 480, name = "Fiche film de saga")
@Composable
private fun CardDetailSagaPreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Avatar : La Voie de l'eau", kind = CardKind.MOVIE, rarity = CardRarity.EPIC, cost = 5, costBase = 4, atk = 6, atkBase = 4, pv = 7, pvMax = 9),
            year = 2022, atkBase = 4, atkBonus = 2, pvBase = 7,
            castingLinks = listOf(
                CastingLinkUi("James Cameron", null, "Réalisateur"),
                CastingLinkUi("Sam Worthington", null, "Acteur"),
            ),
        ),
    )
}
