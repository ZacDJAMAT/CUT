package com.saturne.cut.ui.components.battle.card

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush
import com.saturne.cut.ui.components.battle.mythic.drawMythDivider
import com.saturne.cut.ui.components.battle.mythic.mythDividerBrush
import com.saturne.cut.ui.components.battle.mythic.mythicEffectText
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
@OptIn(ExperimentalLayoutApi::class)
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
                Text(
                    c.title.uppercase(),
                    fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    listOfNotNull(c.kind.label, detail.year?.toString()).joinToString(" · ").uppercase(),
                    color = BattleColors.CinemaSilver, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp,
                )
                // À la ligne si les deux pastilles ne tiennent pas côte à côte
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityPill(c.rarity)
                    detail.location?.let { LocationPill(it) }
                }
            }
        }
        detail.mythic?.let { MythicPanel(it) }
        detail.saga?.let { saga -> DetailSection("Saga") { SagaPanel(saga, c.rarity, c.kind) } }
        if (detail.castingLinks.isNotEmpty()) DetailSection("Casting") {
            detail.castingLinks.forEach { CastingRow(it, c.rarity, c.kind) }
        }
    }
}

/**
 * Face affichée par la carte de la fiche : totale (bonus compris) ou de base (sans bonus).
 * Seule la fiche la transforme : la carte du plateau et de la main gardent leurs valeurs.
 */
private fun CardDetailUi.displayFace(showBase: Boolean): CardFaceUi {
    // Totale : la carte calcule le bonus (base × multiplicateur) face à la base, comme sur le plateau
    return if (showBase) baseFace else face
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

/** La mythique comme à sa présentation sur le plateau : titre du mythe en lettres d'or, filet, puis l'effet seul, stats en couleur. */
@Composable
private fun MythicPanel(m: MythicDetailUi) {
    val shape = RoundedCornerShape(14.dp)
    val effect = remember(m.abilityText) { mythicEffectText(m.abilityText) }
    Column(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(BattleColors.MythicDeep.copy(alpha = 0.38f), BattleColors.Ink)))
            .border(1.dp, BattleColors.Gold.copy(alpha = 0.55f), shape)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            (m.title ?: m.abilityName).uppercase(),
            style = TextStyle(
                brush = MythTitleBrush, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp, textAlign = TextAlign.Center,
            ),
            modifier = Modifier.semantics { heading() },
        )
        Box(
            Modifier.padding(vertical = 8.dp).size(200.dp, 14.dp).drawWithCache {
                val line = mythDividerBrush()
                onDrawBehind { drawMythDivider(line, BattleColors.Mythic) }
            },
        )
        Text(effect, color = BattleColors.OnDark, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Saga d'un film : son nom, puis les autres films de la saga présents dans la partie (leur état se voit sur leur badge). */
@Composable
private fun SagaPanel(saga: SagaDetailUi, rarity: CardRarity, kind: CardKind) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        saga.name?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BattleColors.OnDark) }
        saga.partners.forEach { CastingRow(it, rarity, kind) }
    }
}

/**
 * Lien (saga ou casting) : affiche, titre et type à gauche ; à droite, en colonne, l'emplacement (MAIN, SALLE n, DECK) puis les bonus
 * sous forme de pastilles « +n ATK » ou « +n PV ». Une carte en pioche est grisée et sans action.
 */
@Composable
private fun CastingRow(link: CastingLinkUi, rarity: CardRarity, kind: CardKind) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).alpha(if (link.inDeck) DeckLinkAlpha else 1f)
            .clip(RoundedCornerShape(10.dp)).background(BattleColors.CinemaPetrolLight).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PosterImage(
            posterPath = link.posterPath, title = link.title, rarity = rarity, kind = kind,
            displayWidth = 34.dp, displayHeight = 50.dp, tmdbSize = TmdbImageSize.W342,
            modifier = Modifier.size(34.dp, 50.dp).clip(RoundedCornerShape(4.dp)),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(link.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BattleColors.OnDark)
            Text(link.detail, fontSize = 12.sp, color = BattleColors.OnDarkMuted)
        }
        // Emplacement tout en haut, bonus tout en bas ; 4 dp minimum entre les deux
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.End) {
            link.location?.let { LocationPill(it) }
            Spacer(Modifier.weight(1f))
            // PV à gauche, ATK à droite
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                link.badges.sortedBy { it.kind == StatKind.ATK }.forEach { StatBadge(it.kind, it.value, plus = true, size = 26.dp) }
            }
        }
    }
}

