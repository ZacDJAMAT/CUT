package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealCardCatalog
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.SimulationSpec
import com.saturne.cut.domain.battle.stats.FormulaConfig
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Cherche 5 decks d'équilibrage de profils différents et de même niveau (calcul-stats.md « Objectifs mesurables »),
 * au coût maximum de chaque case (composition-decks.md) : 8 films et séries dont 1 légendaire et 1 épique, plus 4 personnes dont 2 légendaires.
 * Même courbe pour tous (films de coût 1, 1, 2, 2, 3, 3, 4, 5 et personnes de coût 3, 3, 5, 5), chaque deck a son profil de films
 * (tank, équilibré, canon de verre, ou une cadence mixte) ; les personnes sont fixes. Recherche par montée de colline, mêmes graines à chaque évaluation,
 * sur la partie à salles neutres ET sur celle à salles à effet de l'app (qui pèse plus).
 * Désactivé par défaut : `CINECLAP_DECK_SEARCH=1` (CINECLAP_SEARCH_STEPS, 400 par défaut ; CINECLAP_SEARCH_GAMES, 250 graines par couple).
 * Écrit `app/build/reports/cineclap-deck-search.md` et le fichier source généré `RealBalanceDeckData.kt` (cartes, visuels et
 * compositions des decks) ; relancer ensuite `RealCardStatsGeneratorTest` (CINECLAP_GENERATE_REAL=1) pour les stats des nouvelles cartes.
 */
class DeckSearchTest {
    private val smart = SmartAi()
    private val configs = listOf(BattleConfig(), RealBattleConfig.WITH_ROOMS)

    /** Un emplacement de film : coût, raretés acceptées et plage de part d'ATK (le profil). */
    private class Slot(val cost: Int, val rarities: Set<CardRarity>, val lo: Double, val hi: Double)

    private class Archetype(val id: String, val slots: List<Slot>, val persons: List<String>)

    /**
     * Films du « pack de base », un par case de la structure de deck (`DeckStructure.FILM_MAX_COSTS`), au coût maximum de la
     * case. Donc 1 légendaire, 1 épique, 4 rares et 2 communes.
     */
    private val filmSlots: List<Pair<Int, Set<CardRarity>>> = listOf(
        1 to setOf(CardRarity.COMMON), 1 to setOf(CardRarity.COMMON),
        2 to setOf(CardRarity.RARE), 2 to setOf(CardRarity.RARE), 3 to setOf(CardRarity.RARE), 3 to setOf(CardRarity.RARE),
        4 to setOf(CardRarity.EPIC), 5 to setOf(CardRarity.LEGENDARY),
    )

    private fun archetype(id: String, persons: List<String>, range: (Int) -> Pair<Double, Double>) =
        Archetype(id, filmSlots.map { (c, r) -> range(c).let { (lo, hi) -> Slot(c, r, lo, hi) } }, persons)

    private val tankMax = 0.48
    private val cannonMin = 0.55
    private val archetypes = listOf(
        archetype("muraille", listOf("george-clooney", "zack-snyder", "christopher-nolan", "morgan-freeman")) { 0.0 to tankMax },
        archetype("blockbusters", listOf("sandra-bullock", "zack-snyder", "steven-spielberg", "samuel-l-jackson")) { cannonMin to 1.0 },
        archetype("equilibre", listOf("val-kilmer", "george-clooney", "martin-scorsese", "robert-de-niro")) { 0.45 to 0.58 },
        archetype("rush", listOf("bryce-dallas-howard", "lana-wachowski", "quentin-tarantino", "leonardo-dicaprio")) { c -> if (c <= 2) cannonMin to 1.0 else 0.0 to tankMax },
        archetype("releve", listOf("halle-berry", "sandra-bullock", "peter-jackson", "harrison-ford")) { c -> if (c <= 2) 0.0 to tankMax else cannonMin to 1.0 },
    )

