package app.lootchime.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Grouped lists in the style of Android's Settings app: items sit in one rounded group,
 * separated by thin gaps, with large corners only at the top and bottom of the group.
 */
/** True where content sits over a picture (the game page), so groups turn translucent. */
val LocalGlass = compositionLocalOf { false }

object GroupedList {
    private val Outer = 24.dp
    private val Inner = 4.dp
    val Gap = 2.dp

    /** Page background behind the groups. */
    val background: Color
        @Composable get() = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.surfaceContainer

    /** Colour of each item in a group; see-through over a picture (see [LocalGlass]). */
    val itemColor: Color
        @Composable get() = (if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainerLowest).let { if (LocalGlass.current) it.copy(alpha = 0.32f) else it }

    /** Item colours for a [ListItem] placed inside a group. */
    val listItemColors
        @Composable get() = ListItemDefaults.colors(containerColor = Color.Transparent)

    fun shape(index: Int, count: Int): Shape {
        val top = if (index == 0) Outer else Inner
        val bottom = if (index == count - 1) Outer else Inner
        return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    }
}

/** One item of a group. [index] and [count] decide which corners are rounded. */
@Composable
fun GroupedItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (LocalGlass.current) {
        // Over artwork: no cards, just rows split by hairlines.
        val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        val m = modifier
            .fillMaxWidth()
            .drawBehind {
                if (index < count - 1) {
                    val inset = 16.dp.toPx()
                    drawLine(divider, Offset(inset, size.height), Offset(size.width - inset, size.height), 1.dp.toPx())
                }
            }
        if (onClick != null) {
            Surface(onClick = onClick, color = Color.Transparent, modifier = m, content = content)
        } else {
            Surface(color = Color.Transparent, modifier = m, content = content)
        }
        return
    }
    val shape = GroupedList.shape(index, count)
    val m = modifier
        .fillMaxWidth()
        .padding(bottom = if (index < count - 1) GroupedList.Gap else 0.dp)
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = GroupedList.itemColor, modifier = m, content = content)
    } else {
        Surface(shape = shape, color = GroupedList.itemColor, modifier = m, content = content)
    }
}

/** A [ListItem] inside a group. */
@Composable
fun GroupedListItem(
    index: Int,
    count: Int,
    headline: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    overline: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    GroupedItem(index, count, modifier, onClick) {
        ListItem(
            headlineContent = headline,
            overlineContent = overline,
            supportingContent = supporting,
            leadingContent = leading,
            trailingContent = trailing,
            colors = GroupedList.listItemColors,
        )
    }
}

/** Small coloured title above a group. */
@Composable
fun GroupHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
    )
}
