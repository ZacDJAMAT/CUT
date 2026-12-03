package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomValues
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Effet d'une salle sur une carte posée ici : libellé court et sens (bonus ou malus). */
data class CardBonus(val label: String, val positive: Boolean)

/**
 * Présentation d'une salle pour un joueur novice : nom de cinéma, effet en une phrase, repère visuel.
 * CineClap/02-regles/salles.md. Les chiffres du texte viennent de [RoomValues] ([PROVISOIRE]) pour ne pas diverger du moteur.
 */
data class RoomInfo(
    val effect: RoomEffect,
    /** Nom d'affichage de la salle. */
    val cinemaName: String,
    /** Effet court en français, à afficher tel quel. */
    val effectText: String,
    /** Émoji de repère rapide. */
    val emoji: String,
    /** Effet en 2 ou 3 mots pour la tuile de salle (le détail reste dans [effectText]). */
    val shortText: String = "",
) {
    companion object {
        /** Effets de salle implémentés, dans l'ordre d'affichage (NEUTRAL en dernier : salle sans effet). */
        val IMPLEMENTED: List<RoomEffect> = listOf(
            RoomEffect.IMAX, RoomEffect.ART_HOUSE, RoomEffect.DRIVE_IN, RoomEffect.ARMORED,
            RoomEffect.OPEN_CASTING, RoomEffect.SILENT_FILM,
            RoomEffect.BIG_SCREEN, RoomEffect.MIDNIGHT, RoomEffect.MATINEE,
            RoomEffect.MASTERCLASS, RoomEffect.RED_CARPET, RoomEffect.FESTIVAL,
            RoomEffect.RETROSPECTIVE, RoomEffect.MARATHON, RoomEffect.EIGHTIES,
            RoomEffect.CLASSIC, RoomEffect.NEW_RELEASES, RoomEffect.HOMAGE,
            RoomEffect.VIDEO_STORE, RoomEffect.EDITING_ROOM, RoomEffect.RECALL,
            RoomEffect.VIP, RoomEffect.POPCORN_BAR, RoomEffect.CRITIC,
            RoomEffect.DARK_ROOM, RoomEffect.FLOP_ROOM, RoomEffect.CONVENTION,
            RoomEffect.EXCLUSIVE, RoomEffect.BOX_OFFICE, RoomEffect.TICKET_BOOTH, RoomEffect.PREMIERE,
            RoomEffect.FREE_SCREENING, RoomEffect.INTIMATE, RoomEffect.LOBBY,
            RoomEffect.INTERMISSION, RoomEffect.REMAKE, RoomEffect.UNDERSTUDY,
            RoomEffect.REBOOT, RoomEffect.SCRIPT_LEAK,
            RoomEffect.PIRACY, RoomEffect.RUSHES,
            RoomEffect.TRAVELING_CINEMA,
            RoomEffect.NEUTRAL,
        )

        fun of(effect: RoomEffect, values: RoomValues = RoomValues()): RoomInfo = when (effect) {
            RoomEffect.NEUTRAL -> RoomInfo(effect, "Salle standard", "Aucun effet particulier.", "🎞️", "Aucun effet")
            RoomEffect.IMAX -> RoomInfo(
                effect, "IMAX", "IMAX : +${values.imaxAtkBonus} ATK à tous les films et séries posés ici.", "🎥", "+${values.imaxAtkBonus} ATK",
            )
            RoomEffect.ART_HOUSE -> RoomInfo(
                effect, "Art et Essai",
                "Art et Essai : +${values.artHousePvBonus} PV aux films et séries communs et rares posés ici.", "🎨", "+${values.artHousePvBonus} PV",
            )
            RoomEffect.DRIVE_IN -> RoomInfo(
                effect, "Drive-in", "Drive-in : aucun combat dans cette salle.", "🚗", "Pas de combat",
            )
            RoomEffect.ARMORED -> RoomInfo(
                effect, "Salle Blindée",
                "Salle Blindée : une carte perd au plus ${values.armoredMaxLossPerTurn} PV par tour ici.", "🛡️", "Max −${values.armoredMaxLossPerTurn} PV/tour",
            )
            RoomEffect.OPEN_CASTING -> RoomInfo(
                effect, "Casting Ouvert",
                "Casting Ouvert : les bonus des acteurs et réalisateurs posés ici sont plus forts (multiplicateur +${values.openCastingMultiplierBonus}, ×3 maximum).", "🎭", "Bonus personnes +${values.openCastingMultiplierBonus}",
            )
            RoomEffect.SILENT_FILM -> RoomInfo(
                effect, "Film Muet", "Film Muet : les bonus des acteurs et réalisateurs sont désactivés ici.", "🔇", "Bonus personnes coupés",
            )
            RoomEffect.BIG_SCREEN -> RoomInfo(
                effect, "Grand Écran", "Grand Écran : les dégâts infligés ici sont multipliés par ${values.bigScreenDamageFactor}.", "💥",
                "Dégâts ×${values.bigScreenDamageFactor}",
            )
            RoomEffect.MIDNIGHT -> RoomInfo(
                effect, "Séance de Minuit", "Séance de Minuit : les combats commencent ici au tour ${values.midnightCombatStartTurn}.", "🌙",
                "Combat dès T${values.midnightCombatStartTurn}",
            )
            RoomEffect.MATINEE -> RoomInfo(
                effect, "Matinée", "Matinée : les combats commencent ici au tour ${values.matineeCombatStartTurn}.", "🌅",
                "Combat dès T${values.matineeCombatStartTurn}",
            )
            RoomEffect.MASTERCLASS -> RoomInfo(
                effect, "Masterclass",
                "Masterclass : les réalisateurs donnent +${values.masterclassPvBonus} PV de plus ici (avant multiplicateur).", "🎓",
                "Réalisateurs +${values.masterclassPvBonus} PV",
            )
            RoomEffect.RED_CARPET -> RoomInfo(
                effect, "Tapis Rouge",
                "Tapis Rouge : les acteurs donnent +${values.redCarpetAtkBonus} ATK de plus ici (avant multiplicateur).", "🌟",
                "Acteurs +${values.redCarpetAtkBonus} ATK",
            )
            RoomEffect.FESTIVAL -> RoomInfo(
                effect, "Festival", "Festival : le bonus « dernier jour » des personnes s'applique ici dès le tour ${values.festivalFirstTurn}.", "🎉",
                "Dernier jour dès T${values.festivalFirstTurn}",
            )
            RoomEffect.RETROSPECTIVE -> RoomInfo(
                effect, "Rétrospective", "Rétrospective : les bonus de saga sont multipliés par ${values.retrospectiveSagaFactor} ici.", "📼",
                "Saga ×${values.retrospectiveSagaFactor}",
            )
            RoomEffect.MARATHON -> RoomInfo(
                effect, "Marathon",
                "Marathon : à partir de ${values.marathonMinCards} films d'une même saga ici, ils gagnent +${values.marathonAtkBonus} ATK.", "🏃",
                "Saga +${values.marathonAtkBonus} ATK",
            )
            RoomEffect.EIGHTIES -> RoomInfo(
                effect, "Années 80",
                "Années 80 : les films et séries sortis de ${values.eightiesFirstYear} à ${values.eightiesLastYear} gagnent +${values.eightiesPvBonus} PV et +${values.eightiesAtkBonus} ATK.",
                "🕹️", "80s +${values.eightiesAtkBonus}/+${values.eightiesPvBonus}",
            )
            RoomEffect.CLASSIC -> RoomInfo(
                effect, "Séance Classique",
                "Séance Classique : les films sortis avant ${values.classicBeforeYear} gagnent +${values.classicPvBonus} PV.", "🎩",
                "Classiques +${values.classicPvBonus} PV",
            )
            RoomEffect.NEW_RELEASES -> RoomInfo(
                effect, "Nouveautés",
                "Nouveautés : les films et séries sortis depuis ${values.newReleasesFirstYear} gagnent +${values.newReleasesAtkBonus} ATK.", "🆕",
                "Récents +${values.newReleasesAtkBonus} ATK",
            )
            RoomEffect.HOMAGE -> RoomInfo(
                effect, "Hommage",
                "Hommage : les films et séries liés par casting à une de vos personnes ici gagnent +${values.homagePvBonus} PV.", "💐",
                "Casting +${values.homagePvBonus} PV",
            )
            RoomEffect.VIDEO_STORE -> RoomInfo(
                effect, "Vidéothèque",
                "Vidéothèque : à la révélation, chaque joueur pioche ${cards(values.videoStoreCards)}.", "📀",
                "Pioche à l'ouverture",
            )
            RoomEffect.EDITING_ROOM -> RoomInfo(
                effect, "Salle de Montage",
                "Salle de Montage : la première carte que vous posez ici à chaque tour vous fait piocher ${cards(values.editingRoomCards)}.", "✂️",
                "Poser fait piocher",
            )
            RoomEffect.RECALL -> RoomInfo(
                effect, "Rappel", "Rappel : quand une de vos cartes flop ici, vous piochez ${cards(values.recallCardsPerFlop)}.", "👏",
                "Flop = pioche",
            )
            RoomEffect.VIP -> RoomInfo(
                effect, "Carré VIP",
                "Carré VIP : au début de chaque tour, +${values.vipEnergy} énergie si vous avez plus de PV ici que l'adversaire.", "🥂",
                "Mener +${values.vipEnergy} énergie",
            )
            RoomEffect.POPCORN_BAR -> RoomInfo(
                effect, "Bar à Popcorn",
                "Bar à Popcorn : au début de chaque tour, +${values.popcornEnergy} énergie si vous avez moins de PV ici que l'adversaire.", "🍿",
                "Mené +${values.popcornEnergy} énergie",
            )
            RoomEffect.CRITIC -> RoomInfo(
                effect, "Critique Assassine",
                "Critique Assassine : au tour ${values.criticTurn}, avant le combat, la carte au plus de PV de chaque camp perd ${criticShare(values)} de ses PV.", "🖋️",
                "T${values.criticTurn} : PV ÷${values.criticPvDivisor}",
            )
            RoomEffect.DARK_ROOM -> RoomInfo(
                effect, "Salle Noire",
                "Salle Noire : en combat, toute l'ATK frappe la carte adverse ayant le plus de PV, sans répartition.", "🌑",
                "Une seule cible",
            )
            RoomEffect.FLOP_ROOM -> RoomInfo(
                effect, "Salle des Bides",
                "Salle des Bides : à la révélation, chaque camp reçoit ${values.flopRoomTokensPerRoom} jeton Navet dans chaque autre salle.", "🥕",
                "Navets ailleurs",
            )
            RoomEffect.CONVENTION -> RoomInfo(
                effect, "Convention",
                "Convention : à la révélation, vos acteurs et réalisateurs des autres salles viennent ici, tant qu'il reste des sièges.", "🎪",
                "Personnes réunies",
            )
            RoomEffect.EXCLUSIVE -> RoomInfo(
                effect, "Exclusif",
                "Exclusif : les cartes à ${values.exclusiveMaxForbiddenCost} énergie ne peuvent pas être jouées ici.", "🚫",
                "Pas de coût ${values.exclusiveMaxForbiddenCost}",
            )
            RoomEffect.BOX_OFFICE -> RoomInfo(
                effect, "Box-office", "Box-office : la salle revient au camp qui a le plus d'ATK ici, et non de PV.", "💰",
                "Capture à l'ATK",
            )
            RoomEffect.TICKET_BOOTH -> RoomInfo(
                effect, "Guichet",
                "Guichet : ${cards(values.ticketCardsPerTurn)} par tour et par camp ici ; les films et séries y gagnent +${values.ticketPvBonus} PV.",
                "🎟️", "${values.ticketCardsPerTurn} par tour, +${values.ticketPvBonus} PV",
            )
            RoomEffect.PREMIERE -> RoomInfo(
                effect, "Avant-première",
                "Avant-première : les cartes posées ici coûtent ${values.premiereDiscount} énergie de moins (minimum ${values.premiereMinCost}).",
                "🎬", "Coût −${values.premiereDiscount}",
            )
            RoomEffect.FREE_SCREENING -> RoomInfo(
                effect, "Séance Gratuite",
                "Séance Gratuite : au tour ${values.freeScreeningTurn}, les cartes posées ici ne coûtent pas d'énergie.", "🎁",
                "T${values.freeScreeningTurn} gratuit",
            )
            RoomEffect.INTIMATE -> RoomInfo(
                effect, "Salle Intimiste",
                "Salle Intimiste : ${values.intimateSeats} sièges par camp ; les films et séries y gagnent +${values.intimateAtkBonus} ATK.",
                "🕯️", "${values.intimateSeats} sièges, +${values.intimateAtkBonus} ATK",
            )
            RoomEffect.LOBBY -> RoomInfo(
                effect, "Loge", "Loge : un siège de plus au centre, réservé à un acteur ou un réalisateur.", "🛋️",
                "+${values.lobbyExtraSeats} siège casting",
            )
            RoomEffect.INTERMISSION -> RoomInfo(
                effect, "Entracte", "Entracte : au début de chaque tour, les cartes flop sont retirées d'ici et libèrent leur siège.", "🍿",
                "Flops retirés",
            )
            RoomEffect.REMAKE -> RoomInfo(
                effect, "Remake",
                "Remake : au début du tour ${values.remakeTurn}, la plus ancienne carte flop de chaque camp revient ici avec " +
                    "${if (values.remakePvDivisor == 2) "la moitié" else "1/${values.remakePvDivisor}"} de ses PV de base.",
                "🔁", "Retour tour ${values.remakeTurn}",
            )
            RoomEffect.UNDERSTUDY -> RoomInfo(
                effect, "Doublure", "Doublure : vous pouvez poser une carte sur un de vos sièges flop ici ; elle le remplace.", "🎭",
                "Sur un flop",
            )
            RoomEffect.REBOOT -> RoomInfo(
                effect, "Reboot",
                "Reboot : à la révélation, chaque joueur remet sa main dans son deck, le mélange et repioche autant de cartes.", "🔄",
                "Main repiochée",
            )
            RoomEffect.SCRIPT_LEAK -> RoomInfo(
                effect, "Fuite de Scénario",
                "Fuite de Scénario : dès la révélation, chaque joueur voit la main de l'adversaire jusqu'à la fin de la partie.", "👁️",
                "Mains visibles",
            )
            RoomEffect.PIRACY -> RoomInfo(
                effect, "Piratage",
                "Piratage : à la révélation, chaque joueur reçoit la carte la plus chère de la main de l'adversaire.", "🏴‍☠️",
                "Cartes échangées",
            )
            RoomEffect.RUSHES -> RoomInfo(
                effect, "Rushes",
                "Rushes : à la révélation, regardez les ${values.rushesCards} prochaines cartes de votre pioche et choisissez-en une.",
                "📽️", "1 carte au choix",
            )
            RoomEffect.TRAVELING_CINEMA -> RoomInfo(
                effect, "Cinéma Ambulant",
                "Cinéma Ambulant : au tour ${values.travelingTurn}, vous pouvez déplacer vos cartes d'ici vers une autre salle qui a un siège libre.",
                "🚚", "En route",
            )
        }

        private fun cards(count: Int) = if (count == 1) "une carte" else "$count cartes"

        private fun criticShare(values: RoomValues) = if (values.criticPvDivisor == 2) "la moitié" else "1/${values.criticPvDivisor}"

        /** Tour où la salle d'index [roomIndex] (0, 1, 2) est révélée : 1, 2, 3 avec la configuration par défaut. */
        fun revealTurn(roomIndex: Int, config: BattleConfig = BattleConfig()): Int = config.roomRevealTurns[roomIndex]

        /** Ce que l'effet [effect] fait à la carte [def] si elle est posée dans la salle, ou null si l'effet ne la touche pas. */
        fun cardBonus(effect: RoomEffect, def: CardDef, values: RoomValues): CardBonus? = when {
            effect == RoomEffect.IMAX && def is FilmDef -> CardBonus("+${values.imaxAtkBonus} ATK", positive = true)
            effect == RoomEffect.ART_HOUSE && def is FilmDef && def.rarity <= CardRarity.RARE ->
                CardBonus("+${values.artHousePvBonus} PV", positive = true)
            effect == RoomEffect.OPEN_CASTING && def is PersonDef ->
                CardBonus("Multiplicateur +${values.openCastingMultiplierBonus}", positive = true)
            effect == RoomEffect.SILENT_FILM && def is PersonDef -> CardBonus("Bonus coupé", positive = false)
            effect == RoomEffect.MASTERCLASS && def is PersonDef && def.kind == CardKind.DIRECTOR ->
                CardBonus("Bonus +${values.masterclassPvBonus} PV", positive = true)
            effect == RoomEffect.RED_CARPET && def is PersonDef && def.kind == CardKind.ACTOR ->
                CardBonus("Bonus +${values.redCarpetAtkBonus} ATK", positive = true)
            effect == RoomEffect.EIGHTIES && def is FilmDef &&
                def.releaseYear?.let { it in values.eightiesFirstYear..values.eightiesLastYear } == true ->
                CardBonus("+${values.eightiesAtkBonus} ATK, +${values.eightiesPvBonus} PV", positive = true)
            effect == RoomEffect.CLASSIC && def is FilmDef && def.kind == CardKind.MOVIE &&
                def.releaseYear?.let { it < values.classicBeforeYear } == true ->
                CardBonus("+${values.classicPvBonus} PV", positive = true)
            effect == RoomEffect.NEW_RELEASES && def is FilmDef && def.releaseYear?.let { it >= values.newReleasesFirstYear } == true ->
                CardBonus("+${values.newReleasesAtkBonus} ATK", positive = true)
            effect == RoomEffect.EXCLUSIVE && def.cost <= values.exclusiveMaxForbiddenCost -> CardBonus("Interdite", positive = false)
            effect == RoomEffect.TICKET_BOOTH && def is FilmDef -> CardBonus("+${values.ticketPvBonus} PV", positive = true)
            effect == RoomEffect.PREMIERE && def.cost > values.premiereMinCost -> CardBonus("Coût −${values.premiereDiscount}", positive = true)
            effect == RoomEffect.INTIMATE && def is FilmDef -> CardBonus("+${values.intimateAtkBonus} ATK", positive = true)
            else -> null
        }
    }
}
