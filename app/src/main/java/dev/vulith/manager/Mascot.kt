package dev.vulith.manager

import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay
import kotlin.random.Random

enum class Mood(val badge: Int?, val happyEyes: Boolean = false) {
    IDLE(null),
    HAPPY(R.drawable.fx_sparkle, true),
    WELCOME(R.drawable.fx_heart, true),
    CURIOUS(R.drawable.fx_question),
    ALERT(R.drawable.fx_exclaim),
    SAD(R.drawable.fx_brokenheart),
    BUSY(R.drawable.fx_squiggle),
}

/** Layered bitmaps and a timer: she blinks without a render loop, and stays still if animations are off. */
@Composable
fun Mascot(mood: Mood, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    var blinking by remember { mutableStateOf(false) }
    LaunchedEffect(animate) {
        while (animate) {
            delay(2600L + Random.nextLong(2800L))
            blinking = true
            delay(130L)
            blinking = false
        }
    }
    val eyes = when {
        blinking -> R.drawable.mascot_eyes_blink
        mood.happyEyes -> R.drawable.mascot_eyes_happy
        else -> R.drawable.mascot_eyes_open
    }
    Box(modifier.aspectRatio(631f / 900f)) {
        Image(painterResource(R.drawable.mascot_base), "VULITH mascot", Modifier.fillMaxSize())
        Image(painterResource(eyes), null, Modifier.fillMaxSize())
        mood.badge?.let {
            Image(painterResource(it), null, Modifier.align(Alignment.TopEnd).fillMaxWidth(0.24f).aspectRatio(1f))
        }
    }
}
