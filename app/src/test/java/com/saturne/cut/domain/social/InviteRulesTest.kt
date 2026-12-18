package com.saturne.cut.domain.social

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class InviteRulesTest {

    private val minute = TimeUnit.MINUTES.toMillis(1)
    private fun invite(createdAt: Long?) = GameInvite("ami", "Ami", "ABC234", createdAt)

    @Test
    fun `une invitation recente est vivante`() {
        assertTrue(InviteRules.isLive(invite(createdAt = 1_000), nowMillis = 1_000 + 5 * minute))
    }

    @Test
    fun `une invitation vit 15 minutes, pas une milliseconde de plus`() {
        val created = 1_000L
        assertTrue(InviteRules.isLive(invite(created), created + 15 * minute))
        assertFalse(InviteRules.isLive(invite(created), created + 15 * minute + 1))
    }

    @Test
    fun `une invitation sans date serveur est masquee`() {
        assertFalse(InviteRules.isLive(invite(createdAt = null), nowMillis = 1_000))
    }

    @Test
    fun `une date legerement future reste vivante`() {
        assertTrue(InviteRules.isLive(invite(createdAt = 10_000), nowMillis = 9_000))
    }
}
