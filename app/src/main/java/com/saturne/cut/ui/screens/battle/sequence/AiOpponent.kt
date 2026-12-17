package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.StrategistAiConfig
import com.saturne.cut.domain.battle.ai.ThinkingTime
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

/**
 * L'IA du combat solo (camp B). Contre un niveau ([setLevel]), elle réfléchit pendant le tour du joueur et ne dévoile son
 * coup qu'après le délai du niveau ; hors d'un niveau (tutoriel, tests de salles, outils), l'IA gloutonne joue à la
 * résolution, sans délai.
 */
internal class AiOpponent(
    /** Portée des réflexions ; lue au besoin seulement (le ViewModel la fournit). */
    private val scope: () -> CoroutineScope,
    /** Où l'IA réfléchit à son coup pendant le tour du joueur. */
    private val thinkContext: CoroutineContext,
    /** Multiplie les temps de réflexion des niveaux (1 : ceux du jeu). */
    private val thinkingScale: Double,
    /** Énergie que l'IA s'autorise au tour de [BattleState] (outil de test à énergie illimitée), sinon [Int.MAX_VALUE]. */
    private val energyCap: (BattleState) -> Int,
    /** Prévient le ViewModel que [isWaiting] vient de passer à vrai (à publier). */
    private val onWaiting: () -> Unit,
) : BattleOpponent {
    private var ai: BattleAi = GreedyAi()

    /** Niveau affronté ; null hors d'un niveau. */
    var level: DifficultyLevel? = null
        private set

    /** Hasard de l'IA, tiré de la graine de la partie à chaque [start]. */
    private var random: Random = Random(0)

    /** Coup de l'IA en préparation pour le tour en cours (niveau choisi seulement). */
    private var thinking: Deferred<TurnPlan>? = null

    /** Instant où le tour est devenu jouable (le délai de l'IA court depuis), 0 tant qu'il ne l'est pas. */
    private var playableNanos = 0L

    override var isWaiting = false
        private set

    override val allowsRestart: Boolean get() = true

    /** Joue le niveau [chosen] (une IA neuve), ou l'IA gloutonne si null. */
    fun setLevel(chosen: DifficultyLevel?) {
        level = chosen
        ai = chosen?.ai(thinkingScale) ?: GreedyAi()
    }

    override fun start(deckA: List<CardDef>, deckB: List<CardDef>, config: BattleConfig, seed: Long): BattleTurnRunner.Started {
        random = Random(seed * 31 + 2)
        return BattleTurnRunner.start(deckA, deckB, config, seed, ai, random)
    }

    /**
     * Lance la réflexion de l'IA pour le tour qui vient de s'ouvrir : elle calcule pendant que le joueur joue, sur ce qu'elle
     * voit à cet instant, jamais sur le coup du joueur (les poses sont simultanées). Sans effet hors d'un niveau.
     */
    override fun onTurnOpened(state: BattleState, config: BattleConfig) {
        cancel()
        if (level == null || state.phase != TurnPhase.PLANNING) return
        val view = PlayerView.of(state, Side.B, config)
        val opponent = ai
        val rnd = random
        // Interruptible : annulée, la recherche s'arrête au prochain point de contrôle
        thinking = scope().async(thinkContext) { runInterruptible { opponent.plan(view, rnd) } }
    }

    override fun onTurnPlayable() {
        if (playableNanos == 0L) playableNanos = System.nanoTime()
    }

    override suspend fun resolve(before: BattleState, mine: LocalTurn, config: BattleConfig): BattleTurnRunner.TurnOutcome {
        // Tout est relevé avant la première suspension : une relance pendant l'attente ne mélange pas deux parties
        val rnd = random
        val opponent = ai
        val preparing = thinking
        thinking = null
        var prepared: TurnPlan? = null
        if (preparing != null) {
            isWaiting = true
            onWaiting()
            prepared = awaitPlan(preparing, PlayerView.of(before, Side.B, config), rnd)
            isWaiting = false
        }
        return withContext(Dispatchers.Default) {
            BattleTurnRunner.resolve(before, mine.plan, opponent, rnd, config, energyCap(before), prepared)
        }
    }

    override fun cancel() {
        thinking?.cancel()
        thinking = null
        playableNanos = 0L
        isWaiting = false
    }

    /**
     * Le coup de l'IA, une fois son délai de réflexion écoulé : pas avant [ThinkingTime.minMillis] après que le tour est
     * devenu jouable, ni après [ThinkingTime.MAX_MILLIS] (alors un coup rapide remplace la recherche inachevée).
     */
    private suspend fun awaitPlan(job: Deferred<TurnPlan>, view: PlayerView, random: Random): TurnPlan {
        val thinkingTime = level?.thinking ?: ThinkingTime(0)
        // Depuis que le tour est jouable ; 0 si l'instant n'a pas été noté
        fun elapsedMillis() = if (playableNanos == 0L) 0L else (System.nanoTime() - playableNanos) / NANOS_PER_MILLI
        val cap = (ThinkingTime.MAX_MILLIS * thinkingScale).toLong()
        val plan = withTimeoutOrNull((cap - elapsedMillis()).coerceAtLeast(0)) {
            try { job.await() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
        }
        val wait = (thinkingTime.minMillis * thinkingScale).toLong() - elapsedMillis()
        if (plan != null && wait > 0) delay(wait)
        if (plan != null) return plan
        job.cancel()
        return withContext(Dispatchers.Default) { StrategistAi(StrategistAiConfig(opponentSamples = 0)).plan(view, random) }
    }

    private companion object { const val NANOS_PER_MILLI = 1_000_000L }
}
