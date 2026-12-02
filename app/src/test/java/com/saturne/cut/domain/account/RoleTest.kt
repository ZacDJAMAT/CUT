package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Test

class RoleTest {

    @Test
    fun `chaque role se relit depuis sa valeur stockee`() {
        Role.entries.forEach { role -> assertEquals(role, Role.fromStorage(role.storageKey)) }
    }

    @Test
    fun `les valeurs stockees sont celles des regles Firestore`() {
        assertEquals(listOf("player", "tester", "admin"), Role.entries.map { it.storageKey })
    }

    @Test
    fun `une valeur absente ou inconnue donne le role joueur`() {
        assertEquals(Role.PLAYER, Role.fromStorage(null))
        assertEquals(Role.PLAYER, Role.fromStorage(""))
        assertEquals(Role.PLAYER, Role.fromStorage("ADMIN"))
        assertEquals(Role.PLAYER, Role.fromStorage("superadmin"))
    }
}
