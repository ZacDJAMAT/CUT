package com.saturne.cut.domain.collection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionMergeTest {

    private val session = "S"

    private fun local(id: String, count: Int, localCount: Int = count, at: Long = 100L, dirty: Boolean = true) = OwnedCard(
        id = id, count = count, localCount = localCount, acquiredAt = at, mediaType = 0,
        rarityId = 2, notorietyScore = 1.0, title = "local $id", releaseYear = 2001, dirty = dirty,
    )

    private fun remote(id: String, counts: Map<String, Int>, firstAt: Map<String, Long>) = RemoteCard(
        id = id, counts = counts, firstAt = firstAt, mediaType = 1,
        rarityId = 4, notorietyScore = 9.0, title = "distant $id", releaseYear = null,
    )

    // --- Fusion invitée ---

    @Test
    fun `une carte des deux cotes additionne les exemplaires et garde la date la plus ancienne`() {
        val merged = CollectionMerge.mergeGuest(
            guest = listOf(local("a", count = 2, at = 500L)),
            remote = listOf(remote("a", mapOf("X" to 3, "Y" to 1), mapOf("X" to 300L, "Y" to 900L))),
        ).single()

        assertEquals(6, merged.count)
        assertEquals(2, merged.localCount)
        assertEquals(300L, merged.acquiredAt)
        assertTrue(merged.dirty)
        // Les métadonnées invitées priment : ce sont celles du catalogue de cette build
        assertEquals("local a", merged.title)
    }

    @Test
    fun `une carte seulement invitee devient la part de la session, a envoyer`() {
        val merged = CollectionMerge.mergeGuest(listOf(local("a", count = 3, at = 42L)), emptyList()).single()

        assertEquals(3, merged.count)
        assertEquals(3, merged.localCount)
        assertEquals(42L, merged.acquiredAt)
        assertTrue(merged.dirty)
    }

    @Test
    fun `une carte seulement distante est reprise sans rien a envoyer`() {
        val merged = CollectionMerge.mergeGuest(
            emptyList(),
            listOf(remote("b", mapOf("X" to 2, "Y" to 2), mapOf("X" to 700L, "Y" to 600L))),
        ).single()

        assertEquals(4, merged.count)
        assertEquals(0, merged.localCount)
        assertEquals(600L, merged.acquiredAt)
        assertFalse(merged.dirty)
        assertEquals("distant b", merged.title)
        assertEquals(4, merged.rarityId)
    }

    @Test
    fun `rejouer une fusion deja ecrite ne compte pas deux fois le compte`() {
        val distant = listOf(remote("a", mapOf("X" to 3), mapOf("X" to 10L)))
        val first = CollectionMerge.mergeGuest(listOf(local("a", count = 2)), distant)
        val replayed = CollectionMerge.mergeGuest(first, distant)

        assertEquals(first, replayed)
    }

    @Test
    fun `une carte distante sans exemplaire n'est pas creee`() {
        assertTrue(CollectionMerge.mergeGuest(emptyList(), listOf(remote("z", emptyMap(), emptyMap()))).isEmpty())
    }

    @Test
    fun `la fusion couvre l'union des deux collections`() {
        val merged = CollectionMerge.mergeGuest(
            listOf(local("a", 1), local("b", 1)),
            listOf(remote("b", mapOf("X" to 1), mapOf("X" to 1L)), remote("c", mapOf("X" to 1), mapOf("X" to 1L))),
        )
        assertEquals(setOf("a", "b", "c"), merged.map { it.id }.toSet())
    }

    // --- Mises à jour distantes ---

    @Test
    fun `la part de la session est exclue de la somme des autres`() {
        val updated = CollectionMerge.applyRemote(
            local = local("a", count = 5, localCount = 2),
            remote = remote("a", mapOf(session to 2, "X" to 4), mapOf(session to 100L, "X" to 50L)),
            sessionId = session,
        )

        assertEquals(6, updated?.count)
        assertEquals(2, updated?.localCount)
        assertEquals(50L, updated?.acquiredAt)
    }

    @Test
    fun `une valeur distante en retard ne fait pas reculer la part locale`() {
        val updated = CollectionMerge.applyRemote(
            local = local("a", count = 3, localCount = 3, dirty = true),
            remote = remote("a", mapOf(session to 1), mapOf(session to 100L)),
            sessionId = session,
        )

        assertEquals(3, updated?.localCount)
        assertEquals(3, updated?.count)
        assertEquals(true, updated?.dirty)
    }

    @Test
    fun `une base restauree reprend la part plus grande connue du compte`() {
        val updated = CollectionMerge.applyRemote(
            local = local("a", count = 1, localCount = 1, dirty = false),
            remote = remote("a", mapOf(session to 4, "X" to 1), mapOf(session to 100L, "X" to 100L)),
            sessionId = session,
        )

        assertEquals(4, updated?.localCount)
        assertEquals(5, updated?.count)
    }

    @Test
    fun `une carte inconnue localement est creee depuis le compte, sans rien a envoyer`() {
        val updated = CollectionMerge.applyRemote(
            local = null,
            remote = remote("n", mapOf("X" to 2), mapOf("X" to 77L)),
            sessionId = session,
        )

        assertEquals(2, updated?.count)
        assertEquals(0, updated?.localCount)
        assertEquals(77L, updated?.acquiredAt)
        assertEquals(false, updated?.dirty)
    }

    @Test
    fun `appliquer deux fois la meme carte distante ne change rien`() {
        val distant = remote("a", mapOf(session to 2, "X" to 3), mapOf(session to 10L, "X" to 20L))
        val once = CollectionMerge.applyRemote(local("a", count = 2, localCount = 2), distant, session)
        val twice = CollectionMerge.applyRemote(once, distant, session)

        assertEquals(once, twice)
    }

    @Test
    fun `une carte distante vide et inconnue localement n'est pas creee`() {
        assertNull(CollectionMerge.applyRemote(null, remote("z", emptyMap(), emptyMap()), session))
    }
}
