package ir.aamoza.wordgame.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val AamozaDarkScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = IvoryText,
    secondary = Turquoise,
    onSecondary = DeepNavy,
    tertiary = GoldAmber,
    background = DeepNavy,
    onBackground = IvoryText,
    surface = NavyCard,
    onSurface = IvoryText,
    error = ErrorCrimson,
)

@Composable
fun AamozaTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = AamozaDarkScheme,
            typography = AamozaTypography,
            content = content,
        )
    }
}
