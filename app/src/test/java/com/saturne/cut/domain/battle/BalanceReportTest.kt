package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.Scenarios
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Rapport d'équilibrage : CineClap/03-stats/calcul-stats.md section 7 (risques) ; écrit app/build/reports/cineclap-sim.txt. */
class BalanceReportTest {
    @Test fun writeBalanceReport() {
        val out = StringBuilder()
        for (sc in Scenarios.all(gamesPerSide = 2_500, baseSeed = 2026)) {
            val report = BatchSimulator.run(sc.spec)
            assertEquals(5_000, report.games)
            report.rates().forEach { assertTrue(it in 0.0..1.0) }
            out.append("=== ").append(sc.name).append(" ===\n").append(report.format()).append("\n\n")
        }
        val file = File(System.getProperty("user.dir"), "build/reports/cineclap-sim.txt")
        file.parentFile.mkdirs()
        file.writeText(out.toString())
        assertTrue(file.length() > 0)
    }
}
