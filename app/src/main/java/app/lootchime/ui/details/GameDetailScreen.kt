@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.lootchime.ui.details

import app.lootchime.ui.components.HugeIcons
import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import app.lootchime.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.lootchime.data.model.GameDetails
import app.lootchime.data.model.GameExtras
import app.lootchime.data.model.Offer
import app.lootchime.data.model.OfferKind
import app.lootchime.data.model.Video
import app.lootchime.data.model.WatchedGame
import app.lootchime.data.remote.PriceLog
import app.lootchime.data.remote.GameDetailsApi
import app.lootchime.ui.Loadable
import app.lootchime.ui.components.GroupedList
import app.lootchime.ui.components.LocalGlass
import app.lootchime.ui.components.RemindSheet
import app.lootchime.ui.components.money
import app.lootchime.ui.components.reminderNote
import app.lootchime.ui.components.reminderTitle
import app.lootchime.ui.components.timingText
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch

@Composable
fun GameDetailScreen(
    offer: Offer,
    state: Loadable<GameDetails?>,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenWith: (String) -> Unit,
    onRemind: (String, String, Long, String?) -> Unit,
    claimed: Boolean,
    onClaimedChange: (Boolean) -> Unit,
    onClaimStarted: () -> Unit,
    watchedGame: (String?) -> WatchedGame?,
    onWatch: (gameId: String, steamAppId: String?, targetUsd: Double?) -> Unit,
    onUnwatch: (String) -> Unit,
    extras: GameExtras?,
    priceLog: PriceLog? = null,
    fullHistory: Boolean = false,
    onOpenSimilar: (appId: String, image: String) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var watchSheet by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val d = state.data
    val title = d?.name ?: GameDetailsApi.cleanTitle(offer.title)
    var remind by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Int?>(null) }
    var page by remember { mutableStateOf<DetailPage?>(null) }
    var playing by remember { mutableStateOf<Video?>(null) }
    val listState = rememberLazyListState()
    val heroHeight = (LocalConfiguration.current.screenHeightDp * 0.56f).dp.coerceIn(360.dp, 600.dp)

    // How far the page has scrolled past a point, as 0..1 over [length].
    fun progress(from: Dp, length: Dp = 48.dp) =
        if (listState.firstVisibleItemIndex > 0) 1f
        else with(density) { ((listState.firstVisibleItemScrollOffset - from.toPx()) / length.toPx()).coerceIn(0f, 1f) }

    // The bar turns solid just before the big title reaches it; its own title appears once the big one is under it.
    val solid by remember { derivedStateOf { progress(heroHeight - 360.dp) } }
    // 0 at the top, 1 once the header has scrolled away: the backdrop blurs and darkens with it.
    val scrolled by remember { derivedStateOf { progress(0.dp, heroHeight * 0.8f) } }
    val backdrop = remember(d, offer) {
        // Only in-game screenshots; key art is a fallback for games without any.
        d?.screenshots?.map { it.full }.orEmpty()
            .ifEmpty { listOfNotNull(d?.heroImage, d?.headerImage, offer.imageUrl) }
            .distinct()
    }
    val titleShown by remember { derivedStateOf { progress(heroHeight - 250.dp) } }
    StatusBarIcons(overImage = (solid < 0.5f && page == null) || viewing != null || playing != null)

    Scaffold(
        containerColor = GroupedList.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding()) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            GalleryBackdrop(backdrop, scrolled)
            CompositionLocalProvider(LocalGlass provides true) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                ),
            ) {
                item { HeroHeader(offer, d, title, heroHeight) }
                item {
                    val gameId = offer.cheapSharkGameId ?: d?.cheapSharkGameId
                    ActionRow(
                        offer = offer,
                        onGet = { onClaimStarted(); onOpen(offer.url) },
                        onRemind = { remind = true },
                        onShare = { share(context, offer) },
                        claimed = claimed,
                        onClaimedChange = onClaimedChange,
                        watching = watchedGame(gameId) != null,
                        onWatch = if (gameId != null) ({ watchSheet = true }) else null,
                    )
                }
                liveStatsSection(extras)
                if (state.loading) item {
                    LinearProgressIndicator(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 8.dp),
                    )
                }
                if (d != null) {
                    ratingsSection(withReviewScore(d, extras))
                    platformsSection(offer, d)
                    mediaSection(d, onPlay = { playing = it }, onView = { viewing = it }, onSeeAll = { page = DetailPage.Gallery })
                    reviewsSection(extras, onOpen, onSeeAll = { page = DetailPage.Reviews })
                    aboutSection(offer, d, onMore = { page = DetailPage.About })
                    claimSection(offer)
                    watchOnlineSection(title, onOpen)
                    newsSection(extras, d?.headerImage ?: offer.imageUrl, onOpen, onSeeAll = { page = DetailPage.News })
                    requirementsSection(d)
                    val watchId = offer.cheapSharkGameId ?: d.cheapSharkGameId
                    priceHistorySection(d, watchedGame(watchId), priceLog, canWatch = watchId != null, fullHistory = fullHistory, onEdit = { watchSheet = true })
                    pricesSection(context, d, onOpen)
                    infoSection(d, onOpen)
                    similarSection(extras, onOpenSimilar)
                    if (d.steamAppId == null && !state.loading) item {
                        Note("We couldn't find this game on Steam, so ratings, screenshots and system requirements aren't available.")
                    }
                } else {
                    claimSection(offer)
                    if (state.error != null) item { Note("Couldn't load details: ${state.error}") }
                }
                item {
                    Text(
                        "Game info from Steam. Prices and ratings from CheapShark. Giveaways from Epic Games Store and GamerPower.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            }
            DetailTopBar(
                title, solid, titleShown, onBack,
                onOpenWith = { onOpenWith(offer.url) },
                onCopyLink = {
                    clipboard.setText(AnnotatedString(offer.url))
                    scope.launch { snackbar.showSnackbar("Link copied") }
                },
            )
        }
    }

    if (remind) {
        RemindSheet(offer, onDismiss = { remind = false }, releaseAt = d?.takeIf { it.comingSoon }?.releaseDate?.let(::releaseMorning)) { time ->
            remind = false
            onRemind(reminderTitle(offer), reminderNote(offer), time, offer.url)
        }
    }
    // Sub-pages slide in from the side; the viewer and player sit above them.
    AnimatedContent(
        targetState = page.takeIf { d != null },
        transitionSpec = {
            if (targetState != null) slideInHorizontally { it } togetherWith fadeOut()
            else fadeIn() togetherWith slideOutHorizontally { it }
        },
        label = "subpage",
    ) { p ->
        CompositionLocalProvider(LocalGameImages provides backdrop) {
        when (p) {
            DetailPage.About -> AboutPage(d!!, offer.description) { page = null }
            DetailPage.Gallery -> GalleryPage(d!!, onBack = { page = null }, onPlay = { playing = it }, onView = { viewing = it })
            DetailPage.Reviews -> extras?.let { ReviewsPage(title, it, onOpen) { page = null } } ?: Box(Modifier)
            DetailPage.News -> extras?.let { NewsPage(title, it, d?.headerImage ?: offer.imageUrl, onOpen) { page = null } } ?: Box(Modifier)
            null -> Box(Modifier)
        }
        }
    }
    if (watchSheet) {
        val gameId = offer.cheapSharkGameId ?: d?.cheapSharkGameId
        if (gameId != null) {
            WatchSheet(
                title = title,
                nowPrice = d?.prices?.firstOrNull()?.price ?: offer.salePrice,
                lowestEver = d?.lowestEver,
                existing = watchedGame(gameId),
                onDismiss = { watchSheet = false },
                onSave = { watchSheet = false; onWatch(gameId, d?.steamAppId, it) },
                onStop = { watchSheet = false; onUnwatch(gameId) },
            )
        }
    }
    viewing?.let { start -> d?.let { ScreenshotViewer(it.screenshots, start) { viewing = null } } }
    playing?.let { VideoPlayer(it) { playing = null } }
}