    @Test fun searchDecks() {
        assumeTrue("recherche désactivée (CINECLAP_DECK_SEARCH)", System.getenv("CINECLAP_DECK_SEARCH") == "1")
        val steps = System.getenv("CINECLAP_SEARCH_STEPS")?.toInt() ?: 400
        val seedsPerPair = System.getenv("CINECLAP_SEARCH_GAMES")?.toInt() ?: 250
        val pool = BalancePool(BalancePool.loadRows(), FormulaConfig())
        val buckets = HashMap<List<Any>, List<Int>>()
        fun bucket(s: Slot): List<Int> = buckets.getOrPut(listOf(s.cost, s.rarities, s.lo, s.hi)) {
            pool.cards.filter {
                !it.isPerson && it.rarity in s.rarities && it.cost == s.cost && it.share >= s.lo && it.share < s.hi
            }.sortedByDescending { pool.rows[it.index].source.voteCount }.take(TOP_VOTED).map { it.index }
        }
        // Films liés à une personne du deck (liens du catalogue de base), hors du top des votes : candidats en plus des buckets.
        val linked = archetypes.map { linkedPoolIndexes(pool, it) }
        val rng = Random(2026)
        val used = HashSet<Int>()
        // films[deck][slot] = index de pool : d'abord 2 films liés, placés dans un emplacement qui leur convient, puis le reste au hasard
        val films = archetypes.mapIndexed { d, a ->
            val chosen = arrayOfNulls<Int>(a.slots.size)
            val slotOrder = a.slots.indices.shuffled(rng)
            var placed = 0
            for (l in linked[d].shuffled(rng)) {
                if (placed == MIN_LINKS) break
                val s = slotOrder.firstOrNull { chosen[it] == null && fits(a.slots[it], pool.cards[l]) } ?: continue
                chosen[s] = l; used += l; placed++
            }
            a.slots.indices.map { s -> chosen[s] ?: bucket(a.slots[s]).filter { it !in used }.random(rng).also { used += it } }.toMutableList()
        }
        val persons = archetypes.map { a -> a.persons.map { personDef(pool, it) } }

        val executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        try {
            fun deckOf(d: Int): List<CardDef> = films[d].map { pool.cards[it].film!! } + persons[d]
            val rates = Array(configs.size) { Array(archetypes.size) { DoubleArray(archetypes.size) { Double.NaN } } }
            fun evaluate(changed: Int?) {
                val jobs = ArrayList<Triple<Int, Pair<Int, Int>, Future<Double>>>()
                for (c in configs.indices) for (i in archetypes.indices) for (j in i + 1 until archetypes.size) {
                    if (changed != null && i != changed && j != changed) continue
                    val a = deckOf(i); val b = deckOf(j)
                    jobs += Triple(c, i to j, executor.submit<Double> {
                        BatchSimulator.run(SimulationSpec(seedsPerPair, 1_000L, a, b, smart, smart, configs[c], mirror = true)).winRate1
                    })
                }
                for ((c, p, f) in jobs) { rates[c][p.first][p.second] = f.get(); rates[c][p.second][p.first] = 1 - rates[c][p.first][p.second] }
            }
            // La partie à salles à effet est celle que le joueur joue dans l'app : elle pèse triple.
            val configWeight = doubleArrayOf(1.0, 3.0)
            fun objective(): Double {
                var total = 0.0
                for (d in archetypes.indices) total += LINK_PENALTY * (MIN_LINKS - films[d].count { it in linked[d] }).coerceAtLeast(0)
                for (c in configs.indices) {
                    for (i in archetypes.indices) {
                        val avg = archetypes.indices.filter { it != i }.map { rates[c][i][it] }.average()
                        total += configWeight[c] * (avg - 0.5) * (avg - 0.5)
                        for (j in i + 1 until archetypes.size) total += configWeight[c] * 0.3 * (rates[c][i][j] - 0.5) * (rates[c][i][j] - 0.5)
                    }
                }
                return total
            }
            evaluate(null)
            var best = objective()
            val start = best
            var accepted = 0
            repeat(steps) {
                val d = rng.nextInt(archetypes.size)
                val s = rng.nextInt(archetypes[d].slots.size)
                val slot = archetypes[d].slots[s]
                val candidates = (bucket(slot) + linked[d].filter { fits(slot, pool.cards[it]) }).distinct().filter { it !in used }
                if (candidates.isEmpty()) return@repeat
                val old = films[d][s]
                val new = candidates.random(rng)
                val saved = rates.map { m -> m.map { it.copyOf() } }
                films[d][s] = new
                evaluate(d)
                val score = objective()
                if (score <= best) {
                    used -= old; used += new; best = score; accepted++
                } else {
                    films[d][s] = old
                    for (c in configs.indices) for (i in archetypes.indices) saved[c][i].copyInto(rates[c][i])
                }
            }
            println("recherche : objectif $start -> $best ($accepted changements acceptés sur $steps)")
            write(pool, films, rates, start, best, accepted, steps, seedsPerPair)
        } finally {
            executor.shutdown()
        }
    }

    /** Personne du catalogue de base, sous la forme de combat voulue (réalisateur ou acteur d'après son rôle), sans dépendre des stats figées. */
    private fun personDef(pool: BalancePool, id: String): CardDef {
        val source = baseSource(id)
        val card = pool.cards.first { it.dbId == source.dbId }
        // Liens de casting de la base pour cette personne (ids "f<dbId>" comme les films du pool).
        val links = dbLinks(listOf(source.dbId))[source.dbId].orEmpty().mapTo(HashSet()) { "f$it" }
        return if (source.kind == CardKind.DIRECTOR) card.director!!.copy(castingLinks = links) else card.actor!!.copy(castingLinks = links)
    }

