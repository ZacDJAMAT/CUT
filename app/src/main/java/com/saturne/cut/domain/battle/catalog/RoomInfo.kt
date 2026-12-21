package com.saturne.cut.domain.battle.catalog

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
    /** Effet affiché sur la stèle, [SHORT_TEXT_MAX] caractères au plus (le détail reste dans [effectText]). */
    val shortText: String = "",
) {
    companion object {
        const val SHORT_TEXT_MAX = 30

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
                "Art et Essai : +${values.artHousePvBonus} PV aux films et séries communs et rares posés ici.", "🎨", "Communes / Rares : +${values.artHousePvBonus} PV",
            )
            RoomEffect.DRIVE_IN -> RoomInfo(
                effect, "Drive-in", "Drive-in : aucun combat dans cette salle.", "🚗", "Aucun combat",
            )
            RoomEffect.ARMORED -> RoomInfo(
                effect, "Salle Blindée",
                "Salle Blindée : une carte perd au plus ${values.armoredMaxLossPerTurn} PV par tour ici.", "🛡️", "Max −${values.armoredMaxLossPerTurn} PV par carte et tour",
            )
            RoomEffect.OPEN_CASTING -> RoomInfo(
                effect, "Casting Ouvert",
                "Casting Ouvert : les bonus des acteurs et réalisateurs posés ici sont plus forts (multiplicateur +${values.openCastingMultiplierBonus}, ×3 maximum).", "🎭", "+${values.openCastingMultiplierBonus} Multiplicateur personnes",
            )
            RoomEffect.SILENT_FILM -> RoomInfo(
                effect, "Film Muet", "Film Muet : les bonus des acteurs et réalisateurs sont désactivés ici.", "🔇", "Aucun bonus acteurs/réals",
            )
            RoomEffect.BIG_SCREEN -> RoomInfo(
                effect, "Grand Écran", "Grand Écran : les dégâts infligés ici sont multipliés par ${values.bigScreenDamageFactor}.", "💥",
                "Dégâts ×${values.bigScreenDamageFactor}",
            )
            RoomEffect.MIDNIGHT -> RoomInfo(
                effect, "Séance de Minuit", "Séance de Minuit : les combats commencent ici au tour ${values.midnightCombatStartTurn}.", "🌙",
                "Combats à partir du tour ${values.midnightCombatStartTurn}",
            )
            RoomEffect.MATINEE -> RoomInfo(
                effect, "Matinée", "Matinée : les combats commencent ici au tour ${values.matineeCombatStartTurn}.", "🌅",
                "Combats à partir du tour ${values.matineeCombatStartTurn}",
            )
            RoomEffect.MASTERCLASS -> RoomInfo(
                effect, "Masterclass",
                "Masterclass : les réalisateurs donnent +${values.masterclassPvBonus} PV de plus ici (avant multiplicateur).", "🎓",
                "Réalisateurs : +${values.masterclassPvBonus} PV",
            )
            RoomEffect.RED_CARPET -> RoomInfo(
                effect, "Tapis Rouge",
                "Tapis Rouge : les acteurs donnent +${values.redCarpetAtkBonus} ATK de plus ici (avant multiplicateur).", "🌟",
                "Acteurs : +${values.redCarpetAtkBonus} ATK",
            )
            RoomEffect.FESTIVAL -> RoomInfo(
                effect, "Festival", "Festival : le bonus « dernier jour » des personnes s'applique ici dès le tour ${values.festivalFirstTurn}.", "🎉",
                "Bonus dernier jour dès tour ${values.festivalFirstTurn}",
            )
            RoomEffect.RETROSPECTIVE -> RoomInfo(
                effect, "Rétrospective", "Rétrospective : les bonus de saga sont multipliés par ${values.retrospectiveSagaFactor} ici.", "📼",
                "Bonus de saga ×${values.retrospectiveSagaFactor}",
            )
            RoomEffect.MARATHON -> RoomInfo(
                effect, "Marathon",
                "Marathon : à partir de ${values.marathonMinCards} films d'une même saga ici, ils gagnent +${values.marathonAtkBonus} ATK.", "🏃",
                "${values.marathonMinCards} films même saga : +${values.marathonAtkBonus} ATK",
            )
            RoomEffect.EIGHTIES -> RoomInfo(
                effect, "Années 80",
                "Années 80 : les films et séries sortis de ${values.eightiesFirstYear} à ${values.eightiesLastYear} gagnent +${values.eightiesPvBonus} PV et +${values.eightiesAtkBonus} ATK.",
                "🕹️", "Films 80-89 : +${values.eightiesAtkBonus} ATK, +${values.eightiesPvBonus} PV",
            )
            RoomEffect.CLASSIC -> RoomInfo(
                effect, "Séance Classique",
                "Séance Classique : les films sortis avant ${values.classicBeforeYear} gagnent +${values.classicPvBonus} PV.", "🎩",
                "Films avant ${values.classicBeforeYear} : +${values.classicPvBonus} PV",
            )
            RoomEffect.NEW_RELEASES -> RoomInfo(
                effect, "Nouveautés",
                "Nouveautés : les films et séries sortis depuis ${values.newReleasesFirstYear} gagnent +${values.newReleasesAtkBonus} ATK.", "🆕",
                "Sorties dès ${values.newReleasesFirstYear} : +${values.newReleasesAtkBonus} ATK",
            )
            RoomEffect.HOMAGE -> RoomInfo(
                effect, "Hommage",
                "Hommage : les films et séries liés par casting à une de vos personnes ici gagnent +${values.homagePvBonus} PV.", "💐",
                "Liés au casting : +${values.homagePvBonus} PV",
            )
            RoomEffect.VIDEO_STORE -> RoomInfo(
                effect, "Vidéothèque",
                "Vidéothèque : à la révélation, chaque joueur pioche ${cards(values.videoStoreCards)}.", "📀",
                "Révélation : +${cards(values.videoStoreCards, short = true)}",
            )
            RoomEffect.EDITING_ROOM -> RoomInfo(
                effect, "Salle de Montage",
                "Salle de Montage : la première carte que vous posez ici à chaque tour vous fait piocher ${cards(values.editingRoomCards)}.", "✂️",
                "1re pose/tour : +${cards(values.editingRoomCards, short = true)}",
            )
            RoomEffect.RECALL -> RoomInfo(
                effect, "Rappel", "Rappel : quand une de vos cartes flop ici, vous piochez ${cards(values.recallCardsPerFlop)}.", "👏",
                "Votre carte flop : piochez ${values.recallCardsPerFlop}",
            )
            RoomEffect.VIP -> RoomInfo(
                effect, "Carré VIP",
                "Carré VIP : au début de chaque tour, +${values.vipEnergy} énergie si vous avez plus de PV ici que l'adversaire.", "🥂",
                "Plus de PV : +${values.vipEnergy} énergie/tour",
            )
            RoomEffect.POPCORN_BAR -> RoomInfo(
                effect, "Bar à Popcorn",
                "Bar à Popcorn : au début de chaque tour, +${values.popcornEnergy} énergie si vous avez moins de PV ici que l'adversaire, sans être à 0 PV.", "🍿",
                "Moins de PV : +${values.popcornEnergy} énergie/tour",
            )
            RoomEffect.CRITIC -> RoomInfo(
                effect, "Critique Assassine",
                "Critique Assassine : au tour ${values.criticTurn}, avant le combat, la carte au plus de PV de chaque camp perd ${criticShare(values)} de ses PV.", "🖋️",
                "Tour ${values.criticTurn} : plus gros PV ÷${values.criticPvDivisor}",
            )
            RoomEffect.DARK_ROOM -> RoomInfo(
                effect, "Salle Noire",
                "Salle Noire : en combat, toute l'ATK frappe la carte adverse ayant le plus de PV, sans répartition.", "🌑",
                "ATK vise le plus de PV",
            )
            RoomEffect.FLOP_ROOM -> RoomInfo(
                effect, "Salle des Bides",
                "Salle des Bides : à la révélation, chaque camp reçoit ${values.flopRoomTokensPerRoom} jeton Navet dans chaque autre salle.", "🥕",
                "Révélation : navets ailleurs",
            )
            RoomEffect.CONVENTION -> RoomInfo(
                effect, "Convention",
                "Convention : au début du tour ${values.conventionTurn}, vos acteurs et réalisateurs des autres salles viennent ici, tant qu'il reste des sièges.", "🎪",
                "Tour ${values.conventionTurn} : personnages viennent ici",
            )
            RoomEffect.EXCLUSIVE -> RoomInfo(
                effect, "Exclusif",
                "Exclusif : les cartes à ${values.exclusiveMaxForbiddenCost} énergie ne peuvent pas être jouées ici.", "🚫",
                "Cartes à ${values.exclusiveMaxForbiddenCost} énergie interdites",
            )
            RoomEffect.BOX_OFFICE -> RoomInfo(
                effect, "Box-office", "Box-office : la salle revient au camp qui a le plus d'ATK ici, et non de PV.", "💰",
                "Capture à l'ATK, pas aux PV",
            )
            RoomEffect.TICKET_BOOTH -> RoomInfo(
                effect, "Guichet",
                "Guichet : ${cards(values.ticketCardsPerTurn)} par tour et par camp ici ; les films et séries y gagnent +${values.ticketPvBonus} PV.",
                "🎟️", "${values.ticketCardsPerTurn} carte par tour : +${values.ticketPvBonus} PV",
            )
            RoomEffect.PREMIERE -> RoomInfo(
                effect, "Avant-première",
                "Avant-première : les cartes posées ici coûtent ${values.premiereDiscount} énergie de moins${premiereFloor(values)}.",
                "🎬", "Coût −${values.premiereDiscount} énergie",
            )
            RoomEffect.FREE_SCREENING -> RoomInfo(
                effect, "Séance Gratuite",
                "Séance Gratuite : au tour ${values.freeScreeningTurn}, les cartes posées ici ne coûtent pas d'énergie.", "🎁",
                "Tour ${values.freeScreeningTurn} : cartes gratuites",
            )
            RoomEffect.INTIMATE -> RoomInfo(
                effect, "Salle Intimiste",
                "Salle Intimiste : ${values.intimateSeats} sièges par camp ; les films et séries y gagnent +${values.intimateAtkBonus} ATK.",
                "🕯️", "${values.intimateSeats} sièges, +${values.intimateAtkBonus} ATK",
            )
            RoomEffect.LOBBY -> RoomInfo(
                effect, "Loge", "Loge : un siège de plus au centre, réservé à un acteur ou un réalisateur.", "🛋️",
                "+${values.lobbyExtraSeats} siège acteur/réal",
            )
            RoomEffect.INTERMISSION -> RoomInfo(
                effect, "Entracte", "Entracte : au début de chaque tour, les cartes flop sont retirées d'ici et libèrent leur siège.", "🍿",
                "Chaque tour : flops retirés",
            )
            RoomEffect.REMAKE -> RoomInfo(
                effect, "Remake",
                "Remake : au début du tour ${values.remakeTurn}, la plus ancienne carte flop de chaque camp revient ici avec " +
                    "${if (values.remakePvDivisor == 2) "la moitié" else "1/${values.remakePvDivisor}"} de ses PV de base.",
                "🔁", "Tour ${values.remakeTurn} : flop revit avec PV ÷${values.remakePvDivisor}",
            )
            RoomEffect.UNDERSTUDY -> RoomInfo(
                effect, "Doublure", "Doublure : vous pouvez poser une carte sur un de vos sièges flop ici ; elle le remplace.", "🎭",
                "Posez sur vos flops",
            )
            RoomEffect.REBOOT -> RoomInfo(
                effect, "Reboot",
                "Reboot : à la révélation, chaque joueur remet sa main dans son deck, le mélange et repioche autant de cartes.", "🔄",
                "Révélation : nouvelle main",
            )
            RoomEffect.SCRIPT_LEAK -> RoomInfo(
                effect, "Fuite de Scénario",
                "Fuite de Scénario : dès la révélation, chaque joueur voit la main de l'adversaire jusqu'à la fin de la partie.", "👁️",
                "Révélation : mains visibles",
            )
            RoomEffect.PIRACY -> RoomInfo(
                effect, "Piratage",
                "Piratage : à la révélation, chaque joueur reçoit la carte la plus chère de la main de l'adversaire.", "🏴‍☠️",
                "Révélation : échange + chères",
            )
            RoomEffect.RUSHES -> RoomInfo(
                effect, "Rushes",
                "Rushes : à la révélation, regardez les ${values.rushesCards} prochaines cartes de votre pioche et choisissez-en une.",
                "📽️", "Révélation : 1 carte sur ${values.rushesCards}",
            )
            RoomEffect.TRAVELING_CINEMA -> RoomInfo(
                effect, "Cinéma Ambulant",
                "Cinéma Ambulant : au tour ${values.travelingTurn}, vous pouvez déplacer vos cartes d'ici vers une autre salle qui a un siège libre.",
                "🚚", "Tour ${values.travelingTurn} : cartes déplaçables",
            )
        }

        private fun premiereFloor(values: RoomValues) =
            if (values.premiereMinCost > 0) " (minimum ${values.premiereMinCost})" else ""

        private fun cards(count: Int, short: Boolean = false) = when {
            count > 1 -> "$count cartes"
            short -> "1 carte"
            else -> "une carte"
        }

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
