package fr.isahab.shbtv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * La télé et le téléphone partagent les mêmes écrans, disposés autrement.
 * @param etroit téléphone tenu droit : une seule colonne, onglets en bas
 * @param tactile piloté au doigt : pas de télécommande, donc des boutons dans le lecteur
 */
@Immutable
data class Format(val etroit: Boolean, val tactile: Boolean) {
    val cote: Dp = if (etroit) 16.dp else if (tactile) 24.dp else MargeCote
    val haut: Dp = if (tactile) 8.dp else MargeHaut
    val bas: Dp = if (tactile) 16.dp else MargeHaut

    /** Marge déjà posée par la coquille, sauf sur téléphone où les rangées défilent d'un bord à l'autre. */
    val interieur: Dp = if (etroit) 16.dp else 0.dp
    val titre: TextStyle = if (etroit) Textes.titre.copy(fontSize = 28.sp, lineHeight = 32.sp) else Textes.titre
}

val LocalFormat = staticCompositionLocalOf { Format(etroit = false, tactile = false) }

/** Une box de télé peut se dire tactile : seul l'usage réel, doigt ou touches, fait foi. */
@Composable
fun formatActuel() = Format(
    etroit = LocalConfiguration.current.screenWidthDp < 600,
    tactile = LocalInputModeManager.current.inputMode == InputMode.Touch,
)
