package dev.vulith.manager

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriversScreen(store: DriverStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var drivers by remember { mutableStateOf(emptyList<Driver>()) }
    var chosen by remember { mutableStateOf(store.selectedId) }
    var previous by remember { mutableStateOf(store.previousId) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<Release?>(null) }
    var probe by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(version) {
        drivers = withContext(Dispatchers.IO) { store.list() }
        chosen = store.selectedId
        previous = store.previousId
    }

    fun work(label: String, block: suspend () -> String) {
        scope.launch {
            busy = true
            message = label
            message = try { block() } catch (e: Exception) { e.message ?: "Something went wrong" }
            busy = false
            version++
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            work("Checking the package") {
                val added = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: throw DriverError("Cannot open that file.")
                    input.use { store.add(it, "imported file") }
                }
                "Added ${added.name}."
            }
        }
    }

    Page("Drivers", "PanVK library") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(Glyph.Download, "Get mali-panvk", "Latest release", Palette.Amethyst, !busy, Modifier.weight(1f)) {
                work("Asking GitHub") {
                    release = withContext(Dispatchers.IO) { Releases.latest(Releases.PANVK_REPO) }
                    ""
                }
            }
            ActionTile(Glyph.Plus, "Import zip", "From your phone", Palette.Sakura, !busy, Modifier.weight(1f)) {
                picker.launch(arrayOf("*/*"))
            }
        }
        if (busy) Busy(message) else if (message.isNotEmpty()) Note(message)

        ProbeCard(probe, !busy) {
            work("Probing in a separate process") {
                probe = runProbe(context, store.selected())
                ""
            }
        }

        if (drivers.isEmpty()) {
            EmptyState(Mood.CURIOUS, "Nothing here yet. Get mali-panvk or import a zip.")
        } else {
            SectionTitle("Installed")
            drivers.forEach { driver ->
                DriverCard(
                    driver, chosen = driver.id == chosen,
                    use = { store.select(driver.id); version++ },
                    remove = { store.delete(driver); version++ },
                )
            }
        }
        val rollback = previous
        if (rollback != null && rollback != chosen && drivers.any { it.id == rollback }) {
            PillButton("Switch back to the previous driver", Modifier.fillMaxWidth(), primary = false) {
                store.select(rollback)
                version++
            }
        }
    }

    release?.let { found ->
        val asset = Releases.panvkAsset(found)
        ModalBottomSheet(onDismissRequest = { release = null }) {
            Column(
                Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("mali-panvk ${found.tag}", style = Type.title)
                Text(asset?.name ?: "No Android package in this release", style = Type.caption, color = Palette.Mist)
                if (asset?.sha256 != null) Chip("Checksum will be verified", Palette.Mint)
                else Chip("GitHub lists no checksum", Palette.Amber)
                Text(found.notes.take(4000), style = Type.caption, color = Palette.Mist)
                PillButton("Download and add", Modifier.fillMaxWidth(), enabled = asset != null) {
                    release = null
                    if (asset != null) {
                        work("Downloading") {
                            val added = withContext(Dispatchers.IO) {
                                Releases.open(asset.url).inputStream.use { store.add(it, asset.url, asset.sha256) }
                            }
                            "Added ${added.name}. Select it, then run the probe."
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector, title: String, detail: String, tint: Color, enabled: Boolean,
    modifier: Modifier, onClick: () -> Unit,
) {
    Column(
        modifier.alpha(if (enabled) 1f else 0.5f).glass().clickable(enabled = enabled, onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconBadge(icon, tint, 38.dp)
        Text(title, style = Type.headline)
        Text(detail, style = Type.caption, color = Palette.Mist)
    }
}

@Composable
private fun ProbeCard(report: JSONObject?, enabled: Boolean, run: () -> Unit) {
    Column(Modifier.fillMaxWidth().glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Glyph.Shield, Palette.Leaf, 38.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Safety probe", style = Type.headline)
                Text("Tests the stock and selected driver. No root.", style = Type.caption, color = Palette.Mist)
            }
        }
        if (report != null) {
            ProbeRows("Stock", report.optJSONObject("system"))
            ProbeRows("Selected", report.optJSONObject("custom"))
            if (!report.optBoolean("done")) {
                Text("The probe stopped early: the driver crashed or hung.", style = Type.caption, color = Palette.Rose)
            }
        }
        PillButton("Run probe", Modifier.fillMaxWidth(), primary = false, enabled = enabled, onClick = run)
    }
}

@Composable
private fun ProbeRows(label: String, result: JSONObject?) {
    if (result == null) return
    if (!result.optBoolean("ok")) {
        Line(label, result.optString("error"), Palette.Rose)
        return
    }
    Line("$label GPU", result.optString("device"))
    Line("$label driver", "${result.optString("driver")}, Vulkan ${result.optString("api")}")
    if (label == "Selected") {
        val vendor = result.optBoolean("vendorDriver")
        Line("Answered by", if (vendor) "the stock driver (fallback)" else "the selected driver",
            if (vendor) Palette.Rose else Palette.Mint)
        val render = result.optString("render")
        Line("Clear and read back", render, if (render == "passed") Palette.Mint else Palette.Rose)
    }
}

@Composable
private fun DriverCard(driver: Driver, chosen: Boolean, use: () -> Unit, remove: () -> Unit) {
    Column(Modifier.fillMaxWidth().glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Glyph.Chip, Palette.Amethyst, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(driver.name, style = Type.headline)
                Text(driver.version, style = Type.caption, color = Palette.Mist)
            }
            if (chosen) Chip("Selected", Palette.Mint)
        }
        Line("Library", driver.library)
        Line("SHA-256", driver.sha256.take(16))
        Line("Source", driver.source.substringAfterLast('/'))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!chosen) PillButton("Use this one", Modifier.weight(1f), onClick = use)
            PillButton("Remove", Modifier.weight(1f), icon = Glyph.Trash, primary = false, color = Palette.Rose, onClick = remove)
        }
    }
}