/** Opacité d'une carte liée encore dans la pioche : grisée, sans action. */
private const val DeckLinkAlpha = 0.5f

/** Emplacement d'une carte liée (« MAIN », « SALLE n ») : pastille dorée. */
@Composable
private fun LocationPill(text: String) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = BattleColors.Gold,
        fontSize = 11.sp,
        fontWeight = FontWeight.Black,
        maxLines = 1,
        modifier = Modifier
            .background(BattleColors.Ink, shape)
            .border(1.5.dp, BattleColors.Gold, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
internal fun DetailSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                title.uppercase(),
                style = TextStyle(brush = MythTitleBrush, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp),
                modifier = Modifier.semantics { heading() },
            )
            // Filet d'or qui s'éteint vers le bord
            Box(
                Modifier.weight(1f).height(1.dp)
                    .background(Brush.horizontalGradient(listOf(BattleColors.Gold.copy(alpha = 0.7f), Color.Transparent))),
            )
        }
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
                CastingLinkUi("Inception", null, "Film", "SALLE 1", listOf(LinkBadgeUi(StatKind.PV, 6))),
                CastingLinkUi("Interstellar", null, "Film", "MAIN", listOf(LinkBadgeUi(StatKind.PV, 6))),
            ),
            location = "SALLE 1",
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
            mythic = MythicDetailUi("Le Parrain du cinéma", "Salaire égal", "À la révélation, les PV de tous vos films ici sont égalisés, puis chacun gagne +2 PV."),
            castingLinks = listOf(CastingLinkUi("Francis Ford Coppola", null, "Réalisateur", "SALLE 2", listOf(LinkBadgeUi(StatKind.PV, 6)))),
            location = "SALLE 2",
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
                CastingLinkUi("James Cameron", null, "Réalisateur", "SALLE 1", listOf(LinkBadgeUi(StatKind.PV, 4))),
                CastingLinkUi("Sam Worthington", null, "Acteur", "SALLE 1", listOf(LinkBadgeUi(StatKind.ATK, 4))),
            ),
            location = "SALLE 1",
        ),
    )
}

private val SagaBatmanPartner = CastingLinkUi(
    "Batman Forever", null, "Film", "SALLE 1", listOf(LinkBadgeUi(StatKind.ATK, 3), LinkBadgeUi(StatKind.PV, 9)),
)

