package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetTitle

private val ACTION_SPACING = 8.dp

/**
 * Gestion du compte : rôles (administrateurs), outils de test (testeurs et administrateurs) et déconnexion.
 * @param canOpenTestTools bouton provisoire vers le simulateur, en attendant la rubrique Administration
 * @param canRefillPacks bouton qui remet le stock de packs au maximum (testeurs et administrateurs)
 * @param busy une opération est en cours : les actions sont figées et la déconnexion montre l'attente
 * @param notice confirmation ou erreur de la dernière action
 */
@Composable
fun AccountActionsSection(
    canManageRoles: Boolean,
    canOpenTestTools: Boolean,
    canRefillPacks: Boolean,
    busy: Boolean,
    notice: String?,
    onManageRoles: () -> Unit,
    onOpenTestTools: () -> Unit,
    onRefillPacks: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ACTION_SPACING),
    ) {
        SheetTitle("Compte", SheetColors.Accent)
        if (canManageRoles) SheetPrimaryButton("Gérer les rôles", onManageRoles, enabled = !busy)
        if (canOpenTestTools) SheetPrimaryButton(stringResource(R.string.profile_test_tools), onOpenTestTools, enabled = !busy)
        if (canRefillPacks) SheetPrimaryButton(stringResource(R.string.profile_refill_packs), onRefillPacks, enabled = !busy)
        SheetPrimaryButton("Se déconnecter", onSignOut, busy = busy)
        notice?.let { SheetBody(it, fontSize = 14.sp) }
    }
}
