package hu.horvath.autoclicker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Teal = Color(0xFF03DAC5)
private val TealDark = Color(0xFF018786)
private val DarkBackground = Color(0xFF121212)
private val DarkSurface = Color(0xFF1E1E1E)

private val DarkColors = darkColorScheme(
    primary = Teal,
    secondary = TealDark,
    background = DarkBackground,
    surface = DarkSurface,
)

@Composable
fun AutoClickerTheme(content: @Composable () -> Unit) {
    // Sötét téma mindig — az overlay-es use-case-hez ez illik
    MaterialTheme(
        colorScheme = DarkColors,
        content = content,
    )
}
