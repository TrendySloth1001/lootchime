@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.lootchime.ui.details

import app.lootchime.ui.components.HugeIcons
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import app.lootchime.ui.components.LocalGlass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lootchime.data.model.GameDetails
import app.lootchime.data.model.Video
import app.lootchime.ui.components.GroupedList
import coil.compose.AsyncImage

/** Pages that open on top of the game page. */
enum class DetailPage { About, Gallery, Reviews, News }

/** A full page with its own top bar and back button, used for About and Gallery. */
@Composable
internal fun SubPage(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    BackHandler(onBack = onBack)
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    // A game's own pages keep its screenshots behind them, blurred for reading.
    Box(Modifier.fillMaxSize()) {
    GalleryBackdrop(LocalGameImages.current, scrolled = 1f)
    CompositionLocalProvider(LocalGlass provides true) {
    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            // Solid behind the title, fading out below it, so the list never shows through the words.
            val bar = GroupedList.background
            Box(
                Modifier
                    .background(Brush.verticalGradient(0f to bar, 0.78f to bar, 1f to bar.copy(alpha = 0f)))
                    .padding(bottom = 20.dp),
            ) {
            TopAppBar(
                title = {
                    Column {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        subtitle?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(HugeIcons.ArrowLeft01, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                ),
                scrollBehavior = scroll,
            )
            }
        },
    ) { content(it) }
    }
    }
}

/** The pictures behind a game's pages: its screenshots, set by the game page. */
val LocalGameImages = androidx.compose.runtime.compositionLocalOf { emptyList<String>() }

private val bottomInset @Composable get() = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** The whole store description, with genres and features, on its own page. */
@Composable
fun AboutPage(d: GameDetails, fallback: String?, onBack: () -> Unit) {
    val text = (d.aboutHtml ?: d.shortDescription ?: fallback)?.let { html(it) }
    SubPage("About this game", d.name, onBack) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = bottomInset + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (d.genres.isNotEmpty()) item { TagRow(d.genres, MaterialTheme.colorScheme.secondaryContainer) }
            text?.let {
                item {
                    Surface(shape = RoundedCornerShape(24.dp), color = GroupedList.itemColor) {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            }
            if (d.features.isNotEmpty()) {
                item {
                    Text(
                        "Features",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp),
                    )
                }
                item { TagRow(d.features, GroupedList.itemColor) }
            }
        }
    }
}

@Composable
private fun TagRow(tags: List<String>, color: Color) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach {
            Surface(shape = CircleShape, color = color) {
                Text(it, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
}

/** Every trailer and screenshot: videos full width on top, screenshots in a two-column grid. */
@Composable
fun GalleryPage(d: GameDetails, onBack: () -> Unit, onPlay: (Video) -> Unit, onView: (Int) -> Unit) {
    val counts = listOfNotNull(
        d.videos.size.takeIf { it > 0 }?.let { "$it video" + if (it > 1) "s" else "" },
        d.screenshots.size.takeIf { it > 0 }?.let { "$it screenshot" + if (it > 1) "s" else "" },
    ).joinToString(" · ")
    SubPage(d.name, counts.ifBlank { null }, onBack) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = bottomInset + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (d.videos.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { GalleryHeader("Videos") }
                // The main trailer full width, the rest two to a row.
                val videos = d.videos.sortedByDescending { it.highlight }
                items(videos.take(1), span = { GridItemSpan(maxLineSpan) }) { v ->
                    VideoTile(v, Modifier.fillMaxWidth()) { onPlay(v) }
                }
                items(videos.drop(1)) { v -> VideoTile(v, Modifier.fillMaxWidth(), compact = true) { onPlay(v) } }
            }
            if (d.screenshots.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { GalleryHeader("Screenshots") }
                itemsIndexed(d.screenshots) { i, shot ->
                    AsyncImage(
                        model = shot.thumb,
                        contentDescription = "Screenshot ${i + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onView(i) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
    )
}

/** A trailer's thumbnail with a play button and its name. Used in the carousel and the gallery. */
@Composable
fun VideoTile(v: Video, modifier: Modifier, compact: Boolean = false, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(if (compact) 14.dp else 20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(model = v.thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.65f))),
        )
        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.92f), contentColor = Color.Black) {
            Icon(
                HugeIcons.Play,
                contentDescription = "Play ${v.name}",
                modifier = Modifier.padding(if (compact) 8.dp else 12.dp).size(if (compact) 20.dp else 32.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 8.dp else 12.dp),
        ) {
            Text(
                // Compact tiles drop the repeated game name: "Game – Launch Trailer" → "Launch Trailer".
                if (compact) v.name.substringAfterLast(" - ").substringAfterLast(" – ") else v.name,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
