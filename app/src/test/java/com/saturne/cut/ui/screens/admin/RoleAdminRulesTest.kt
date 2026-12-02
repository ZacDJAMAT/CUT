package com.saturne.cut.ui.screens.admin

import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.UserCursor
import com.saturne.cut.domain.account.UserPage
import com.saturne.cut.domain.account.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleAdminRulesTest {

    private fun user(uid: String, role: Role = Role.PLAYER) =
        UserProfile(uid = uid, displayName = uid, email = "$uid@cut.fr", role = role, createdAtMillis = null, showcase = null)

    private val state = RoleAdminUiState(users = listOf(user("admin", Role.ADMIN), user("bob")), selfUid = "admin")

    @Test
    fun `l'administrateur ne modifie pas son propre role`() {
        assertFalse(RoleAdminRules.canEdit(state, "admin"))
        assertTrue(RoleAdminRules.canEdit(state, "bob"))
    }

    @Test
    fun `une seule modification a la fois`() {
        assertFalse(RoleAdminRules.canEdit(state.copy(updatingUid = "bob"), "carl"))
    }

    @Test
    fun `une page s'ajoute sans doublon et donne le curseur suivant`() {
        val next = RoleAdminRules.appendPage(state.copy(loading = true), UserPage(listOf(user("bob"), user("carl")), nextCursor = UserCursor("carl@cut.fr", "carl")))
        assertEquals(listOf("admin", "bob", "carl"), next.users.map { it.uid })
        assertEquals(UserCursor("carl@cut.fr", "carl"), next.nextCursor)
        assertFalse(next.loading)
        assertTrue(next.canLoadMore)
    }

    @Test
    fun `la derniere page arrete la pagination`() {
        val last = RoleAdminRules.appendPage(state, UserPage(emptyList(), nextCursor = null))
        assertFalse(last.canLoadMore)
    }

    @Test
    fun `un role enregistre est reflete et libere la ligne`() {
        val updated = RoleAdminRules.withRole(state.copy(updatingUid = "bob"), "bob", Role.TESTER)
        assertEquals(Role.TESTER, updated.users.first { it.uid == "bob" }.role)
        assertEquals(Role.ADMIN, updated.users.first { it.uid == "admin" }.role)
        assertNull(updated.updatingUid)
    }
}
