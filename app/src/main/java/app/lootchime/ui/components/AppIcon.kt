package app.lootchime.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** The app's icon size where a call doesn't set one: Material's standard 24 dp. */
val LocalIconSize = compositionLocalOf { 24.dp }

/** Icons in filter chips. */
val ChipIconSize = 18.dp

/**
 * Material's icon at the app's size. A size in [modifier] still wins: the default comes after it,
 * and a size modifier can't grow past the constraints an earlier one set.
 */
@Composable
fun Icon(imageVector: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    androidx.compose.material3.Icon(imageVector, contentDescription, modifier.then(Modifier.size(LocalIconSize.current)), tint)
}

@Composable
fun Icon(painter: Painter, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    androidx.compose.material3.Icon(painter, contentDescription, modifier.then(Modifier.size(LocalIconSize.current)), tint)
}
