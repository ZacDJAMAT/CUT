package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessPolicyTest {

    private val none = Access(devTab = false, battleDebugTools = false, manageRoles = false)
    private val tools = Access(devTab = true, battleDebugTools = true, manageRoles = false)
    private val admin = Access(devTab = true, battleDebugTools = true, manageRoles = true)

    @Test
    fun `en release un invite ou un joueur n'a aucun outil`() {
        assertEquals(none, AccessPolicy.resolve(role = null, debuggableBuild = false))
        assertEquals(none, AccessPolicy.resolve(Role.PLAYER, debuggableBuild = false))
    }

    @Test
    fun `en release testeur et admin ont les outils de test`() {
        assertEquals(tools, AccessPolicy.resolve(Role.TESTER, debuggableBuild = false))
        assertEquals(admin, AccessPolicy.resolve(Role.ADMIN, debuggableBuild = false))
    }

    @Test
    fun `une build debug garde ses outils quel que soit le role`() {
        assertEquals(tools, AccessPolicy.resolve(role = null, debuggableBuild = true))
        assertEquals(tools, AccessPolicy.resolve(Role.PLAYER, debuggableBuild = true))
        assertEquals(tools, AccessPolicy.resolve(Role.TESTER, debuggableBuild = true))
    }

    @Test
    fun `seul l'admin gere les roles, meme en debug`() {
        assertEquals(admin, AccessPolicy.resolve(Role.ADMIN, debuggableBuild = true))
        Role.entries.filter { it != Role.ADMIN }.forEach { role ->
            assertEquals(false, AccessPolicy.resolve(role, debuggableBuild = true).manageRoles)
        }
    }
}
