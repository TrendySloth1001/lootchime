package app.lootchime.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Phone-shaped (600×900) Steam covers of well-known games, so the app has a background before any
 * store data has loaded. More come from the deals and free games once they arrive.
 */
private val COVER_APPS = listOf(
    "1091500", "1245620", "1174180", "292030", "1086940", "1145360", "413150", "367520",
    "2050650", "1593500", "814380", "990080", "271590", "2322010", "1817070", "2215430",
)

fun steamCover(appId: String) = "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/$appId/library_600x900_2x.jpg"

val defaultCovers: List<String> = COVER_APPS.map(::steamCover)

/**
 * The background of every screen except a game's own pages: a random game cover that slowly
 * drifts and changes every [hold] ms, under a tint that keeps text readable. A cover that fails
 * to load is skipped.
 */
@Composable
fun AppBackdrop(images: List<String>, modifier: Modifier = Modifier, hold: Long = 18_000, blur: Dp = 28.dp) {
    val page = GroupedList.background
    // Where in the list to start differs each launch; the list itself may grow while shown.
    var index by remember { mutableIntStateOf(Random.nextInt(1_000)) }
    val current = images.takeIf { it.isNotEmpty() }?.let { it[index % it.size] }
    LaunchedEffect(index, images.size) {
        if (images.size < 2) return@LaunchedEffect
        delay(hold)
        index += 1 + Random.nextInt(images.size - 1)
    }
    val drift = rememberInfiniteTransition(label = "drift")
    val zoom by drift.animateFloat(1.05f, 1.15f, infiniteRepeatable(tween(14_000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "zoom")
    val pan by drift.animateFloat(-1f, 1f, infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Reverse), label = "pan")

    Box(modifier.fillMaxSize().background(page)) {
        // Blurred so the cover reads as colour and mood behind the content, never as detail.
        // (Blur needs Android 12; older phones get the tint alone, made a little darker.)
        Crossfade(
            targetState = current,
            animationSpec = tween(1_600),
            label = "cover",
            modifier = Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(blur) else Modifier),
        ) { url ->
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { if (images.size > 1) index++ },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan * size.width * 0.03f
                        },
                )
            }
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.12f else 0.3f)))
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.25f to page.copy(alpha = 0.55f),
                        0.6f to page.copy(alpha = 0.68f),
                        1f to page.copy(alpha = 0.8f),
                    ),
                ),
        )
    }
}
