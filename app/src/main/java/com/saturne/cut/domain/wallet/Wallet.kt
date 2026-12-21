package com.saturne.cut.domain.wallet

/**
 * Les deux monnaies du jeu.
 * - [BILLET] : monnaie courante, mise des parties en ligne ;
 * - [STATUETTE] : monnaie rare, gagnée par objectifs et paliers.
 */
enum class Currency { BILLET, STATUETTE }

/** Bornes communes à tous les stockages (le même plafond est dans `firestore.rules`). */
object WalletRules {
    /** Solde maximal d'une monnaie : le stockage ne dépasse jamais ce plafond. */
    const val MAX_BALANCE = 999_999

    /** Solde saisi à la main : un entier entre 0 et [MAX_BALANCE] (espaces autour ignorés), sinon null. */
    fun parseBalance(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 0..MAX_BALANCE }
}

/**
 * Portefeuille d'un compte : soldes positifs ou nuls, au plus [WalletRules.MAX_BALANCE].
 * Immuable : toute opération renvoie un nouveau portefeuille.
 */
data class Wallet(val billets: Int = 0, val statuettes: Int = 0) {

    operator fun get(currency: Currency): Int = when (currency) {
        Currency.BILLET -> billets
        Currency.STATUETTE -> statuettes
    }

    /** Solde de [currency] ramené à [newBalance], borné entre 0 et [WalletRules.MAX_BALANCE]. */
    fun with(currency: Currency, newBalance: Int): Wallet {
        val bounded = newBalance.coerceIn(0, WalletRules.MAX_BALANCE)
        return when (currency) {
            Currency.BILLET -> copy(billets = bounded)
            Currency.STATUETTE -> copy(statuettes = bounded)
        }
    }

    /** Vrai si le solde de [currency] couvre [amount]. */
    fun canAfford(currency: Currency, amount: Int): Boolean = this[currency] >= amount

    companion object {
        val EMPTY = Wallet()
    }
}

/** Opération refusée : le portefeuille courant n'est plus celui de [expectedOwner] (connexion, déconnexion). */
class WalletOwnerChangedException(val expectedOwner: String) :
    Exception("Le portefeuille n'appartient plus à $expectedOwner")

/** Dépense refusée : il manque [missing] unités de [currency]. */
class InsufficientFundsException(val currency: Currency, val missing: Int) :
    Exception("Solde insuffisant en $currency : il manque $missing")
