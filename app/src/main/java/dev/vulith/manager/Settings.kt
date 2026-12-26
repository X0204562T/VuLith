package dev.vulith.manager

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(replayIntro: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf("") }
    var page by remember { mutableStateOf("") }
    var recovery by remember { mutableStateOf("") }
    val canCheck = BuildConfig.GITHUB_REPO.isNotEmpty()

    Page("Settings") {
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(R.drawable.mascot_avatar), contentDescription = null,
                modifier = Modifier.size(68.dp).clip(CircleShape).background(Palette.Action),
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text("VULITH", style = Type.title)
                Text("App v${BuildConfig.VERSION_NAME}", style = Type.caption, color = Palette.Mist)
                Text("Unveiling the Power of Graphics.", style = Type.caption, color = Palette.Mist)
            }
        }
        Group {
            ListRow("Check for updates", Glyph.Download, Palette.Amethyst, if (canCheck) "" else "no repository", chevron = true) {
                if (canCheck) scope.launch {
                    update = "Checking"
                    update = try {
                        val latest = withContext(Dispatchers.IO) { Releases.latest(BuildConfig.GITHUB_REPO) }
                        page = latest.page
                        if (latest.tag == "v${BuildConfig.VERSION_NAME}") "You have the latest version."
                        else "${latest.tag} is available (APK and module).\n\n${latest.notes.take(1500)}"
                    } catch (e: Exception) {
                        "Could not check: ${e.message}"
                    }
                }
            }
            GroupDivider()
            ListRow("Show the introduction", Glyph.Sparkle, Palette.Sakura, chevron = true, onClick = replayIntro)
        }
        if (update.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(update, style = Type.caption, color = Palette.Mist)
                if (page.isNotEmpty()) {
                    PillButton("Open release page", Modifier.fillMaxWidth(), primary = false) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
                    }
                }
            }
        }

        SectionTitle("Recovery")
        Group {
            ListRow("Emergency disable", Glyph.Power, Palette.Rose, titleColor = Palette.Rose) {
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        Root.run(
                            "touch ${Module.DIR}/disable; " +
                                Module.LAUNCHERS.joinToString(" ") { "rm -rf /data/data/$it/files/vulith;" } + " echo done",
                        )
                    }
                    recovery = if (result.ok) "Module disabled and files removed. Reboot to unload it." else "Failed: ${result.out}"
                }
            }
        }
        Text(
            recovery.ifEmpty { "Turns the module off and removes its files from Zalith. Your stock driver is never changed." },
            style = Type.caption, color = if (recovery.isEmpty()) Palette.Mist else Palette.Amber,
        )

        SectionTitle("What's new")
        Column(Modifier.fillMaxWidth().glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("App 0.1.0", style = Type.headline)
            Text("Driver library, safety probe, integration switch, diagnostics, new look.", style = Type.caption, color = Palette.Mist)
            Text("Module 0.1.0", style = Type.headline)
            Text("Zalith-only injection, driver verification, crash flag.", style = Type.caption, color = Palette.Mist)
        }
        Text(
            "VULITH is not affiliated with Khronos, Mojang, Zalith Launcher or Mesa; their names are their owners' " +
                "trademarks. PanVK is from Mesa, the kbase port from JimVulkan/mali-panvk, loading via libadrenotools. " +
                "Fonts: Inter and Poppins (SIL OFL).",
            style = Type.caption, color = Palette.Mist,
        )
    }
}

/** Raise when a release adds a page; people who saw earlier pages then only see the new ones. */
const val INTRO_VERSION = 1

private data class IntroPage(val since: Int, val mood: Mood, val title: String, val body: String)

private val PAGES = listOf(
    IntroPage(1, Mood.WELCOME, "Hi! PanVK for Zalith",
        "I give Zalith Launcher 2 a PanVK Vulkan driver. Your phone's own driver and every other app stay as they are."),
    IntroPage(1, Mood.ALERT, "Root and Zygisk",
        "Injecting needs root and Zygisk. On KernelSU Next, install ZygiskNext or ReZygisk, then flash the VULITH module ZIP."),
    IntroPage(1, Mood.CURIOUS, "Probe before you inject",
        "Add a driver, then run the safety probe. It runs in its own process and needs no root."),
    IntroPage(1, Mood.HAPPY, "Only verified counts",
        "A driver counts when Vulkan really answers with it. If it fails, Zalith keeps the stock driver."),
)

@Composable
fun Onboarding(seen: Int, done: () -> Unit) {
    val pages = PAGES.filter { it.since > seen }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val page = pages.getOrNull(index) ?: pages.lastOrNull() ?: return
    val last = index >= pages.lastIndex

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                "Skip",
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = done).padding(horizontal = 12.dp, vertical = 6.dp),
                style = Type.headline, color = Palette.Mist,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(340.dp)
                    .background(Brush.radialGradient(listOf(Palette.Amethyst.copy(alpha = 0.55f), Color.Transparent))),
            )
            Mascot(page.mood, Modifier.fillMaxHeight())
        }
        // Visual-novel dialogue box with her name tag.
        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp), Palette.Sheet.copy(alpha = 0.9f)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "VULITH",
                Modifier.clip(RoundedCornerShape(50)).background(Palette.Action).padding(horizontal = 12.dp, vertical = 3.dp),
                style = Type.caption,
            )
            Text(page.title, style = Type.title)
            Text(page.body, style = Type.body, color = Palette.Mist)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pages.indices.forEach { i ->
                Box(
                    Modifier.width(if (i == index) 22.dp else 8.dp).height(8.dp).clip(RoundedCornerShape(50))
                        .background(if (i == index) Palette.Moon else Color.White.copy(alpha = 0.25f)),
                )
            }
        }
        PillButton(if (last) "Get started" else "Continue", Modifier.fillMaxWidth()) { if (last) done() else index++ }
    }
}
