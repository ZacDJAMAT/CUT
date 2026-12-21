package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessPolicyTest {

    /** Toutes les situations de compte : invité (null) puis chaque rôle. */
    private val roles: List<Role?> = listOf(null) + Role.entries
    private val builds = listOf(false, true)

    @Test
    fun `un invite ou un joueur n'a jamais les outils de test, meme en debug`() {
        builds.forEach { debuggable ->
            assertFalse(AccessPolicy.resolve(role = null, debuggableBuild = debuggable).devTab)
            assertFalse(AccessPolicy.resolve(Role.PLAYER, debuggableBuild = debuggable).devTab)
        }
    }

    @Test
    fun `testeur et admin ont les outils de test en release comme en debug`() {
        builds.forEach { debuggable ->
            assertTrue(AccessPolicy.resolve(Role.TESTER, debuggableBuild = debuggable).devTab)
            assertTrue(AccessPolicy.resolve(Role.ADMIN, debuggableBuild = debuggable).devTab)
        }
    }

    @Test
    fun `les outils de debug du combat gardent leur regle (build debug ou testeur ou admin)`() {
        roles.forEach { role ->
            builds.forEach { debuggable ->
                val expected = debuggable || role == Role.TESTER || role == Role.ADMIN
                assertEquals(
                    "rôle $role, debug $debuggable",
                    expected,
                    AccessPolicy.resolve(role, debuggableBuild = debuggable).battleDebugTools,
                )
            }
        }
    }

    @Test
    fun `seuls testeur et admin peuvent recharger leurs packs, quelle que soit la build`() {
        roles.forEach { role ->
            builds.forEach { debuggable ->
                val expected = role == Role.TESTER || role == Role.ADMIN
                assertEquals("rôle $role, debug $debuggable", expected, AccessPolicy.resolve(role, debuggable).canRefillPacks)
            }
        }
    }

    @Test
    fun `seul l'admin gere les roles, quelle que soit la build`() {
        roles.forEach { role ->
            builds.forEach { debuggable ->
                assertEquals(role == Role.ADMIN, AccessPolicy.resolve(role, debuggableBuild = debuggable).manageRoles)
            }
        }
    }

    @Test
    fun `seul l'admin edite son solde, quelle que soit la build`() {
        roles.forEach { role ->
            builds.forEach { debuggable ->
                assertEquals(role == Role.ADMIN, AccessPolicy.resolve(role, debuggableBuild = debuggable).editWallet)
            }
        }
    }

    @Test
    fun `droits complets attendus par role en release`() {
        assertEquals(Access(devTab = false, battleDebugTools = false, manageRoles = false, editWallet = false, canRefillPacks = false), AccessPolicy.resolve(null, false))
        assertEquals(Access(devTab = false, battleDebugTools = false, manageRoles = false, editWallet = false, canRefillPacks = false), AccessPolicy.resolve(Role.PLAYER, false))
        assertEquals(Access(devTab = true, battleDebugTools = true, manageRoles = false, editWallet = false, canRefillPacks = true), AccessPolicy.resolve(Role.TESTER, false))
        assertEquals(Access(devTab = true, battleDebugTools = true, manageRoles = true, editWallet = true, canRefillPacks = true), AccessPolicy.resolve(Role.ADMIN, false))
    }

    @Test
    fun `en debug un joueur garde les outils du combat sans les outils de test`() {
        assertEquals(Access(devTab = false, battleDebugTools = true, manageRoles = false, editWallet = false, canRefillPacks = false), AccessPolicy.resolve(null, true))
        assertEquals(Access(devTab = false, battleDebugTools = true, manageRoles = false, editWallet = false, canRefillPacks = false), AccessPolicy.resolve(Role.PLAYER, true))
    }
}
