package com.saturne.cut.ui.screens.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfilePageTest {

    @Test
    fun `les outils de test sans droit retombent sur le profil`() {
        assertEquals(ProfilePage.HOME, resolveProfilePage(ProfilePage.TEST_TOOLS, canOpenTestTools = false, canManageRoles = true))
    }

    @Test
    fun `la gestion des roles sans droit retombe sur le profil`() {
        assertEquals(ProfilePage.HOME, resolveProfilePage(ProfilePage.ROLE_ADMIN, canOpenTestTools = true, canManageRoles = false))
    }

    @Test
    fun `avec les droits la sous-page reservee est conservee`() {
        assertEquals(ProfilePage.TEST_TOOLS, resolveProfilePage(ProfilePage.TEST_TOOLS, canOpenTestTools = true, canManageRoles = false))
        assertEquals(ProfilePage.ROLE_ADMIN, resolveProfilePage(ProfilePage.ROLE_ADMIN, canOpenTestTools = false, canManageRoles = true))
    }

    @Test
    fun `l'accueil, la vitrine et les amis ne dependent d'aucun droit`() {
        listOf(ProfilePage.HOME, ProfilePage.SHOWCASE_EDITOR, ProfilePage.FRIENDS).forEach { page ->
            assertEquals(page, resolveProfilePage(page, canOpenTestTools = false, canManageRoles = false))
        }
    }
}
