package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Test

class PackOddsTest {
    private val epsilon = 1e-4f
    private val full: Map<CardRarity, List<Int>> = CardRarity.entries.associateWith { listOf(it.ordinal) }

    /** Pools réels par type : les Personnages n'ont aucune Mythique. */
    private val pools: Map<PackFamily, Map<CardRarity, List<Int>>> = mapOf(
        PackFamily.MOVIES to full,
        PackFamily.SERIES to full,
        PackFamily.PEOPLE to full + (CardRarity.MYTHIC to emptyList()),
    )

    @Test fun `taux affiches egaux aux regles du moteur pour les 12 packs`() {
        PackTier.entries.forEach { tier ->
            PackFamily.entries.forEach { family ->
                val rules = PackRules.forPool(tier, pools.getValue(family))
                val odds = PackOdds(PackRules.forPool(tier, pools.getValue(family)))
                val label = "$tier $family"
                assertEquals(label, rules.cardTable.chancesPercent(), odds.cardChancesPercent())
                assertEquals(label, rules.guaranteed, odds.guaranteedRarity)
                assertEquals(label, rules.godTable.chancesPercent().filterKeys { it >= CardRarity.EPIC }, odds.godPackCardChancesPercent())
                assertEquals(label, 100f, odds.cardChancesPercent().values.sum(), epsilon)
                assertEquals(label, 100f, odds.godPackCardChancesPercent().values.sum(), epsilon)
            }
        }
    }

    @Test fun `god pack Epique ou mieux et zero pour cent de Mythique pour les personnages`() {
        val people = PackOdds(PackRules.forPool(PackTier.STANDARD, pools.getValue(PackFamily.PEOPLE)))
        assertEquals(CardRarity.EPIC, people.godPackMinRarity)
        assertEquals(0f, people.cardChancesPercent().getValue(CardRarity.MYTHIC), epsilon)
        assertEquals(0f, people.godPackCardChancesPercent().getValue(CardRarity.MYTHIC), epsilon)
    }

    @Test fun `constantes lues dans le moteur`() {
        assertEquals(5, PackOdds.CARDS_PER_PACK)
        assertEquals(1f, PackOdds.GOD_PACK_CHANCE_PERCENT, epsilon)
    }
}
