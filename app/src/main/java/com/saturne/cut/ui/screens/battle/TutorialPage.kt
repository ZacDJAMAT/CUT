package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import com.saturne.cut.domain.battle.model.BattleConfig
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.BattleCard
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.CardFaceUi
import com.saturne.cut.ui.components.battle.CardSize
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.icon
import com.saturne.cut.ui.theme.toPalette

/**
 * Tutoriel en deux niveaux. Au PREMIER lancement ([full] faux) : trois cartes courtes (But, Lire une carte, Un tour) avec un
 * petit schéma de salle annoté. Le reste est dans l'aide (« ? », [full] vrai). Les chiffres de règles (nombre de tours,
 * révélation des salles, énergie) viennent de [TutorialText] donc de BattleConfig : jamais en dur.
 */
@Composable
fun TutorialPage(onClose: () -> Unit, modifier: Modifier = Modifier, full: Boolean = false, text: TutorialText = remember { TutorialText(BattleConfig()) }) {
    Box(modifier.fillMaxSize().background(BattleColors.Ink).windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (full) HelpContent(text, onClose) else IntroContent(text, onClose)
    }
}

@Composable
private fun TutorialHeader(title: String, closeLabel: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, color = BattleColors.Gold, fontSize = 22.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Close, contentDescription = closeLabel, tint = BattleColors.OnDark)
        }
    }
}

// --- Premier lancement : trois cartes -----------------------------------------------------------

