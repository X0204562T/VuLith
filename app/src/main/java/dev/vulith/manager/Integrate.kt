package dev.vulith.manager

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IntegrationScreen(store: DriverStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf<Overview?>(null) }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(version) { overview = loadOverview(context, store) }

    fun control(vararg args: String) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { Module.ctl(*args) }
            message = if (result.ok) result.out else "Not applied: ${result.out}"
            version++
        }
    }

    Page("Integrate", "Zalith Launcher 2") {
        val now = overview
        if (now == null) {
            Busy("Asking the module")
            return@Page
        }
        val target = now.launcher?.first ?: Module.LAUNCHERS.first()
        val status = now.status
        val values = status?.values.orEmpty()
        val driver = now.driver
        val staged = status?.flag("staged") == true
        val on = status?.active == true
        val crashed = status?.flag("crash_flag") == true
        fun applyDriver() {
            if (driver != null) control("apply", target, driver.libraryFile.absolutePath)
        }

        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PanVK in Zalith", style = Type.title)
                    Text(
                        when {
                            status == null -> "Module not available"
                            on -> "On. Takes effect when Zalith restarts"
                            driver == null && !staged -> "Select a driver first"
                            else -> "Off. Zalith uses the stock driver"
                        },
                        style = Type.caption,
                        color = if (on) Palette.Mint else Palette.Mist,
                    )
                }
                IosSwitch(checked = on, enabled = status != null && (staged || driver != null)) { wanted ->
                    when {
                        !wanted -> control("disable", target)
                        staged -> control("enable", target)
                        else -> applyDriver()
                    }
                }
            }
            if (staged && driver != null) {
                PillButton("Apply the selected driver again", Modifier.fillMaxWidth(), primary = false) { applyDriver() }
            }
        }

        val moduleVersion = values["module_version"]
        Group {
            ListRow("Target", Glyph.Gamepad, Palette.Leaf, target.removePrefix("com.movtery."))
            GroupDivider()
            ListRow("Module", Glyph.Cube, Palette.Sakura, moduleVersion ?: "not installed")
            GroupDivider()
            ListRow("Zygisk", Glyph.Layers, Palette.Amethyst, values["zygisk"]?.ifBlank { null } ?: "not detected")
            GroupDivider()
            ListRow("Driver", Glyph.Chip, Palette.Honey, values["driver"]?.ifBlank { null } ?: "none")
        }
        if (moduleVersion != null && moduleVersion != "v${BuildConfig.VERSION_NAME}") {
            Note("Flash the module ZIP that matches this app (v${BuildConfig.VERSION_NAME}).")
        }
        if (crashed) {
            Note("A load crashed Zalith, so VULITH skips the driver until you clear the flag.")
            PillButton("Clear crash flag", Modifier.fillMaxWidth(), primary = false) { control("clear-crash", target) }
        }

        Group {
            if (staged) {
                ListRow("Restart Zalith", Glyph.Refresh, Palette.Sky, chevron = true) { control("restart", target) }
                GroupDivider()
                ListRow("Remove VULITH's files", Glyph.Trash, Palette.Rose, titleColor = Palette.Rose) {
                    control("remove", target)
                }
                GroupDivider()
            }
            ListRow("Refresh status", Glyph.Pulse, Palette.Amethyst, chevron = true) { version++ }
        }
        if (message.isNotEmpty()) Note(message)

        val log = status?.log.orEmpty()
        if (log.isNotEmpty()) {
            SectionTitle("Launcher log")
            val clock = SimpleDateFormat("HH:mm:ss", Locale.US)
            LogCard(log.takeLast(10).map { "${clock.format(Date(it.time * 1000))} ${it.code} ${it.message}" })
        }
        Text(
            "Zalith's own Vulkan pre-check does not see this driver. If it blocks a Vulkan version, try the plugin APK.",
            style = Type.caption, color = Palette.Mist,
        )
    }
}
