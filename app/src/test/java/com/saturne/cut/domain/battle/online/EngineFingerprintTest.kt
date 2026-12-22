package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.catalog.MythicTestDecks
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Empreinte de référence du moteur : des parties scriptées (sans IA, dont les réglages bougent) sur des graines fixes, et
 * leurs empreintes de chaque tour, figées ici. Deux appareils ne jouent ensemble qu'à [OnlineProtocol.RULES_VERSION] égale :
 * si ce test casse, une partie ne se déroule plus pareil (règles, salles, capacités, catalogue des decks d'essai).
 * Alors incrémenter RULES_VERSION et recopier les nouvelles empreintes, les deux dans le même changement.
 */
class EngineFingerprintTest {
    private class Game(val deckA: List<CardDef>, val deckB: List<CardDef>, val config: BattleConfig, val seed: Long)

    private val games = listOf(
        Game(RealDecks.PALIER_1, RealDecks.FULL_CURVE, RealBattleConfig.WITH_ROOMS, 11),
        Game(RealDecks.FULL_CURVE, RealDecks.PALIER_1, RealBattleConfig.WITH_ROOMS, 2026),
        Game(MythicTestDecks.all[0].cards, MythicTestDecks.all[1].cards, OnlineKit.forcedConfig, 17),
        Game(MythicTestDecks.all[2].cards, RealDecks.PALIER_1, RealBattleConfig.WITH_ROOMS, 42),
    )

    /** Empreintes de chaque tour ouvert puis de l'état final, jointes par des virgules. */
    private fun fingerprint(game: Game): String {
        val digests = ArrayList<String>()
        var state = LockstepResolver.start(game.deckA, game.deckB, game.config, game.seed).state
        while (state.phase == TurnPhase.PLANNING) {
            val digest = StateDigest.of(state)
            digests += digest
            val (pickA, planA) = OnlineKit.scriptedTurn(state, game.config)
            val (pickB, planB) = OnlineKit.scriptedTurn(state.mirrored(), game.config)
            val step = LockstepResolver.resolve(state, OnlineTurn(planA, pickA, digest), OnlineTurn(planB, pickB, digest), game.config)
            state = (step as LockstepResolver.Step.Resolved).state
        }
        digests += StateDigest.of(state)
        return digests.joinToString(",")
    }

    @Test fun referenceGames_keepTheirFingerprints() {
        // 5 : protocole de la mise du Clap! (salons publics), empreintes du moteur inchangées
        assertEquals("changer les empreintes impose d'incrémenter RULES_VERSION", 5, OnlineProtocol.RULES_VERSION)
        assertEquals(EXPECTED, games.map(::fingerprint))
    }

    private companion object {
        val EXPECTED = listOf(
            "a2527ee5ed906b92,726cba5dbcd438a9,46da2977a5a06e29,57997184586b9560,377c0b6e4298f594,e0dc8d11e0a6ff4f,c292d6b3962ba61b",
            "09be4f1d37ffab4a,1ca7be658a655c50,25a60c54f6de52ee,b0eb2c1c61539282,7f2efcf89d3d7d17,e55d7e3b1074d303,90563d8ef8b01042",
            "22e3f00acbbe5a79,073e074bb3514e79,0686280be93d796d,7f42010e7a547318,26964465c6577ddf,3305aa2931a4d52d,12bd9ab7fd50df95",
            "ec8a0b3e59d762fe,10fd94faaa92c09a,b00524c6f30c09a8,d6c358c349e10467,7cc7b252fe126b1e,ceed53b12883b4a5,b86b21db52cb6c5d",
        )
    }
}
