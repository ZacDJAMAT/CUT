package com.saturne.cut.ui.screens.profile

import com.saturne.cut.domain.account.Role
import com.saturne.cut.ui.screens.profile.components.pendingCardsMessage
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileLabelsTest {

    @Test
    fun `les roles sont nommes en francais`() {
        assertEquals("Joueur", ProfileLabels.role(Role.PLAYER))
        assertEquals("Testeur", ProfileLabels.role(Role.TESTER))
        assertEquals("Administrateur", ProfileLabels.role(Role.ADMIN))
    }

    @Test
    fun `la date d'inscription est en toutes lettres dans le fuseau donne`() {
        val millis = ZonedDateTime.of(2026, 12, 3, 23, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals("3 décembre 2026", ProfileLabels.memberSince(millis, ZoneOffset.UTC))
        // Une heure plus à l'est, on est déjà le lendemain
        assertEquals("4 décembre 2026", ProfileLabels.memberSince(millis, ZoneOffset.ofHours(1)))
    }

    @Test
    fun `sans horodatage serveur aucune date n'est inventee`() {
        assertNull(ProfileLabels.memberSince(null, ZoneOffset.UTC))
    }

    @Test
    fun `l'initiale est en majuscule et a un repli`() {
        assertEquals("É", ProfileLabels.avatarInitial(" élodie"))
        assertEquals("?", ProfileLabels.avatarInitial("  "))
    }

    @Test
    fun `le message des cartes en attente s'accorde`() {
        assertTrue(pendingCardsMessage(1).startsWith("1 carte n'est pas encore sauvegardée"))
        assertTrue(pendingCardsMessage(3).startsWith("3 cartes ne sont pas encore sauvegardées"))
    }
}
