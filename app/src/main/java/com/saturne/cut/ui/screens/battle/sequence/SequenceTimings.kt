package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.ui.components.battle.effects.INTERMISSION_MILLIS
import com.saturne.cut.ui.components.battle.effects.REMAKE_MILLIS
import com.saturne.cut.ui.components.battle.effects.UNDERSTUDY_MILLIS

/* Durées d'affichage des images du déroulé d'un tour (voir [CombatSequenceBuilder]). */
/** Durées d'affichage de chaque étape, à ajuster au ressenti. */
const val REVEAL_MILLIS = 1200L
/** Révélation d'une mythique : le temps de l'embrasement (flash, ondes de choc, braises). */
const val REVEAL_MYTHIC_MILLIS = 2200L
/** Révélation d'une légendaire : le sacre, plus bref que l'embrasement d'une mythique. */
const val REVEAL_LEGENDARY_MILLIS = 1600L
/** Effets d'une capacité sur le plateau, après la présentation de sa carte. */
const val ABILITY_EFFECT_MILLIS = 1600L
/** Effets d'une capacité qui a son animation sur mesure (voir [sceneOf]) : le temps de la voir en entier. */
const val ABILITY_SCENE_MILLIS = 2600L
/** Temps figé : la pluie de code, puis l'onde qui fige la salle, puis la légende. */
const val FREEZE_SCENE_MILLIS = 4600L
/** Porte fermée : les chaînes se croisent et le cadenas claque, dans une ambiance noir et blanc. */
const val CHAINS_SCENE_MILLIS = 3400L
/** Pioche par capacité : un temps d'arrivée par carte, pour voir chacune entrer dans la main. */
const val DRAW_BASE_MILLIS = 900L
const val DRAW_PER_CARD_MILLIS = 130L
const val ROOM_INTRO_MILLIS = 1200L
const val ATTACK_MILLIS = 2000L
const val FLOP_MILLIS = 1200L
const val ROOM_EFFECT_MILLIS = 1600L
/** Reboot : retour de la main dans la pioche, un temps par carte (le décalage entre deux départs vient de la main). */
const val RETURN_BASE_MILLIS = 600L
const val RETURN_PER_CARD_MILLIS = 90L
/** Entracte : le rideau, puis un temps pour voir les cartes à leur nouvelle place. */
const val INTERMISSION_FRAME_MILLIS = INTERMISSION_MILLIS + 300L
/** Remake : le faisceau, le clap et le retour, puis un temps pour lire la carte revenue. */
const val REMAKE_FRAME_MILLIS = REMAKE_MILLIS + 400L
/** Doublure : l'affiche arrachée et l'arrivée de la remplaçante, puis un temps pour la lire. */
const val UNDERSTUDY_FRAME_MILLIS = UNDERSTUDY_MILLIS + 300L
