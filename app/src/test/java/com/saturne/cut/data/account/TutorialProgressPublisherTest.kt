package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.ActiveSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialProgressPublisherTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val sessions = MutableStateFlow<ActiveSession?>(null)
    private val progress = MutableStateFlow(AccountTutorialProgress.NONE)
    private val pushed = ArrayList<Pair<String, AccountTutorialProgress>>()

    private val publisher = TutorialProgressPublisher(
        sessions = sessions,
        progress = progress,
        push = { uid, value -> pushed += uid to value; Result.success(Unit) },
        scope = scope,
    )

    @After
    fun tearDown() = scope.cancel()

    @Test fun horsSession_rienNEstEnvoye() {
        publisher.start()
        progress.value = AccountTutorialProgress(1, 3)
        assertTrue(pushed.isEmpty())
    }

    @Test fun aLOuverture_puisAChaqueAvancee_surLeCompteDeLaSession() {
        publisher.start()
        sessions.value = ActiveSession("uid-a", "S1")
        progress.value = AccountTutorialProgress(0, 2)
        progress.value = AccountTutorialProgress(1, 3)
        assertEquals(
            listOf("uid-a" to AccountTutorialProgress.NONE, "uid-a" to AccountTutorialProgress(0, 2), "uid-a" to AccountTutorialProgress(1, 3)),
            pushed,
        )
    }

    @Test fun laRemiseAZeroDuChangementDeCompte_nAtteintPasLeCompteQuitte() {
        publisher.start()
        sessions.value = ActiveSession("uid-a", "S1")
        progress.value = AccountTutorialProgress(3, 3)
        sessions.value = null
        progress.value = AccountTutorialProgress.NONE
        sessions.value = ActiveSession("uid-b", "S2")
        // Le compte A ne reçoit que son ouverture et son avancée, jamais la remise à zéro
        assertEquals(
            listOf("uid-a" to AccountTutorialProgress.NONE, "uid-a" to AccountTutorialProgress(3, 3), "uid-b" to AccountTutorialProgress.NONE),
            pushed,
        )
    }
}
