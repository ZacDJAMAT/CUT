package com.saturne.cut.ui.screens.tutorial

/** Part de la hauteur utile que le dictaphone peut prendre quand il ne cache aucun trou : la consigne tient sans défiler. */
const val DICTAPHONE_LARGE_FRACTION = 0.55f

/** Part de la hauteur utile qu'il peut prendre quand il cacherait un trou : au-delà, son texte défile. */
const val DICTAPHONE_COMPACT_FRACTION = 0.42f

/** Rectangle en dp, dans le repère de l'écran du tutoriel (coin haut gauche à 0, 0). */
data class HoleRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val isEmpty: Boolean get() = right <= left || bottom <= top
    val area: Float get() = if (isEmpty) 0f else width * height

    fun inflate(by: Float) = HoleRect(left - by, top - by, right + by, bottom + by)

    /** Partie commune ; vide (voir [isEmpty]) s'il n'y en a pas. */
    fun intersect(other: HoleRect) =
        HoleRect(maxOf(left, other.left), maxOf(top, other.top), minOf(right, other.right), minOf(bottom, other.bottom))
}

/**
 * Géométrie pure du calque : le complément des trous (zones qui bloquent les touchers) et le côté où poser le dictaphone.
 * Aucun accès à Compose : testée par HoleGeometryTest.
 */
object HoleGeometry {

    /** Trous ramenés à l'écran, sans les vides. */
    fun clip(screen: HoleRect, holes: List<HoleRect>): List<HoleRect> = holes.map { it.intersect(screen) }.filterNot { it.isEmpty }

    /**
     * Rectangles disjoints qui couvrent [screen] moins l'union des [holes] (qui peuvent se chevaucher). Bandes horizontales
     * entre les bords des trous, puis fusion des morceaux de même largeur qui se suivent : peu de rectangles à poser.
     */
    fun blockers(screen: HoleRect, holes: List<HoleRect>): List<HoleRect> {
        if (screen.isEmpty) return emptyList()
        val inside = clip(screen, holes)
        val edges = (inside.flatMap { listOf(it.top, it.bottom) } + screen.top + screen.bottom).distinct().sorted()
        val pieces = ArrayList<HoleRect>()
        for (i in 0 until edges.size - 1) {
            val top = edges[i]
            val bottom = edges[i + 1]
            val covering = inside.filter { it.top <= top && it.bottom >= bottom }.sortedBy { it.left }
            var x = screen.left
            for (hole in covering) {
                if (hole.left > x) pieces += HoleRect(x, top, hole.left, bottom)
                x = maxOf(x, hole.right)
            }
            if (x < screen.right) pieces += HoleRect(x, top, screen.right, bottom)
        }
        return mergeVertically(pieces)
    }

    private fun mergeVertically(pieces: List<HoleRect>): List<HoleRect> {
        val merged = ArrayList<HoleRect>()
        for (piece in pieces) {
            val index = merged.indexOfFirst { it.left == piece.left && it.right == piece.right && it.bottom == piece.top }
            if (index >= 0) merged[index] = merged[index].copy(bottom = piece.bottom) else merged += piece
        }
        return merged
    }

    /** Surface des trous recouverte par [band] (les chevauchements entre trous comptent deux fois : simple critère de choix). */
    fun overlap(band: HoleRect, holes: List<HoleRect>): Float = holes.sumOf { it.intersect(band).area.toDouble() }.toFloat()

    /**
     * Le dictaphone va en haut quand il y cache moins des trous qu'en bas ; à égalité, en bas (sa place habituelle).
     * [height] : hauteur estimée du dictaphone ; [topInset] et [bottomInset] : barres système. [bottomMatters] : le bas des
     * trous compte plus que le haut (une salle commentée côté joueur, en bas) ; s'il cache les trous des deux côtés, le
     * dictaphone va alors en haut, même s'il y en cache davantage.
     */
    fun dictaphoneOnTop(
        screen: HoleRect,
        holes: List<HoleRect>,
        height: Float,
        topInset: Float,
        bottomInset: Float,
        bottomMatters: Boolean = false,
    ): Boolean {
        val top = overlap(HoleRect(screen.left, screen.top + topInset, screen.right, screen.top + topInset + height), holes)
        val bottom = overlap(HoleRect(screen.left, screen.bottom - bottomInset - height, screen.right, screen.bottom - bottomInset), holes)
        if (bottomMatters && top > 0f && bottom > 0f) return true
        return top < bottom
    }

    /**
     * Part de la hauteur utile ([screen] moins les barres) que le dictaphone peut prendre de son côté ([onTop]) : grande si
     * cette bande ne touche aucun trou, réduite sinon (la cible reste visible, la réplique défile).
     */
    fun dictaphoneMaxFraction(screen: HoleRect, holes: List<HoleRect>, onTop: Boolean, topInset: Float, bottomInset: Float): Float {
        val height = (screen.height - topInset - bottomInset) * DICTAPHONE_LARGE_FRACTION
        val band = if (onTop) {
            HoleRect(screen.left, screen.top + topInset, screen.right, screen.top + topInset + height)
        } else {
            HoleRect(screen.left, screen.bottom - bottomInset - height, screen.right, screen.bottom - bottomInset)
        }
        return if (overlap(band, holes) > 0f) DICTAPHONE_COMPACT_FRACTION else DICTAPHONE_LARGE_FRACTION
    }
}
