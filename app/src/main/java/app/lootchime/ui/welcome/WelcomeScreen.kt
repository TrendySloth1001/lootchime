package app.lootchime.ui.welcome

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lootchime.ui.components.AppLogo
import app.lootchime.ui.components.Developer
import app.lootchime.ui.components.HugeIcons
import app.lootchime.ui.components.Icon
import app.lootchime.ui.components.defaultCovers
import coil.compose.AsyncImage

/**
 * The first thing a new user sees, on one screen with no scrolling: a fan of game covers, the
 * name and promise, and a single acknowledgement before "Get started". [review] (from About)
 * shows it again with a plain "Done".
 */
@Composable
fun WelcomeScreen(onDone: () -> Unit, review: Boolean = false) {
    var agreed by rememberSaveable { mutableStateOf(review) }
    val covers = remember { defaultCovers.shuffled().take(3) }
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val page = MaterialTheme.colorScheme.surface

    Box(
        Modifier
            .fillMaxSize()
            // Darker toward the bottom, where the text sits.
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to page.copy(alpha = 0.35f), 1f to page.copy(alpha = 0.92f))),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The covers take whatever height is left, so everything fits on any phone.
            CoverFan(covers, Modifier.weight(1f).fillMaxWidth())

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = intro.value
                    translationY = (1 - intro.value) * 40f
                },
            ) {
                Text(
                    "LootChime",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Every free game and price drop,\nthe moment it happens.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    Feature(HugeIcons.Gift, "Free games")
                    Feature(HugeIcons.Tag01, "PC deals")
                    Feature(HugeIcons.Notification01, "Price alerts")
                }
            }

            Spacer(Modifier.height(30.dp))
            if (!review) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .toggleable(agreed, role = Role.Checkbox) { agreed = it }
                        .padding(vertical = 4.dp),
                ) {
                    Checkbox(checked = agreed, onCheckedChange = null, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "I understand LootChime is independent and not affiliated with any store, prices can change, " +
                            "and my data stays on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
            Button(
                onClick = onDone,
                enabled = agreed,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(if (review) "Done" else "Get started", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "by @${Developer.GITHUB}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** Three covers fanned out like a hand of cards, held still, with the app icon in front. */
@Composable
private fun CoverFan(covers: List<String>, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val h = (maxHeight * 0.72f).coerceAtMost(maxWidth * 0.78f).coerceAtMost(320.dp)
        val w = h * (2f / 3f)
        // The side cards first, so the middle one sits on top.
        data class Slot(val i: Int, val x: Float, val y: Dp, val angle: Float, val scale: Float, val dim: Float)
        val slots = listOf(
            Slot(0, -0.62f, 18.dp, -9f, 0.86f, 0.25f),
            Slot(2, 0.62f, 18.dp, 9f, 0.86f, 0.25f),
            Slot(1, 0f, 0.dp, 0f, 1f, 0f),
        )
        slots.forEach { s ->
            val url = covers.getOrNull(s.i) ?: return@forEach
            Box(
                Modifier
                    .offset(x = w * s.x, y = s.y)
                    .graphicsLayer {
                        rotationZ = s.angle
                        scaleX = s.scale
                        scaleY = s.scale
                    }
                    .size(w, h)
                    .shadow(24.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp)),
            ) {
                AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (s.dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = s.dim)))
            }
        }
        AppLogo(
            64.dp,
            Modifier
                .align(Alignment.Center)
                .offset(y = h / 2 + 8.dp)
                .shadow(16.dp, RoundedCornerShape(18.dp))
                .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(18.dp)),
        )
    }
}

@Composable
private fun Feature(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}
