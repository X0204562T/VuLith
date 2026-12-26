package dev.vulith.manager

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Fixed star positions (fraction of width, fraction of height, size in dp): drawn once, never animated.
private val STARS = listOf(
    Triple(0.57f, 0.062f, 4f), Triple(0.70f, 0.040f, 2.5f), Triple(0.965f, 0.135f, 3f), Triple(0.975f, 0.33f, 2.5f),
    Triple(0.022f, 0.39f, 3f), Triple(0.97f, 0.57f, 2.5f), Triple(0.025f, 0.73f, 3.5f), Triple(0.97f, 0.81f, 3f),
)

private val GlassEdge = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f)))

fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp), fill: Color = Color.White.copy(alpha = 0.07f)): Modifier =
    clip(shape).background(fill).border(1.dp, GlassEdge, shape)

@Composable
fun AnimeSky(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(0f to Palette.Dusk, 0.45f to Palette.Night, 1f to Palette.Deep)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            glow(Palette.Amethyst.copy(alpha = 0.30f), Offset(size.width * 0.92f, size.height * 0.06f), size.width * 0.8f)
            glow(Palette.Sakura.copy(alpha = 0.14f), Offset(0f, size.height * 0.55f), size.width * 0.75f)
            STARS.forEach { (x, y, r) -> sparkle(Offset(size.width * x, size.height * y), r.dp.toPx()) }
        }
        CompositionLocalProvider(LocalContentColor provides Palette.Moon) { content() }
        // Keeps scrolled content from colliding with the status bar icons.
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Brush.verticalGradient(listOf(Palette.Dusk, Palette.Dusk.copy(alpha = 0.7f)))),
        )
    }
}

private fun DrawScope.glow(color: Color, center: Offset, radius: Float) =
    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, radius), radius, center)

private fun DrawScope.sparkle(c: Offset, r: Float) {
    val path = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x, c.y, c.x + r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - r)
        close()
    }
    drawPath(path, Color.White.copy(alpha = 0.40f))
}

/** iOS-style large title page; bottom space keeps content clear of the floating tab bar. */
@Composable
fun Page(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.largeTitle)
                if (subtitle != null) Text(subtitle, style = Type.body, color = Palette.Mist)
            }
            trailing?.invoke()
        }
        content()
    }
}

@Composable
fun SectionTitle(text: String, aside: String? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, Modifier.weight(1f), style = Type.title)
        if (aside != null) Text(aside, style = Type.caption, color = Palette.Mist)
    }
}

/** An iOS inset group: one shape, rows divided by hairlines. */
@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().glass(), content = content)
}

@Composable
fun GroupDivider() {
    HorizontalDivider(Modifier.padding(start = 56.dp), color = Palette.Hairline)
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, side: Dp = 30.dp) {
    Box(
        Modifier.size(side).clip(RoundedCornerShape(side / 3.2f))
            .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.6f)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(side * 0.62f), tint = Color.White)
    }
}

@Composable
fun ListRow(
    title: String,
    icon: ImageVector? = null,
    tint: Color = Palette.Amethyst,
    value: String = "",
    valueColor: Color = Palette.Mist,
    titleColor: Color = Palette.Moon,
    chevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val click = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        Modifier.fillMaxWidth().then(click).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBadge(icon, tint)
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = Type.body, color = titleColor)
        Spacer(Modifier.width(12.dp))
        Text(value, Modifier.weight(1f), style = Type.body, color = valueColor, textAlign = TextAlign.End)
        if (chevron) {
            Icon(Glyph.Chevron, contentDescription = null, modifier = Modifier.padding(start = 6.dp).size(15.dp), tint = Palette.Mist)
        }
    }
}

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    primary: Boolean = true,
    color: Color = Palette.Moon,
    onClick: () -> Unit,
) {
    val fill = if (primary) Modifier.background(Palette.Action) else Modifier.background(Color.White.copy(alpha = 0.10f))
    Row(
        modifier.alpha(if (enabled) 1f else 0.45f).clip(RoundedCornerShape(50)).then(fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = color)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Type.headline, color = color)
    }
}

