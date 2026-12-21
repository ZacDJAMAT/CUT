package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AccessPolicyTest {

    /** Toutes les situations de compte : invité (null) puis chaque rôle. */
    private val roles: List<Role?> = listOf(null) + Role.entries

    @Test
    fun `un invite ou un joueur n'a jamais les outils de test`() {
        assertFalse(AccessPolicy.resolve(null).devTab)
        assertFalse(AccessPolicy.resolve(Role.PLAYER).devTab)
    }

    @Test
    fun `seul l'admin a les outils de test du combat`() {
        roles.forEach { assertEquals("rôle $it", it == Role.ADMIN, AccessPolicy.resolve(it).battleDebugTools) }
    }

    @Test
    fun `seuls testeur et admin ont l'onglet de test et la recharge des packs`() {
        roles.forEach {
            val expected = it == Role.TESTER || it == Role.ADMIN
            assertEquals("rôle $it", expected, AccessPolicy.resolve(it).devTab)
            assertEquals("rôle $it", expected, AccessPolicy.resolve(it).canRefillPacks)
        }
    }

    @Test
    fun `seul l'admin gere les roles`() {
        roles.forEach { assertEquals(it == Role.ADMIN, AccessPolicy.resolve(it).manageRoles) }
    }

    @Test
    fun `seul l'admin edite son solde`() {
        roles.forEach { assertEquals(it == Role.ADMIN, AccessPolicy.resolve(it).editWallet) }
    }

    @Test
    fun `droits complets attendus par role`() {
        val none = Access(devTab = false, battleDebugTools = false, manageRoles = false, editWallet = false, canRefillPacks = false)
        assertEquals(none, AccessPolicy.resolve(null))
        assertEquals(none, AccessPolicy.resolve(Role.PLAYER))
        assertEquals(Access(devTab = true, battleDebugTools = false, manageRoles = false, editWallet = false, canRefillPacks = true), AccessPolicy.resolve(Role.TESTER))
        assertEquals(Access(devTab = true, battleDebugTools = true, manageRoles = true, editWallet = true, canRefillPacks = true), AccessPolicy.resolve(Role.ADMIN))
    }
}