@Composable
private fun IntroContent(t: TutorialText, onClose: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val titles = listOf("Le but", "Lire une carte", "Un tour")
    Column(Modifier.fillMaxSize()) {
        TutorialHeader("Comment jouer", "Passer le tutoriel", onClose)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("${page + 1} sur 3", color = BattleColors.OnDarkMuted, fontSize = 13.sp)
            Block(page + 1, titles[page]) {
                when (page) {
                    0 -> {
                        Body("Deux équipes de cinéma se disputent ${t.roomCount} salles en ${t.turns}. À la fin du tour ${t.lastTurn}, chaque salle va à l'équipe qui y a le plus de PV. Gagnez ${t.roomsToWin} salles sur ${t.roomCount}.")
                        RoomSchema(t)
                    }
                    1 -> CardSchema()
                    else -> {
                        Body(t.energySentence + " Elle n'est pas gardée pour le tour suivant.")
                        Body("Posez des cartes dans les salles : glissez la carte, ou touchez la carte puis la salle. Chaque camp a ${t.seats} places par salle.")
                        Body("Puis appuyez sur ACTION ! L'adversaire joue en même temps, et tout est révélé.")
                        Body("Besoin de plus ? Le bouton « ? » en haut à droite ouvre l'aide complète.")
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) {
                TextButton(onClick = { page-- }, modifier = Modifier.heightIn(min = 52.dp)) { Text("Précédent", color = BattleColors.OnDark, fontSize = 15.sp) }
            }
            Button(
                onClick = { if (page < 2) page++ else onClose() },
                colors = ButtonDefaults.buttonColors(containerColor = BattleColors.Action, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text(if (page < 2) "Suivant" else "Jouer", fontSize = 16.sp, fontWeight = FontWeight.Black) }
        }
    }
}

// --- Aide complète (« ? ») ----------------------------------------------------------------------

@Composable
private fun HelpContent(t: TutorialText, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TutorialHeader("Aide", "Fermer l'aide", onClose)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Block(1, "Le but") {
                Body("Deux équipes de cinéma se disputent ${t.roomCount} salles pendant ${t.turns}. À la fin du tour ${t.lastTurn}, chaque salle va à l'équipe qui y a le plus de PV. Il faut gagner ${t.roomsToWin} salles sur ${t.roomCount}.")
                RoomSchema(t)
            }
            Block(2, "Un tour") {
                Body(t.energySentence + " Elle n'est pas gardée pour le tour suivant.")
                Body("Posez des cartes dans les salles : le coût est dans l'hexagone bleu. Chaque camp a ${t.seats} places par salle.")
                Body("Puis appuyez sur ACTION ! L'adversaire joue en même temps, et tout est révélé.")
                Body("Pour poser : glissez la carte dans une salle, ou touchez la carte puis la salle. Un toucher long ouvre la fiche de la carte.")
            }
            Block(3, "Les actes") { t.actsSentences.forEach { Body(it) } }
            Block(4, "Le combat") {
                Body("Dans chaque salle, l'ATK totale de votre équipe est répartie sur les films et séries de l'adversaire. Les dégâts restent d'un tour à l'autre.")
                Body("Exemple : ${t.atkExample()} Le reste va aux premières places.")
                Body("À 0 PV, la carte fait FLOP : elle garde sa place, mais elle ne compte plus.")
            }
            Block(5, "Lire une carte") { CardSchema() }
            Block(6, "Les personnes") {
                Body("Un acteur donne +ATK, un réalisateur donne +PV, à tous vos films et séries de sa salle. Les personnes ne meurent pas.")
                Body("Le bonus est doublé (×2) s'il y a un vrai lien de casting, c'est-à-dire si la personne a joué dans le film ou l'a réalisé. Il gagne +1 au dernier jour. Il ne dépasse jamais ×3.")
            }
            Block(7, "Les salles") {
                Body("Les salles sont ${t.revealSentence}. Chacune a un effet. Touchez une salle pour le lire.")
                Body("Vous pouvez poser une carte dans une salle encore cachée : c'est jouer à l'aveugle.")
            }
            Block(8, "Gagner") {
                Body("Il faut ${t.roomsToWin} salles sur ${t.roomCount}. Si les PV sont égaux dans une salle, personne ne la prend.")
                Body("Si chacun a le même nombre de salles, on compare le total des PV.")
                Body(t.crownHint)
            }
            Spacer(Modifier.height(4.dp))
        }
        Button(
            onClick = onClose,
            colors = ButtonDefaults.buttonColors(containerColor = BattleColors.Action, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
        ) { Text("J'ai compris", fontSize = 16.sp, fontWeight = FontWeight.Black) }
    }
}

@Composable
private fun Block(number: Int, title: String, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BattleColors.Panel).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(28.dp).background(BattleColors.Gold, CircleShape), contentAlignment = Alignment.Center) {
            Text(number.toString(), color = BattleColors.Ink, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = BattleColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
private fun Body(text: String) = Text(text, color = BattleColors.OnDark, fontSize = 14.sp, lineHeight = 19.sp)

/** Petit schéma de salle annoté : où lire les PV de chaque camp, qui mène, l'ATK et les places. */
@Composable
private fun RoomSchema(t: TutorialText) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(BattleColors.Ink.copy(alpha = 0.6f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SchemaLine(
            { HexBadge("7", Color(0xFF111522), "7 PV", size = 30.dp, borderColor = BattleColors.Theirs) },
            "PV totaux de l'adversaire dans cette salle",
        )
        SchemaSeats("Ses ${t.seats} places", BattleColors.Theirs)
        Text(
            "Nom et effet de la salle", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(vertical = 4.dp),
        )
        SchemaSeats("Vos ${t.seats} places", BattleColors.Mine)
        SchemaLine(
            {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    HexBadge("9", Color(0xFF111522), "9 PV", size = 30.dp, borderColor = BattleColors.Gold)
                    Icon(Icons.Filled.WorkspacePremium, null, tint = BattleColors.Gold, modifier = Modifier.size(18.dp))
                }
            },
            "Vos PV totaux ; la couronne = qui mène pour l'instant",
        )
        SchemaLine({ StatBadge(StatKind.ATK, 5, size = 26.dp) }, "Votre ATK totale dans la salle")
        Text(t.crownHint, color = BattleColors.OnDarkMuted, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun SchemaSeats(label: String, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(4) { Box(Modifier.size(width = 22.dp, height = 28.dp).border(1.5.dp, tint.copy(alpha = 0.8f), RoundedCornerShape(4.dp))) }
        Text(label, color = BattleColors.OnDark, fontSize = 12.sp)
    }
}

@Composable
private fun SchemaLine(marker: @Composable () -> Unit, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.widthIn(min = 56.dp), contentAlignment = Alignment.CenterStart) { marker() }
        Text(text, color = BattleColors.OnDark, fontSize = 13.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
    }
}

/** Schéma annoté : une vraie carte et sa légende, un repère de forme par information. */
@Composable
private fun CardSchema() {
    val sample = CardFaceUi("tuto", "Inception", null, 3, CardKind.MOVIE, CardRarity.RARE, 4, 5, 5)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BattleCard(sample, CardSize.DETAIL, width = 120.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Legend("Coût en énergie, en haut à gauche") { HexBadge("3", BattleColors.Energy, "Coût 3", size = 28.dp) }
            Legend("Type en haut à droite : film, série, acteur ou réalisateur") {
                Box(Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(CardKind.MOVIE.icon(), null, tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }
            Legend("ATK en bas à gauche") { StatBadge(StatKind.ATK, 4, size = 28.dp) }
            Legend("PV en bas à droite") { StatBadge(StatKind.PV, 5, size = 28.dp) }
            Legend("Le bord montre la rareté. Elle ne change pas la puissance.") {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).border(BorderStroke(3.dp, CardRarity.RARE.toPalette().background), RoundedCornerShape(6.dp)))
            }
        }
    }
}

@Composable
private fun Legend(text: String, marker: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        marker()
        Text(text, color = BattleColors.OnDark, fontSize = 13.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Tutoriel : premier lancement")
@Composable
private fun TutorialIntroPreview() = TutorialPage(onClose = {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Aide complète")
@Composable
private fun TutorialHelpPreview() = TutorialPage(onClose = {}, full = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, fontScale = 1.3f, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Aide police x1,3")
@Composable
private fun TutorialHelpBigFontPreview() = TutorialPage(onClose = {}, full = true)
