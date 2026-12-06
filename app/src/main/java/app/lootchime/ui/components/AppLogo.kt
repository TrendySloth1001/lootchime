package app.lootchime.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import app.lootchime.R

/** The launcher icon, drawn from its two layers (an adaptive icon can't be drawn directly). */
@Composable
fun AppLogo(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.28f))) {
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = "LootChime", modifier = Modifier.fillMaxSize().scale(1.5f))
    }
}

/** "1.1 (2)": the installed version name and build number. */
fun appVersion(context: Context): String = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    "${info.versionName} (${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)})"
}.getOrDefault("")

/** The developer's GitHub account, shown in About and on the welcome page. */
object Developer {
    const val GITHUB = "TrendySloth1001"
    const val GITHUB_URL = "https://github.com/$GITHUB"
}
