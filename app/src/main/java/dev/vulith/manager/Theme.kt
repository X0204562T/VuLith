package dev.vulith.manager

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Night sky from her outfit, amethyst from her hair clip, sakura for warmth. */
object Palette {
    val Night = Color(0xFF0F0B22)
    val Dusk = Color(0xFF261858)
    val Deep = Color(0xFF170F31)
    val Sheet = Color(0xFF1D1642)
    val Amethyst = Color(0xFF9D7BFF)
    val Sakura = Color(0xFFFF8FC7)
    val Mint = Color(0xFF6FE7B7)
    val Leaf = Color(0xFF2FB98A)
    val Honey = Color(0xFFE29A3B)
    val Sky = Color(0xFF4F82F0)
    val Amber = Color(0xFFFFC46B)
    val Rose = Color(0xFFFF6B8F)
    val Moon = Color(0xFFF5F2FF)
    val Mist = Color(0xFFB4ACDA)
    val Ink = Color(0xFF2A1E55) // text in her speech bubble
    val Hairline = Color(0x1FFFFFFF)
    val Action = Brush.horizontalGradient(listOf(Color(0xFF8B5CFF), Color(0xFFC86BEB), Color(0xFFFF7FBE)))
}

/** Inter for the iOS-like chrome, Poppins for titles and her voice. Both SIL OFL. */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
val Poppins = FontFamily(
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

object Type {
    val largeTitle = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp)
    val title = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 27.sp)
    val speech = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 20.sp)
    val headline = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp)
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
    val caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 17.sp)
    val tab = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp)
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp)
}

@Composable
fun VulithTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Palette.Amethyst, onPrimary = Color.White,
        background = Palette.Night, onBackground = Palette.Moon,
        surface = Palette.Night, onSurface = Palette.Moon, onSurfaceVariant = Palette.Mist,
        surfaceContainerLow = Palette.Sheet, outline = Palette.Hairline, error = Palette.Rose,
    )
    val base = Typography()
    MaterialTheme(colorScheme = colors, typography = base.copy(bodyLarge = Type.body, bodyMedium = Type.body), content = content)
}
