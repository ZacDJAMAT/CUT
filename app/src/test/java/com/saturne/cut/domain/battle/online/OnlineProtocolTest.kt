package com.saturne.cut.domain.battle.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OnlineProtocolTest {
    @Test fun codes_useOnlyUnambiguousCharacters() {
        for (c in "0O1I") assertFalse(c in OnlineProtocol.CODE_ALPHABET)
        val random = Random(1)
        repeat(500) {
            val code = OnlineProtocol.newCode(random)
            assertEquals(OnlineProtocol.CODE_LENGTH, code.length)
            assertEquals(code, OnlineProtocol.normalizeCode(code))
        }
    }

    @Test fun normalizeCode_acceptsTypedVariants_andRejectsTheRest() {
        assertEquals("ABC234", OnlineProtocol.normalizeCode(" abc 234 "))
        assertNull(OnlineProtocol.normalizeCode("ABC23"))
        assertNull(OnlineProtocol.normalizeCode("ABC2340"))
        assertNull(OnlineProtocol.normalizeCode("ABCO34"))
        assertNull(OnlineProtocol.normalizeCode("ABC-34"))
    }

    @Test fun seats_mapToTheirSides() {
        for (seat in Seat.entries) {
            assertEquals(seat, Seat.of(seat.side))
            assertEquals(seat.opponent.side, seat.side.opponent)
        }
        assertTrue(Seat.HOST.side == com.saturne.cut.domain.battle.model.Side.A)
    }
}
