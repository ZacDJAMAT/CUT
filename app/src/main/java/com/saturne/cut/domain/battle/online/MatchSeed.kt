package com.saturne.cut.domain.battle.online

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Graine d'un match tirée à deux, pour qu'aucun joueur ne la choisisse seul : l'hôte publie à la création l'engagement
 * [commit] de son secret, l'invité apporte le sien en rejoignant, puis l'hôte révèle son secret. Chacun vérifie
 * l'engagement ([verify]) et calcule la même graine ([combine]).
 */
object MatchSeed {
    /** Octets d'aléa d'un secret (128 bits). */
    private const val SECRET_BYTES = 16
    private const val SECRET_HEX_LENGTH = SECRET_BYTES * 2
    private const val HEX_DIGITS = "0123456789abcdef"
    /** Sépare les champs hachés : un code et un secret ne peuvent pas se confondre avec un autre découpage. */
    private const val SEPARATOR = ":"

    /** Un secret neuf, en hexadécimal minuscule. */
    fun newSecret(random: SecureRandom = SecureRandom()): String = hex(ByteArray(SECRET_BYTES).also(random::nextBytes))

    /** Vrai si [secret] a la forme d'un secret (évite de hacher n'importe quoi venu du réseau). */
    fun isWellFormed(secret: String): Boolean = secret.length == SECRET_HEX_LENGTH && secret.all { it in HEX_DIGITS }

    /** Engagement de l'hôte : SHA-256 (hexadécimal) du code du match et de son secret. */
    fun commit(matchCode: String, hostSecret: String): String = hex(sha256(matchCode + SEPARATOR + hostSecret))

    /** Vrai si [hostSecret] révélé correspond à l'engagement [seedHash] publié à la création. */
    fun verify(matchCode: String, hostSecret: String, seedHash: String): Boolean =
        isWellFormed(hostSecret) && MessageDigest.isEqual(commit(matchCode, hostSecret).toByteArray(), seedHash.toByteArray())

    /** Graine de la partie : les 8 premiers octets du SHA-256 du code et des deux secrets (hôte puis invité). */
    fun combine(matchCode: String, hostSecret: String, guestSecret: String): Long {
        val digest = sha256(matchCode + SEPARATOR + hostSecret + SEPARATOR + guestSecret)
        var seed = 0L
        for (i in 0 until Long.SIZE_BYTES) seed = (seed shl Byte.SIZE_BITS) or (digest[i].toLong() and 0xff)
        return seed
    }

    private fun sha256(text: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))

    private fun hex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            val v = b.toInt() and 0xff
            append(HEX_DIGITS[v ushr 4])
            append(HEX_DIGITS[v and 0x0f])
        }
    }
}