/** Full-bleed artwork that fades into the page, with the title, price and countdown on top. */
@Composable
private fun HeroHeader(offer: Offer, d: GameDetails?, title: String, height: Dp) {
    val context = LocalContext.current
    val page = GroupedList.background
    // The artwork itself is the page backdrop (GalleryBackdrop); the header only places the text.
    Box(
        Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val byline = listOfNotNull(
                d?.developers?.firstOrNull(),
                d?.releaseDate?.let {
                    when {
                        !d.comingSoon -> it.takeLast(4)
                        it.startsWith("coming", ignoreCase = true) -> it // Steam often says just "Coming soon"
                        else -> "Coming $it"
                    }
                },
                d?.genres?.take(2)?.takeIf { it.isNotEmpty() }?.joinToString(", "),
            ).joinToString(" · ")
            if (byline.isNotBlank()) {
                Text(
                    byline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            PriceLine(offer, d)
            timingText(context, offer)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (offer.upcoming) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** "$14.99 → Free  -100%" */
@Composable
private fun PriceLine(offer: Offer, d: GameDetails?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        offer.normalPrice?.let {
            Text(
                money(it),
                style = MaterialTheme.typography.titleMedium,
                textDecoration = TextDecoration.LineThrough,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                HugeIcons.ArrowRight01,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(18.dp),
            )
        }
        Text(
            (offer.salePrice ?: d?.steamPrice)?.let { money(it) } ?: "",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        offer.savingsPercent?.takeIf { it > 0 }?.let {
            Spacer(Modifier.width(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "-$it%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/**
 * One clear main action, with the secondary ones as quiet round buttons beside it:
 * remind, then "claimed" for free games or "watch" for deals, then share.
 */
@Composable
private fun ActionRow(
    offer: Offer,
    onGet: () -> Unit,
    onRemind: () -> Unit,
    onShare: () -> Unit,
    claimed: Boolean,
    onClaimedChange: (Boolean) -> Unit,
    watching: Boolean,
    onWatch: (() -> Unit)?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Button(
            onClick = onGet,
            contentPadding = PaddingValues(horizontal = 20.dp),
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
        ) {
            Icon(HugeIcons.Gift, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                when {
                    offer.kind == OfferKind.FREE -> "Claim"
                    offer.kind == OfferKind.DEAL || (offer.savingsPercent ?: 0) > 0 -> "Get deal"
                    offer.salePrice == "Free" -> "Play free"
                    else -> "View in store"
                },
                style = MaterialTheme.typography.titleSmall,
            )
        }
        RoundAction(HugeIcons.BellPlus, "Remind me", onClick = onRemind)
        if (offer.kind == OfferKind.FREE) {
            RoundAction(
                if (claimed) HugeIcons.CheckmarkCircle02 else HugeIcons.CheckmarkCircle02,
                if (claimed) "Claimed, tap to undo" else "Mark as claimed",
                active = claimed,
                onClick = { onClaimedChange(!claimed) },
            )
        } else if (onWatch != null) {
            RoundAction(
                if (watching) HugeIcons.View else HugeIcons.View,
                if (watching) "Watching price" else "Watch price",
                active = watching,
                onClick = onWatch,
            )
        }
        RoundAction(HugeIcons.Share08, "Share", onClick = onShare)
    }
}

/** A round icon button; [active] fills it with the accent colour. */
@Composable
private fun RoundAction(icon: ImageVector, description: String, active: Boolean = false, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            // Stays visible over bright artwork, unlike the see-through section surfaces.
            containerColor = if (active) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f),
            contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.size(56.dp),
    ) {
        Icon(icon, contentDescription = description)
    }
}

/** Back button floating over the artwork; becomes a solid bar with the title as the page scrolls. */
@Composable
private fun DetailTopBar(
    title: String,
    solid: Float,
    titleAlpha: Float,
    onBack: () -> Unit,
    onOpenWith: () -> Unit,
    onCopyLink: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val buttonColors = IconButtonDefaults.iconButtonColors(
        containerColor = Color.Black.copy(alpha = 0.35f * (1 - solid)),
        contentColor = lerp(Color.White, MaterialTheme.colorScheme.onSurface, solid),
    )
    val bar = GroupedList.background
    val onBar = MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    // Near-solid behind the title so text scrolling under it can't show through,
                    // then a soft fade into the page below.
                    0f to bar.copy(alpha = solid),
                    0.72f to bar.copy(alpha = solid),
                    1f to bar.copy(alpha = 0f),
                ),
            )
            .statusBarsPadding()
            .padding(bottom = 32.dp)
            .height(64.dp)
            .padding(horizontal = 8.dp),
    ) {
        IconButton(onClick = onBack, colors = buttonColors) {
            Icon(HugeIcons.ArrowLeft01, contentDescription = "Back")
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = onBar.copy(alpha = titleAlpha),
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, end = 8.dp),
        )
        Box {
            IconButton(onClick = { menu = true }, colors = buttonColors) {
                Icon(HugeIcons.MoreVertical, contentDescription = "More options")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Open with…") },
                    leadingIcon = { Icon(HugeIcons.Browser, contentDescription = null) },
                    onClick = { menu = false; onOpenWith() },
                )
                DropdownMenuItem(
                    text = { Text("Copy link") },
                    leadingIcon = { Icon(HugeIcons.Link01, contentDescription = null) },
                    onClick = { menu = false; onCopyLink() },
                )
            }
        }
    }
}

/** Light status-bar icons while they sit on the artwork; back to normal when leaving the page. */
@Composable
private fun StatusBarIcons(overImage: Boolean) {
    val view = LocalView.current
    val dark = isSystemInDarkTheme()
    DisposableEffect(overImage, dark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = !dark && !overImage
        onDispose { controller?.isAppearanceLightStatusBars = !dark }
    }
}

private fun share(context: Context, offer: Offer) {
    val text = buildString {
        append(GameDetailsApi.cleanTitle(offer.title))
        append(" — ")
        append(if (offer.kind == OfferKind.FREE) "free on ${offer.platforms.joinToString(", ")}" else "${offer.salePrice} on ${offer.source}")
        append("\n").append(offer.url)
        append("\n\nFound with LootChime")
    }
    context.startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
    )
}

/** 10:00 local time on a Steam release date such as "Feb 8, 2027" or "8 Feb, 2027"; null for "Q1 2027" or "Coming soon". */
internal fun releaseMorning(date: String): Long? {
    val clean = date.replace(",", "").trim()
    return listOf("MMM d yyyy", "d MMM yyyy", "MMMM d yyyy", "d MMMM yyyy").firstNotNullOfOrNull { pattern ->
        runCatching {
            java.time.LocalDate.parse(clean, java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.ENGLISH))
                .atTime(10, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
    }
}

/** A game opened from "More like this" has no Steam score from a list row; use the loaded reviews. */
private fun withReviewScore(d: GameDetails, e: GameExtras?): GameDetails {
    if (d.steamRatingText != null || e?.reviewSummary == null) return d
    val total = (e.positive ?: 0) + (e.negative ?: 0)
    if (total == 0) return d
    return d.copy(
        steamRatingText = e.reviewSummary,
        steamRatingPercent = (e.positive ?: 0) * 100 / total,
        steamRatingCount = total,
    )
}