@Composable
fun IosSwitch(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val knob by animateDpAsState(if (checked) 22.dp else 2.dp, label = "switch")
    Box(
        Modifier.alpha(if (enabled) 1f else 0.4f).size(51.dp, 31.dp).clip(RoundedCornerShape(50))
            .background(if (checked) Color(0xFF34C759) else Color.White.copy(alpha = 0.18f))
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    ) {
        Box(Modifier.offset(x = knob, y = 2.dp).size(27.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape))
    }
}

@Composable
fun Chip(text: String, color: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text, style = Type.caption, color = color)
    }
}

/** Her voice: a visual-novel bubble with the sharp corner toward her. */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 4.dp, bottomStart = 20.dp)
    Box(modifier.clip(shape).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(text, style = Type.speech, color = Palette.Ink)
    }
}

@Composable
fun EmptyState(mood: Mood, text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        SpeechBubble(text, Modifier.weight(1f).padding(bottom = 36.dp))
        Spacer(Modifier.width(8.dp))
        Mascot(mood, Modifier.width(118.dp))
    }
}

@Composable
fun Line(label: String, value: String, color: Color = Palette.Moon) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = Type.caption, color = Palette.Mist)
        Spacer(Modifier.width(12.dp))
        Text(value, Modifier.weight(1f), style = Type.caption, color = color, textAlign = TextAlign.End)
    }
}

@Composable
fun Note(text: String) {
    Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(16.dp), Palette.Amber.copy(alpha = 0.10f)).padding(12.dp)) {
        Text(text, style = Type.caption, color = Palette.Amber)
    }
}

@Composable
fun Busy(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), color = Palette.Amethyst, strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, style = Type.caption, color = Palette.Mist)
    }
}

@Composable
fun Meter(fraction: Float) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f))) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(Palette.Action))
    }
}

@Composable
fun LogCard(lines: List<String>) {
    Column(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp), Color.Black.copy(alpha = 0.28f)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        lines.forEach { Text(it, style = Type.mono, color = Palette.Mist) }
    }
}

enum class Rung { DONE, WAITING, FAILED }

data class Step(val title: String, val detail: String, val state: Rung)

/** From "a file exists" to "the launcher really uses it". Every link is checked on its own. */
@Composable
fun Journey(steps: List<Step>) {
    Group {
        Spacer(Modifier.height(4.dp))
        steps.forEachIndexed { index, step ->
            Row(Modifier.height(IntrinsicSize.Min).padding(horizontal = 14.dp)) {
                Column(Modifier.width(26.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(2.dp).height(9.dp).background(rail(steps.getOrNull(index - 1))))
                    Marker(index + 1, step.state)
                    Box(Modifier.width(2.dp).weight(1f).background(if (index == steps.lastIndex) Color.Transparent else rail(step)))
                }
                Column(Modifier.padding(start = 12.dp, top = 9.dp, bottom = 9.dp)) {
                    Text(step.title, style = Type.headline, color = if (step.state == Rung.WAITING) Palette.Mist else Palette.Moon)
                    Text(step.detail, style = Type.caption, color = Palette.Mist)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun rail(step: Step?): Color = when {
    step == null -> Color.Transparent
    step.state == Rung.DONE -> Palette.Mint.copy(alpha = 0.6f)
    else -> Color.White.copy(alpha = 0.12f)
}

@Composable
private fun Marker(number: Int, state: Rung) {
    val fill = when (state) {
        Rung.DONE -> Palette.Mint
        Rung.FAILED -> Palette.Rose
        Rung.WAITING -> Color.White.copy(alpha = 0.12f)
    }
    Box(Modifier.size(24.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
        when (state) {
            Rung.DONE -> Icon(Glyph.Check, contentDescription = "done", modifier = Modifier.size(15.dp), tint = Palette.Night)
            Rung.FAILED -> Text("!", style = Type.caption, color = Palette.Night)
            Rung.WAITING -> Text("$number", style = Type.tab, color = Palette.Mist)
        }
    }
}
