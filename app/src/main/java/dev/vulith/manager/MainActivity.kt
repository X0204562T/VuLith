package dev.vulith.manager

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

enum class Section(val label: String, val icon: ImageVector) {
    HOME("Home", Glyph.Home),
    DRIVERS("Drivers", Glyph.Chip),
    LINK("Integrate", Glyph.Bolt),
    DIAGNOSE("Diagnose", Glyph.Pulse),
    SETTINGS("Settings", Glyph.Sliders),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { VulithTheme { App() } }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val store = remember { DriverStore(context) }
    val preferences = remember { context.getSharedPreferences("vulith", Context.MODE_PRIVATE) }
    var seen by remember { mutableIntStateOf(preferences.getInt("intro", 0)) }
    var section by rememberSaveable { mutableStateOf(Section.HOME) }

    AnimeSky {
        if (seen < INTRO_VERSION) {
            Onboarding(seen) {
                preferences.edit().putInt("intro", INTRO_VERSION).apply()
                seen = INTRO_VERSION
            }
        } else {
            when (section) {
                Section.HOME -> HomeScreen(store) { section = it }
                Section.DRIVERS -> DriversScreen(store)
                Section.LINK -> IntegrationScreen(store)
                Section.DIAGNOSE -> DiagnosticsScreen()
                Section.SETTINGS -> SettingsScreen {
                    preferences.edit().putInt("intro", 0).apply()
                    seen = 0
                }
            }
            // A soft fade so scrolled content does not cut harshly around the floating bar.
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(120.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Palette.Deep.copy(alpha = 0.96f)))),
            )
            TabBar(section, Modifier.align(Alignment.BottomCenter)) { section = it }
        }
    }
}

/** Floating capsule tab bar, content scrolls underneath. */
@Composable
private fun TabBar(current: Section, modifier: Modifier, select: (Section) -> Unit) {
    Row(
        modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth()
            .glass(RoundedCornerShape(50), Palette.Sheet.copy(alpha = 0.95f)).padding(6.dp),
    ) {
        Section.entries.forEach { entry ->
            val active = entry == current
            val tint = if (active) Palette.Moon else Palette.Mist
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .background(if (active) Palette.Amethyst.copy(alpha = 0.30f) else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab, onClick = { select(entry) })
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(entry.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
                Text(entry.label, style = Type.tab, color = tint)
            }
        }
    }
}