    private fun baseSource(id: String) = RealCardCatalog.baseSources.first { it.id == id }

    /** Index de pool des films liés à une personne de [a] par les liens de casting de la base. */
    private fun linkedPoolIndexes(pool: BalancePool, a: Archetype): List<Int> {
        val works = dbLinks(a.persons.map { baseSource(it).dbId }).values.flatten().toSet()
        return pool.cards.filter { !it.isPerson && it.dbId in works }.map { it.index }
    }

    /** Liens de casting de la table `card_links` : dbId de personne -> dbIds des films et séries liés. */
    private fun dbLinks(personDbIds: List<Int>): Map<Int, Set<Int>> {
        val sqlite = System.getenv("CINECLAP_SQLITE") ?: "sqlite3"
        val db = File(System.getProperty("user.dir"), "src/main/assets/databases/cut_database.db")
        val query = "SELECT person_card_id, work_card_id FROM card_links WHERE person_card_id IN (${personDbIds.joinToString(",")})"
        val process = ProcessBuilder(sqlite, "-readonly", "-separator", "\t", db.absolutePath, query).start()
        val text = process.inputStream.bufferedReader().readText()
        check(process.waitFor(2, TimeUnit.MINUTES) && process.exitValue() == 0) { "sqlite3 : ${process.errorStream.bufferedReader().readText()}" }
        return text.lines().filter { it.isNotBlank() }
            .map { l -> l.split('\t').let { it[0].toInt() to it[1].toInt() } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    }

    private fun fits(s: Slot, c: PoolCard) = !c.isPerson && c.cost == s.cost && c.rarity in s.rarities && c.share >= s.lo && c.share < s.hi

    private class Detail(val dbId: Int, val title: String, val year: Int?, val mediaType: Int, val rarityId: Int, val tmdbId: Int, val image: String)

    private fun details(ids: List<Int>): Map<Int, Detail> {
        val sqlite = System.getenv("CINECLAP_SQLITE") ?: "sqlite3"
        val db = File(System.getProperty("user.dir"), "src/main/assets/databases/cut_database.db")
        val query = "SELECT id, title, release_year, media_type, rarity_id, tmdb_id, image_path FROM cards WHERE id IN (${ids.joinToString(",")})"
        val process = ProcessBuilder(sqlite, "-readonly", "-separator", "\t", db.absolutePath, query).start()
        val text = process.inputStream.bufferedReader().readText()
        check(process.waitFor(2, TimeUnit.MINUTES) && process.exitValue() == 0) { "sqlite3 : ${process.errorStream.bufferedReader().readText()}" }
        return text.lines().filter { it.isNotBlank() }.map { l ->
            val f = l.split('\t')
            Detail(f[0].toInt(), f[1], f[2].toIntOrNull(), f[3].toInt(), f[4].toInt(), f[5].toInt(), f[6])
        }.associateBy { it.dbId }
    }

    private fun slug(title: String, dbId: Int): String {
        val ascii = Normalizer.normalize(title, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return ascii.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(32) + "-$dbId"
    }

    private fun kotlinString(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\""

    private fun rarityName(id: Int) = CardRarity.entries[id - 1].name

    private fun write(
        pool: BalancePool, films: List<List<Int>>, rates: Array<Array<DoubleArray>>,
        start: Double, best: Double, accepted: Int, steps: Int, seeds: Int,
    ) {
        val deckFilms = films.map { d -> d.map { pool.cards[it] }.sortedWith(compareBy({ it.cost }, { it.rarity })) }
        val allIds = deckFilms.flatten().map { it.dbId }
        val info = details(allIds)
        val baseByDb = RealCardCatalog.baseSources.associateBy { it.dbId }
        fun idOf(dbId: Int) = baseByDb[dbId]?.id ?: slug(info.getValue(dbId).title, dbId)
        writeReport(deckFilms, info, rates, start, best, accepted, steps, seeds)
        writeKotlin(deckFilms, info, ::idOf, baseByDb.keys)
    }

    private fun writeReport(
        deckFilms: List<List<PoolCard>>, info: Map<Int, Detail>, rates: Array<Array<DoubleArray>>,
        start: Double, best: Double, accepted: Int, steps: Int, seeds: Int,
    ) {
        val out = StringBuilder("# Recherche de decks d'équilibrage\n\n")
        out.appendLine("Objectif ${"%.5f".format(Locale.ROOT, start)} -> ${"%.5f".format(Locale.ROOT, best)} ($accepted changements sur $steps essais, $seeds graines par couple et par config).\n")
        for ((d, a) in archetypes.withIndex()) {
            out.appendLine("## ${a.id}\n")
            out.appendLine("| dbId | Titre | Année | Coût | ATK/PV | Part d'ATK | Rareté |")
            out.appendLine("|---|---|---|---|---|---|---|")
            for (c in deckFilms[d]) {
                val f = c.film!!; val n = info.getValue(c.dbId)
                out.appendLine("| ${c.dbId} | ${n.title} | ${n.year} | ${c.cost} | ${f.atk}/${f.pv} | ${"%.2f".format(Locale.ROOT, c.share)} | ${c.rarity} |")
            }
            out.appendLine("\nPersonnes : ${a.persons.joinToString(", ")}\n")
        }
        for ((c, cfg) in listOf("salles neutres", "salles à effet").withIndex()) {
            out.appendLine("## Matrice ($cfg, graines de la recherche)\n")
            out.appendLine("| | " + archetypes.joinToString(" | ") { it.id } + " | moyenne |")
            out.appendLine("|---|" + "---|".repeat(archetypes.size + 1))
            for (i in archetypes.indices) {
                val avg = archetypes.indices.filter { it != i }.map { rates[c][i][it] }.average()
                out.appendLine("| ${archetypes[i].id} | " + archetypes.indices.joinToString(" | ") { j -> if (i == j) "-" else BalanceReport.pct(rates[c][i][j]) } + " | ${BalanceReport.pct(avg)} |")
            }
            out.appendLine()
        }
        File(BalancePool.reportsDir(), "cineclap-deck-search.md").writeText(out.toString())
    }

    /** Écrit `RealBalanceDeckData.kt` : sources, visuels et compositions des decks (les cartes du catalogue de base ne sont pas répétées). */
    private fun writeKotlin(deckFilms: List<List<PoolCard>>, info: Map<Int, Detail>, idOf: (Int) -> String, baseDbIds: Set<Int>) {
        val newIds = deckFilms.flatten().map { it.dbId }.distinct().filter { it !in baseDbIds }
        val text = buildString {
            appendLine("package com.saturne.cut.domain.battle.fixtures")
            appendLine()
            appendLine("import com.saturne.cut.domain.model.CardKind")
            appendLine("import com.saturne.cut.domain.model.CardRarity")
            appendLine()
            appendLine("/**")
            appendLine(" * Cartes et compositions des 5 decks d'équilibrage. FICHIER GÉNÉRÉ par `DeckSearchTest` : ne pas modifier à la main.")
            appendLine(" * Stats : `RealCardStats` (relancer `RealCardStatsGeneratorTest` après chaque génération).")
            appendLine(" */")
            appendLine("internal object RealBalanceDeckData {")
            appendLine("    val sources: List<RealCardSource> = listOf(")
            for (id in newIds) {
                val n = info.getValue(id)
                val kind = if (n.mediaType == 0) "MOVIE" else "SERIES"
                appendLine("        RealCardSource(${kotlinString(idOf(id))}, $id, ${kotlinString(n.title)}, CardKind.$kind, CardRarity.${rarityName(n.rarityId)}),")
            }
            appendLine("    )")
            appendLine()
            appendLine("    val visuals: Map<String, CardVisual> = mapOf(")
            for (id in newIds) {
                val n = info.getValue(id)
                val kind = if (n.mediaType == 0) "MOVIE" else "SERIES"
                appendLine("        ${kotlinString(idOf(id))} to CardVisual(${kotlinString(n.title)}, ${kotlinString(n.image)}, ${n.year}, CardKind.$kind, ${n.tmdbId}),")
            }
            appendLine("    )")
            appendLine()
            appendLine("    /** Id de deck -> ids des films (par coût) puis des personnes (catalogue de base). */")
            appendLine("    val deckCards: Map<String, List<String>> = mapOf(")
            for ((d, a) in archetypes.withIndex()) {
                val ids = deckFilms[d].map { idOf(it.dbId) } + a.persons
                appendLine("        ${kotlinString(a.id)} to listOf(")
                appendLine("            " + ids.joinToString(", ") { kotlinString(it) } + ",")
                appendLine("        ),")
            }
            appendLine("    )")
            appendLine("}")
        }
        File(System.getProperty("user.dir"), "src/main/java/com/saturne/cut/domain/battle/fixtures/RealBalanceDeckData.kt").writeText(text)
    }

    private companion object {
        /** Seules les cartes les plus votées de chaque case sont candidates : des titres que le joueur connaît. */
        const val TOP_VOTED = 60

        /** Chaque deck doit avoir au moins ce nombre de films liés à une de ses personnes (liens de casting actifs). */
        const val MIN_LINKS = 2

        /** Poids de la pénalité par lien manquant, bien au-dessus des écarts de taux de victoire. */
        const val LINK_PENALTY = 1.0
    }
}