/** Film de saga posé avec 1 partenaire : nom de la saga, partenaire avec ses bonus, puis le casting. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 760, name = "Fiche saga : 1 partenaire")
@Composable
private fun CardDetailSagaActivePreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Batman & Robin", rarity = CardRarity.RARE, atk = 10, atkBase = 4, pv = 14, pvMax = 14, pvBase = 5, stickers = listOf(StickerKind.POPCORN, StickerKind.STAR)),
            year = 1997, atkBase = 4, atkBonus = 3,
            saga = SagaDetailUi("Saga Batman (1989-1997)", 3, 9, 2, bonusAtk = 3, bonusPv = 9, partners = listOf(SagaBatmanPartner)),
            castingLinks = listOf(CastingLinkUi("Val Kilmer", null, "Acteur", "SALLE 1", listOf(LinkBadgeUi(StatKind.ATK, 4)))),
            location = "SALLE 1",
        ),
    )
}

/** Deux partenaires comptés plus un troisième au-delà du maximum : celui-ci n'a pas de badge. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 860, name = "Fiche saga : maximum dépassé")
@Composable
private fun CardDetailSagaCapPreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Batman Forever", rarity = CardRarity.RARE, atk = 10, atkBase = 4, pv = 23, pvMax = 23, pvBase = 5, stickers = listOf(StickerKind.POPCORN, StickerKind.POPCORN)),
            year = 1995, atkBase = 4, atkBonus = 6,
            saga = SagaDetailUi(
                "Saga Batman (1989-1997)", 3, 9, 2, bonusAtk = 6, bonusPv = 18,
                partners = listOf(
                    SagaBatmanPartner,
                    CastingLinkUi("Batman & Robin", null, "Film", "SALLE 1", listOf(LinkBadgeUi(StatKind.ATK, 3), LinkBadgeUi(StatKind.PV, 9))),
                    CastingLinkUi("Batman : Le défi", null, "Film", "SALLE 1"),
                ),
            ),
            location = "SALLE 1",
        ),
    )
}

/** Film de saga sans partenaire dans la salle : seul le nom de la saga apparaît. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 560, name = "Fiche saga : seul dans la salle")
@Composable
private fun CardDetailSagaInactivePreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Batman Forever", rarity = CardRarity.RARE, atk = 4, pv = 5, pvMax = 5),
            year = 1995, atkBase = 4, atkBonus = 0,
            saga = SagaDetailUi("Saga Batman (1989-1997)", 3, 9, 2),
            location = "SALLE 2",
        ),
    )
}

/** Film de saga encore en main : son nom de saga, sans partenaire ni badge. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 560, name = "Fiche saga : en main")
@Composable
private fun CardDetailSagaHandPreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Batman Forever", rarity = CardRarity.RARE, atk = 4, pv = 5, pvMax = 5),
            year = 1995, atkBase = 4, atkBonus = 0,
            saga = SagaDetailUi("Saga Batman (1989-1997)", 3, 9, 2),
            location = "MAIN",
        ),
    )
}

/** Saga sans nom connu, police agrandie x1,3 : pas de titre de saga, le partenaire et ses badges restent lisibles. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 760, fontScale = 1.3f, name = "Fiche saga : sans nom, police x1,3")
@Composable
private fun CardDetailSagaNoNameBigFontPreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Le Seigneur des anneaux : Le Retour du roi", rarity = CardRarity.LEGENDARY, cost = 5, atk = 15, atkBase = 6, pv = 14, pvMax = 14, pvBase = 2, stickers = listOf(StickerKind.POPCORN)),
            year = 2003, atkBase = 6, atkBonus = 9,
            saga = SagaDetailUi(
                null, 9, 12, 2, bonusAtk = 9, bonusPv = 12,
                partners = listOf(
                    CastingLinkUi(
                        "Le Seigneur des anneaux : La Communauté de l'anneau", null, "Film", "SALLE 3",
                        listOf(LinkBadgeUi(StatKind.ATK, 9), LinkBadgeUi(StatKind.PV, 12)),
                    ),
                ),
            ),
            location = "SALLE 3",
        ),
    )
}

/** Personne dont le film lié est dans la partie : le film est listé avec son emplacement et le bonus du lien, en pastille. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 640, name = "Fiche casting : lien en salle")
@Composable
private fun CardDetailCastingActivePreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Marion Cotillard", kind = CardKind.ACTOR, rarity = CardRarity.EPIC, atk = 6, pv = 0, pvMax = 0, bonus = PersonBonusUi(3, 2, StatKind.ATK, true)),
            year = null, atkBase = 3, atkBonus = 0,
            castingLinks = listOf(
                CastingLinkUi("Inception", null, "Film", "SALLE 1", listOf(LinkBadgeUi(StatKind.ATK, 6))),
                CastingLinkUi("Les Enfants du marais", null, "Film", "MAIN", listOf(LinkBadgeUi(StatKind.ATK, 6))),
            ),
            location = "SALLE 2",
        ),
    )
}

/** Lien encore dans la pioche : ligne grise, emplacement « DECK », sans action. */
@Preview(showBackground = true, backgroundColor = 0xFF1A1E2C, widthDp = 360, heightDp = 640, name = "Fiche casting : lien en pioche")
@Composable
private fun CardDetailCastingDeckPreview() {
    CardDetailContent(
        CardDetailUi(
            face = previewFace(title = "Marion Cotillard", kind = CardKind.ACTOR, rarity = CardRarity.EPIC, atk = 6, pv = 0, pvMax = 0, bonus = PersonBonusUi(3, 2, StatKind.ATK, true)),
            year = null, atkBase = 3, atkBonus = 0,
            castingLinks = listOf(
                CastingLinkUi("Inception", null, "Film", "SALLE 1", listOf(LinkBadgeUi(StatKind.ATK, 6))),
                CastingLinkUi("Les Enfants du marais", null, "Film", "DECK", listOf(LinkBadgeUi(StatKind.ATK, 6)), inDeck = true),
            ),
            location = "MAIN",
        ),
    )
}
