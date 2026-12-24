package fr.isahab.shbtv.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import fr.isahab.shbtv.R
import fr.isahab.shbtv.donnees.Theme

/** Couleurs tirées de la PP : ciel, bleu roi du sweat, encre des contours. */
@Immutable
data class Palette(
    val fond: Color,
    val panneau: Color,
    val releve: Color,
    val encre: Color,
    val doux: Color,
    val roi: Color,
    val surRoi: Color,
    val cordon: Color,
    val trait: Color,
    val direct: Color,
)

val Encre = Color(0xFF221C2B)
val Lavande = Color(0xFFCADBFF)
val TuileClaire = Color(0xFFF1F5FF)
val TuileSombre = Color(0xFF1C2044)

private val ciel = Palette(
    fond = Color(0xFFB8E0FC), panneau = Color.White, releve = Color(0xFFE3F1FD), encre = Encre, doux = Color(0xFF4B4A66),
    roi = Color(0xFF4059BD), surRoi = Color.White, cordon = Color(0xFFD5DEF8), trait = Encre, direct = Color(0xFFB3262E),
)
private val nuit = Palette(
    fond = Color(0xFF1D2145), panneau = Color(0xFF272C57), releve = Color(0xFF343A6E), encre = Color(0xFFF1F5FF), doux = Color(0xFFBFC7EA),
    roi = Color(0xFF8FA8FF), surRoi = Color(0xFF171A38), cordon = Color(0xFF454C85), trait = Color(0xFF0F1126), direct = Color(0xFFFF8A8A),
)

fun palette(theme: Theme, sombre: Boolean): Palette = when (theme) {
    Theme.AUTO -> if (sombre) nuit else ciel
    Theme.CIEL -> ciel
    Theme.LAVANDE -> ciel.copy(fond = Color(0xFFCADBFF), releve = Color(0xFFEAF0FF))
    Theme.SABLE -> ciel.copy(fond = Color(0xFFE3CDB6), releve = Color(0xFFF6EDE4), cordon = Color(0xFFE6DCEB))
    Theme.NUIT -> nuit
    Theme.NOIR -> nuit.copy(fond = Color.Black, panneau = Color(0xFF17181F), releve = Color(0xFF282A36), cordon = Color(0xFF3A3D50), trait = Color(0xFF3A3D50))
}

val LocalPalette = staticCompositionLocalOf { ciel }

@Composable
fun ThemeShbTv(theme: Theme, contenu: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides palette(theme, isSystemInDarkTheme()), LocalFormat provides formatActuel(), content = contenu)
}

private val Gabarito = FontFamily(Font(R.font.gabarito_500, FontWeight.Medium), Font(R.font.gabarito_600, FontWeight.SemiBold))
private val Figtree = FontFamily(
    Font(R.font.figtree_400, FontWeight.Normal), Font(R.font.figtree_500, FontWeight.Medium), Font(R.font.figtree_600, FontWeight.SemiBold),
)

/** Tailles pensées pour être lues à trois mètres. */
object Textes {
    val titre = TextStyle(fontFamily = Gabarito, fontWeight = FontWeight.Medium, fontSize = 32.sp, lineHeight = 36.sp)
    val section = TextStyle(fontFamily = Gabarito, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 24.sp)
    val fort = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
    val corps = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp)
    val petit = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 16.sp)
}
