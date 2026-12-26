package dev.vulith.manager

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Rounded line icons on a 24-unit grid, in the spirit of iOS symbols. */
object Glyph {
    private fun line(data: String): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(data),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()

    val Home = line("M3.5 10.5 L12 3.5 L20.5 10.5 V19.5 A1 1 0 0 1 19.5 20.5 H14.5 V15 H9.5 V20.5 H4.5 A1 1 0 0 1 3.5 19.5 Z")
    val Chip = line("M8 6 H16 A2 2 0 0 1 18 8 V16 A2 2 0 0 1 16 18 H8 A2 2 0 0 1 6 16 V8 A2 2 0 0 1 8 6 Z M10 10 H14 V14 H10 Z M9 3 V6 M15 3 V6 M9 18 V21 M15 18 V21 M3 9 H6 M3 15 H6 M18 9 H21 M18 15 H21")
    val Bolt = line("M13.5 2.5 L5 13.5 H11 L10 21.5 L19 10 H13 Z")
    val Pulse = line("M3 12 H7 L9.5 5.5 L14 18.5 L16.5 12 H21")
    val Sliders = line("M4 7 H13 M19 7 H20 M4 17 H5 M11 17 H20 M16 4.5 A2.5 2.5 0 1 1 16 9.5 A2.5 2.5 0 1 1 16 4.5 M8 14.5 A2.5 2.5 0 1 1 8 19.5 A2.5 2.5 0 1 1 8 14.5")
    val Check = line("M5 12.5 L10 17.5 L19 7")
    val Chevron = line("M9 5 L16 12 L9 19")
    val Download = line("M12 4 V15 M7 10.5 L12 15.5 L17 10.5 M5 20 H19")
    val Plus = line("M12 5 V19 M5 12 H19")
    val Share = line("M12 3 V15 M8 7 L12 3 L16 7 M7 11 H5.5 V20.5 H18.5 V11 H17")
    val Refresh = line("M19 12 A7 7 0 1 1 16.6 6.7 M18.5 3.5 V8 H14")
    val Shield = line("M12 3 L19 6 V11.5 C19 16 16 19.5 12 21 C8 19.5 5 16 5 11.5 V6 Z M9 12 L11 14 L15 10")
    val Trash = line("M5 7 H19 M9.5 7 V4.5 H14.5 V7 M7 7 L8 20 H16 L17 7")
    val Play = line("M8 5.5 L18.5 12 L8 18.5 Z")
    val Sparkle = line("M12 3 C12.8 8.5 15.5 11.2 21 12 C15.5 12.8 12.8 15.5 12 21 C11.2 15.5 8.5 12.8 3 12 C8.5 11.2 11.2 8.5 12 3 Z")
    val Power = line("M12 3 V11 M7.5 6 A8 8 0 1 0 16.5 6")
    val Gamepad = line("M7.5 7.5 H16.5 A5 5 0 0 1 21.4 13 L21 16.5 A2.5 2.5 0 0 1 16.6 17.8 L14.8 15.5 H9.2 L7.4 17.8 A2.5 2.5 0 0 1 3 16.5 L2.6 13 A5 5 0 0 1 7.5 7.5 Z M8 10 V13 M6.5 11.5 H9.5 M15.5 10.5 H15.6 M17.5 12.5 H17.6")
    val Cube = line("M12 3 L20 7.5 V16.5 L12 21 L4 16.5 V7.5 Z M4 7.5 L12 12 L20 7.5 M12 12 V21")
    val Layers = line("M12 3.5 L21 8 L12 12.5 L3 8 Z M4.5 12.3 L12 16 L19.5 12.3 M4.5 16.3 L12 20 L19.5 16.3")
}
