package com.saturne.cut.domain.battle

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** CineClap/05-architecture/architecture.md : moteur pur Kotlin, sans dépendance Android. */
class BattlePurityTest {
    private fun battleDir(): File {
        val rel = "src/main/java/com/saturne/cut/domain/battle"
        return listOf(File(rel), File("app/$rel")).first { it.isDirectory }
    }

    @Test fun noAndroidImportInDomainBattle() {
        val files = battleDir().walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty())
        val offenders = files.filter { f -> f.readLines().any { it.trim().startsWith("import android") || it.trim().startsWith("import androidx") } }
        assertTrue("imports Android dans : $offenders", offenders.isEmpty())
    }
}
