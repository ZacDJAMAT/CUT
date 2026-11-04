package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Feuille du bas ouverte au toucher long. `null` = fermée. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailSheet(detail: CardDetailUi?, onDismiss: () -> Unit) {
    if (detail == null) return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BattleColors.Panel,
        contentColor = BattleColors.OnDark,
    ) { CardDetailContent(detail) }
}

/** Contenu seul (prévisualisable sans feuille modale). Toutes les valeurs sont déjà calculées : aucune règle ici. */
@Composable
fun CardDetailContent(detail: CardDetailUi, modifier: Modifier = Modifier) {
    val c = detail.face
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BattleCard(c, CardSize.DETAIL)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(c.title, fontSize = 20.sp, fontWeight = FontWeight.Black, lineHeight = 24.sp)
                Text(listOfNotNull(c.kind.label, detail.year?.toString()).joinToString(" · "), color = BattleColors.OnDarkMuted, fontSize = 14.sp)
                Text("Rareté : ${c.rarity.label}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("La rareté ne change pas la puissance.", color = BattleColors.OnDarkMuted, fontSize = 11.sp)
                Text("Coût : ${c.cost} énergie", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(14.dp))
        val person = c.personBonus
        if (c.isPerson && person != null) {
            Section("Bonus de la personne") {
                val stat = if (person.stat == StatKind.ATK) "ATK" else "PV"
                if (person.active) {
                    Text("+${person.amount} $stat de base, ×${person.multiplier} ici = +${person.amount * person.multiplier} $stat", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text("Bonus désactivé dans cette salle", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text("Cette personne ne meurt pas et n'a ni ATK ni PV propres.", fontSize = 13.sp, color = BattleColors.OnDarkMuted)
                detail.bonusLines.forEach { Text("• $it", fontSize = 13.sp, color = BattleColors.OnDarkMuted) }
            }
        } else {
            Section("Statistiques") {
                Text("ATK ${c.atk} = ${detail.atkBase} de base + ${detail.atkBonus} de bonus", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (c.damage > 0) "PV ${c.pv} = ${c.pvMax} max − ${c.damage} de dégâts" else "PV ${c.pv} sur ${c.pvMax} (aucun dégât)",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold,
                )
                detail.bonusLines.forEach { Text("• $it", fontSize = 13.sp, color = BattleColors.OnDarkMuted) }
            }
        }
        Section("Liens de casting") {
            if (detail.castingLinks.isEmpty()) Text("Aucun lien de casting actif.", fontSize = 13.sp, color = BattleColors.OnDarkMuted)
            detail.castingLinks.forEach { Text("• $it", fontSize = 13.sp) }
        }
        Section("Notoriété") {
            Text(
                (detail.notoriety?.let { "$it : " } ?: "") + "la notoriété n'influe pas sur le combat.",
                fontSize = 13.sp, color = BattleColors.OnDarkMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        // Mention exigée par les conditions d'utilisation de l'API TMDB
        Text(
            "Données et affiches : TMDB. Ce produit utilise l'API TMDB mais n'est ni approuvé ni certifié par TMDB.",
            fontSize = 11.sp, color = BattleColors.OnDarkMuted, lineHeight = 14.sp,
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
            bonusLines = listOf("Inception : ×2 (1 de base + 1 lien de casting) = +6 PV"),
            castingLinks = listOf("Réalisateur de Inception (posé en salle 2)", "Réalisateur de Interstellar"),
            notoriety = "8,1 / 10",
        ),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 700, fontScale = 1.3f, name = "CardDetailContent police x1,3")
@Composable
private fun CardDetailBigFontPreview() {
    CardDetailContent(CardDetailUi(previewFace(atk = 4, pv = 3), 2010, 3, 1, bonusLines = listOf("Marion (acteur) : +1 ATK ×1 (1 de base) = +1 ATK")))
}
