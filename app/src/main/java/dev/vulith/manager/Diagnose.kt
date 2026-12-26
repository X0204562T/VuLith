package dev.vulith.manager

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DiagnosticsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var findings by remember { mutableStateOf(emptyList<Finding>()) }
    var busy by remember { mutableStateOf(false) }

    Page("Diagnose", "Read-only checks") {
        Column(Modifier.fillMaxWidth().glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Glyph.Pulse, Palette.Amethyst, 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Checks GPU, kernel, Zygisk and Zalith. Nothing on the phone changes.",
                    style = Type.body, color = Palette.Mist,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Run checks", Modifier.weight(1f), icon = Glyph.Play, enabled = !busy) {
                    scope.launch {
                        busy = true
                        findings = withContext(Dispatchers.IO) { Diagnostics.collect(context) }
                        busy = false
                    }
                }
                if (findings.isNotEmpty()) {
                    PillButton("Share", icon = Glyph.Share, primary = false) { share(context, Diagnostics.toJson(findings)) }
                }
            }
        }
        if (busy) Busy("Running checks")
        if (findings.isEmpty()) {
            if (!busy) EmptyState(Mood.CURIOUS, "Tap Run checks. I only look, I never touch.")
        } else {
            SectionTitle("Results", "${findings.size} checks")
            Group {
                findings.forEachIndexed { index, finding ->
                    if (index > 0) HorizontalDivider(color = Palette.Hairline)
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(finding.label, Modifier.weight(1f), style = Type.headline)
                            Spacer(Modifier.width(10.dp))
                            Chip(finding.state, stateColor(finding.state))
                        }
                        Text(finding.value, style = Type.mono, color = Palette.Mist)
                    }
                }
            }
        }
    }
}

private fun stateColor(state: String): Color = when (state) {
    "Verified" -> Palette.Mint
    "Inferred" -> Palette.Amber
    else -> Palette.Mist
}

private fun share(context: Context, report: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
    context.startActivity(Intent.createChooser(send, "VULITH report"))
}
