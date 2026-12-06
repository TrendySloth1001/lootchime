package app.lootchime.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lootchime.ui.components.AppLogo
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The app's own dark surface, matching the system splash so the hand-off is invisible. */
private val IntroBackground = Color(0xFF120B24)

private const val CARDS = 36
private const val DEAL_MS = 820f // when the last card sets off
private const val FLY_MS = 340f // each card's flight onto the deck
private const val FOLD_AT = 1180f // the deck folds away...
private const val FOLD_MS = 260f
private const val LOGO_AT = 1240f // ...as the logo settles in
private const val LOGO_MS = 380f
private const val EXIT_AT = 1760f
private const val TOTAL_MS = 2000f

private class Card(
    val url: String, val start: Float,
    val fromX: Float, val fromY: Float, val fromRot: Float,
    val dx: Float, val dy: Float, val rot: Float,
)

private fun easeOutCubic(p: Float) = 1f - (1f - p).pow(3)
private fun phase(t: Float, at: Float, length: Float) = ((t - at) / length).coerceIn(0f, 1f)

/**
 * The opening, about two seconds: game covers glide in from every side onto one neat deck,
 * quicker and quicker; the deck folds into the logo, and it all fades into the app.
 * A tap skips it.
 */
@Composable
fun StackIntro(covers: List<String>, onDone: () -> Unit) {
    val latestDone = rememberUpdatedState(onDone)
    val done = { latestDone.value() }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        time.animateTo(TOTAL_MS, tween(TOTAL_MS.toInt(), easing = LinearEasing))
        done()
    }
    val context = LocalContext.current

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { done() } }
            .graphicsLayer { alpha = 1f - phase(time.value, EXIT_AT, TOTAL_MS - EXIT_AT) }
            .background(IntroBackground),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val reach = with(density) { hypot(maxWidth.toPx(), maxHeight.toPx()) } * 0.34f
        val jitter = with(density) { 5.dp.toPx() }
        val cards = remember(covers, reach) {
            val rnd = Random(11)
            List(CARDS) { i ->
                // Evenly around the compass, nudged a little, so cards arrive from every side.
                val angle = (i * 137.5f + rnd.nextFloat() * 20f) * (PI.toFloat() / 180f)
                val rot = (rnd.nextFloat() - 0.5f) * 7f
                Card(
                    url = covers.getOrElse(i % covers.size.coerceAtLeast(1)) { "" },
                    // The gaps between cards shrink, so the dealing speeds up.
                    start = DEAL_MS * (i / CARDS.toFloat()).pow(0.55f),
                    fromX = cos(angle) * reach,
                    fromY = sin(angle) * reach,
                    fromRot = rot + (rnd.nextFloat() - 0.5f) * 30f,
                    dx = (rnd.nextFloat() - 0.5f) * 2 * jitter,
                    dy = (rnd.nextFloat() - 0.5f) * 2 * jitter,
                    rot = rot,
                )
            }
        }
        val shape = RoundedCornerShape(14.dp)
        val elevation = with(density) { 10.dp.toPx() }

        // The deck, one layer so it can fold away as a whole.
        Box(
            Modifier.graphicsLayer {
                val e = phase(time.value, FOLD_AT, FOLD_MS).let { it * it }
                scaleX = 1f - 0.35f * e
                scaleY = 1f - 0.35f * e
                alpha = 1f - e
            },
            contentAlignment = Alignment.Center,
        ) {
            cards.forEach { c ->
                Box(
                    Modifier
                        .size(150.dp, 225.dp)
                        .graphicsLayer {
                            val t = time.value
                            if (t < c.start) {
                                alpha = 0f
                                return@graphicsLayer
                            }
                            val e = easeOutCubic(phase(t, c.start, FLY_MS))
                            translationX = c.fromX + (c.dx - c.fromX) * e
                            translationY = c.fromY + (c.dy - c.fromY) * e
                            rotationZ = c.fromRot + (c.rot - c.fromRot) * e
                            val s = 1.08f - 0.08f * e
                            scaleX = s
                            scaleY = s
                            alpha = ((e - 0.05f) * 3f).coerceIn(0f, 1f)
                            this.shape = shape
                            clip = true
                            shadowElevation = elevation
                        }
                        .background(Color(0xFF221A38)),
                ) {
                    AsyncImage(
                        model = remember(c.url) { ImageRequest.Builder(context).data(c.url).size(300, 450).build() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // The logo and wordmark.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppLogo(
                96.dp,
                Modifier.graphicsLayer {
                    val e = easeOutCubic(phase(time.value, LOGO_AT, LOGO_MS))
                    alpha = e
                    scaleX = 0.88f + 0.12f * e
                    scaleY = 0.88f + 0.12f * e
                },
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "LootChime",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                modifier = Modifier.graphicsLayer {
                    val e = easeOutCubic(phase(time.value, LOGO_AT + 120f, LOGO_MS))
                    alpha = e * 0.92f
                    translationY = (1f - e) * 14f
                },
            )
        }
    }
}
