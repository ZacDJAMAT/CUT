package com.saturne.cut.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.domain.wallet.WalletRules
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetDialog
import com.saturne.cut.ui.components.sheet.SheetTextField
import java.text.NumberFormat
import java.util.Locale

/**
 * Fenêtre où un administrateur inscrit son solde : deux champs pré-remplis avec [current]. « Valider » n'agit que si les deux
 * saisies sont des entiers dans les bornes du portefeuille ; sinon le champ fautif passe en erreur.
 */
@Composable
fun WalletEditDialog(current: Wallet, onSave: (billets: Int, statuettes: Int) -> Unit, onDismiss: () -> Unit) {
    var billets by remember { mutableStateOf(current.billets.toString()) }
    var statuettes by remember { mutableStateOf(current.statuettes.toString()) }
    val billetsValue = WalletRules.parseBalance(billets)
    val statuettesValue = WalletRules.parseBalance(statuettes)
    var confirmTried by remember { mutableStateOf(false) }
    val maxText = remember { NumberFormat.getIntegerInstance(Locale.FRANCE).format(WalletRules.MAX_BALANCE) }
    SheetDialog(
        title = stringResource(R.string.wallet_edit_title),
        confirmLabel = stringResource(R.string.wallet_edit_save),
        onConfirm = {
            if (billetsValue != null && statuettesValue != null) onSave(billetsValue, statuettesValue) else confirmTried = true
        },
        onDismiss = onDismiss,
        busy = false,
    ) {
        SheetTextField(
            billets, { billets = it }, stringResource(R.string.wallet_edit_billets),
            keyboardType = KeyboardType.Number, isError = confirmTried && billetsValue == null,
        )
        SheetTextField(
            statuettes, { statuettes = it }, stringResource(R.string.wallet_edit_statuettes),
            keyboardType = KeyboardType.Number, imeAction = ImeAction.Done, isError = confirmTried && statuettesValue == null,
        )
        SheetBody(stringResource(R.string.wallet_edit_hint, maxText), fontSize = 13.sp)
    }
}
