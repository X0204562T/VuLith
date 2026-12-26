package dev.vulith.manager

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Overview(
    val rooted: Boolean,
    val status: ModuleStatus?,
    val driver: Driver?,
    val count: Int,
    val launcher: Pair<String, String>?,
)

internal suspend fun loadOverview(context: Context, store: DriverStore): Overview = withContext(Dispatchers.IO) {
    val rooted = Root.granted()
    val launcher = Module.installedLauncher(context)
    val status = if (rooted) Module.status(launcher?.first ?: Module.LAUNCHERS.first()) else null
    Overview(rooted, status, store.selected(), store.list().size, launcher)
}

private val FAILURES = setOf("FAILED", "FALLBACK", "SKIPPED")

/** What she says, how she looks, and the one next step worth taking. */
private class Scene(
    val speech: String, val mood: Mood, val chip: String, val color: Color,
    val action: String, val target: Section?,
)

private fun sceneFor(now: Overview): Scene {
    val status = now.status
    val session = status?.session.orEmpty()
    return when {
        !now.rooted -> Scene("I need root to carry the driver into Zalith. Allow it when your root manager asks.",
            Mood.ALERT, "Needs root", Palette.Amber, "Check again", null)
        status == null -> Scene("My module isn't installed yet. Flash the VULITH module ZIP, then come back.",
            Mood.CURIOUS, "No module", Palette.Amber, "Check again", null)
        session.any { it.code in FAILURES } -> Scene("That load didn't work, so Zalith kept your stock driver. The log says why.",
            Mood.SAD, "Load failed", Palette.Rose, "See what happened", Section.LINK)
        session.any { it.code == "VERIFIED" } -> Scene("PanVK answered inside Zalith. Have fun!",
            Mood.HAPPY, "Verified", Palette.Mint, "Open the log", Section.LINK)
        now.count == 0 -> Scene("No driver yet. Grab mali-panvk and I'll keep it safe.",
            Mood.IDLE, "Idle", Palette.Mist, "Get a driver", Section.DRIVERS)
        now.driver == null -> Scene("Which driver should I carry? Pick one for me.",
            Mood.CURIOUS, "Pick a driver", Palette.Amethyst, "Choose driver", Section.DRIVERS)
        status.active -> Scene("All set. Start a Vulkan game in Zalith, then check back.",
            Mood.IDLE, "Waiting for Zalith", Palette.Amethyst, "Check again", null)
        else -> Scene("Driver ready. Turn it on and I'll take it to Zalith.",
            Mood.WELCOME, "Not applied", Palette.Amethyst, "Turn it on", Section.LINK)
    }
}

/** Her stage: speech on the left, the mascot on the right, one clear next step below. */
@Composable
private fun Stage(scene: Scene, act: (Section?) -> Unit) {
    Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp))) {
        Box(
            Modifier.align(Alignment.TopEnd).size(250.dp)
                .background(Brush.radialGradient(listOf(Palette.Amethyst.copy(alpha = 0.55f), Color.Transparent))),
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f).padding(bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip(scene.chip, scene.color)
                    SpeechBubble(scene.speech)
                }
                Mascot(scene.mood, Modifier.width(156.dp))
            }
            PillButton(scene.action, Modifier.fillMaxWidth()) { act(scene.target) }
        }
    }
}

@Composable
fun HomeScreen(store: DriverStore, go: (Section) -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf<Overview?>(null) }
    LaunchedEffect(version) { overview = loadOverview(context, store) }

    val rooted = overview?.rooted
    Page("VULITH", trailing = {
        if (rooted != null) Chip(if (rooted) "Root" else "No root", if (rooted) Palette.Mint else Palette.Rose)
    }) {
        val now = overview
        if (now == null) {
            Busy("Looking around")
            return@Page
        }
        Stage(sceneFor(now)) { target -> if (target != null) go(target) else version++ }

        val session = now.status?.session.orEmpty()
        fun hit(code: String) = session.lastOrNull { it.code == code }?.message
        fun step(title: String, done: String?, waiting: String) =
            Step(title, done ?: waiting, if (done != null) Rung.DONE else Rung.WAITING)
        val failure = session.lastOrNull { it.code in FAILURES }?.message
        val steps = listOf(
            step("Driver installed", if (now.count > 0) "${now.count} in the library" else null, "Import a package"),
            step("Driver selected", now.driver?.name, "None selected"),
            step("Module enabled", if (now.status?.active == true) "Applied and on" else null, "Turn it on under Integrate"),
            step("Launcher detected", hit("HOOKED"), "Start Zalith after applying"),
            step("Driver loaded", hit("OPENED"), "Loads when Zalith asks for Vulkan"),
            if (failure != null) Step("Driver verified", failure, Rung.FAILED)
            else step("Driver verified", hit("VERIFIED"), "Not checked yet"),
        )
        val done = steps.count { it.state == Rung.DONE }
        SectionTitle("Journey", "$done of ${steps.size}")
        Meter(done / steps.size.toFloat())
        Journey(steps)

        val values = now.status?.values.orEmpty()
        SectionTitle("System")
        Group {
            ListRow("Zygisk", Glyph.Layers, Palette.Amethyst, values["zygisk"]?.ifBlank { null } ?: "not detected")
            GroupDivider()
            ListRow("Module", Glyph.Cube, Palette.Sakura, values["module_version"] ?: "not installed")
            GroupDivider()
            ListRow("Zalith", Glyph.Gamepad, Palette.Leaf, now.launcher?.second ?: "not installed")
            GroupDivider()
            ListRow("Active driver", Glyph.Chip, Palette.Honey,
                if (now.status?.active == true) values["driver"].orEmpty() else "stock")
            GroupDivider()
            ListRow("GPU", Glyph.Sparkle, Palette.Sky, "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}")
        }
        if (session.isNotEmpty()) {
            SectionTitle("Recent activity")
            LogCard(session.takeLast(3).map { "${it.code}  ${it.message}" })
        }
        PillButton("Refresh", Modifier.fillMaxWidth(), icon = Glyph.Refresh, primary = false) { version++ }
    }
}
