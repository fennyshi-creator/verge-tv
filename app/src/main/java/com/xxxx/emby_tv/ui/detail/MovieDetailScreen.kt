package com.xxxx.emby_tv.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import com.xxxx.emby_tv.R
import com.xxxx.emby_tv.Utils
import com.xxxx.emby_tv.data.model.BaseItemDto
import com.xxxx.emby_tv.data.model.MediaSourceInfoDto
import com.xxxx.emby_tv.data.model.PersonInfo
import com.xxxx.emby_tv.ui.home.ArtRole
import com.xxxx.emby_tv.ui.motion.Motion
import com.xxxx.emby_tv.ui.motion.TvFocusHighlight
import com.xxxx.emby_tv.ui.motion.tvFocusLift
import com.xxxx.emby_tv.ui.home.HomeImage
import com.xxxx.emby_tv.ui.home.HomeStyle
import com.xxxx.emby_tv.ui.home.HomeText
import com.xxxx.emby_tv.ui.focus.ProvideTvBringIntoView
import com.xxxx.emby_tv.ui.focus.navigationSound
import com.xxxx.emby_tv.ui.focus.playNavigationSound
import com.xxxx.emby_tv.ui.focus.TvBringIntoView
import com.xxxx.emby_tv.ui.home.LocalArtworkSoften
import com.xxxx.emby_tv.ui.home.LocalHomeFont
import com.xxxx.emby_tv.ui.viewmodel.DetailViewModel
import com.xxxx.emby_tv.data.local.PreferencesManager
import com.xxxx.emby_tv.util.EmbyPresentation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.math.min
import kotlin.math.roundToInt

enum class DetailFocus { Play, Version, Cast, Similar }

@Composable
fun MovieDetailConnected(
    detailViewModel: DetailViewModel,
    serverUrl: String,
    apiKey: String = "",
    openedId: String = "",
    onPlay: (item: BaseItemDto, sourceId: String?, fromStart: Boolean) -> Unit,
    onOpenSimilar: (BaseItemDto) -> Unit,
    onOpenPerson: (String) -> Unit = {},
) {
    val item = detailViewModel.mediaInfo?.takeIf { openedId.isBlank() || it.id == openedId }
        ?: DetailPreviewStore.seed(openedId).takeIf { openedId.isNotBlank() }
        ?: detailViewModel.mediaInfo
        ?: return
    LaunchedEffect(item.id) {
        item.id?.let { detailViewModel.loadMovieExtras(it) }
    }
    val userId = com.xxxx.emby_tv.data.repository.EmbyRepository.getInstance(
        androidx.compose.ui.platform.LocalContext.current,
    ).userId
    // Reading the tick recomposes after a saved catalog is restored.
    val slots = if (detailViewModel.collectionCacheTick < 0) {
        emptyList()
    } else {
        DetailPreviewStore.slotsFor(serverUrl, userId, item, detailViewModel.collections)
    }
    MovieDetailPage(
        item = item,
        similar = detailViewModel.similarItems,
        collections = detailViewModel.collections,
        collectionSlots = slots,
        awaitingCopy = !detailViewModel.detailSettled && item.overview.isNullOrBlank(),
        serverUrl = serverUrl,
        apiKey = apiKey,
        onPlay = { sourceId, fromStart -> onPlay(item, sourceId, fromStart) },
        onToggleFavorite = {
            val id = item.id ?: return@MovieDetailPage
            detailViewModel.toggleFavorite(id, item.userData?.isFavorite != true)
        },
        onTogglePlayed = {
            val id = item.id ?: return@MovieDetailPage
            detailViewModel.togglePlayed(id, item.userData?.played != true)
        },
        onOpenSimilar = onOpenSimilar,
        onOpenPerson = onOpenPerson,
    )
}

@Composable
fun MovieDetailPage(
    item: BaseItemDto,
    similar: List<BaseItemDto>,
    collections: List<Pair<BaseItemDto, List<BaseItemDto>>> = emptyList(),
    collectionSlots: List<com.xxxx.emby_tv.util.DetailAhead.Slot>? = null,
    awaitingCopy: Boolean = false,
    serverUrl: String,
    apiKey: String = "",
    onPlay: (String?, Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePlayed: () -> Unit,
    onOpenSimilar: (BaseItemDto) -> Unit,
    onOpenPerson: (String) -> Unit = {},
    scrollOffset: Dp = 0.dp,
    forceFocus: DetailFocus? = null,
    requestInitialFocus: Boolean = true,
    fontFamily: FontFamily = FontFamily.Default,
    modifier: Modifier = Modifier,
) {
    val playFocus = remember { FocusRequester() }
    val castFocus = remember { FocusRequester() }
    val similarFocus = remember { FocusRequester() }
    val boundCollections = if (collectionSlots != null) {
        collectionSlots.map { slot ->
            BaseItemDto(id = slot.boxId, name = slot.title, type = "BoxSet") to slot.works
        }
    } else {
        EmbyPresentation.visibleCollectionRows(collections).map { it.first to it.second as List<BaseItemDto>? }
    }
    val boxFocus = remember { mutableMapOf<String, FocusRequester>() }
    fun focusFor(id: String): FocusRequester = boxFocus.getOrPut(id) { FocusRequester() }
    val people = item.people.orEmpty().filter { it.name?.isNotBlank() == true }
    var castReturn by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    val castIndex = people.indexOfFirst { it.id != null && it.id == castReturn }.coerceAtLeast(0)
    LaunchedEffect(requestInitialFocus, item.id) {
        if (!requestInitialFocus) return@LaunchedEffect
        yield()
        try {
            if (castReturn != null) castFocus.requestFocus() else playFocus.requestFocus()
        } catch (_: IllegalStateException) {
        }
    }
    val backdrop = if (serverUrl.isBlank()) "" else Utils.getBackdropUrl(serverUrl, item, 1920)
    val backdropContext = LocalContext.current
    LaunchedEffect(backdrop) {
        if (backdrop.isBlank()) return@LaunchedEffect
        com.xxxx.emby_tv.ui.home.ArtworkPrefetch.enqueueBackdrops(backdropContext, listOf(backdrop))
    }
    val blurForLower = forceFocus == DetailFocus.Cast || forceFocus == DetailFocus.Similar
    var blurBackdrop by remember(item.id) { mutableStateOf(blurForLower) }
    val scrollState = rememberScrollState()
    val stage = com.xxxx.emby_tv.ui.motion.rememberStageScroll(scrollState)
    var focusKey by remember(item.id) { mutableStateOf("hero") }
    val focusIndex = when {
        focusKey == "hero" -> 0
        focusKey == "cast" -> 1
        focusKey == "similar" -> 2 + boundCollections.size
        focusKey.startsWith("box:") -> {
            val at = boundCollections.indexOfFirst { it.first.id == focusKey.removePrefix("box:") }
            if (at < 0) -1 else 2 + at
        }
        else -> -1
    }
    com.xxxx.emby_tv.ui.motion.HoldStageWhenRowsArrive(
        scroll = scrollState,
        stage = stage,
        token = boundCollections.joinToString { it.first.id.orEmpty() },
        focusKey = focusKey,
        focusIndex = focusIndex,
    )
    fun revealHero() {
        castReturn = null
        focusKey = "hero"
        blurBackdrop = false
        stage.dock(0)
    }
    fun dockRow(index: Int) {
        blurBackdrop = index > 0
        stage.dock(index)
    }
    val dim by animateFloatAsState(if (blurBackdrop) 0.18f else 0f, com.xxxx.emby_tv.ui.motion.Motion.fade(), label = "backdrop-dim")
    val sources = item.mediaSources.orEmpty()
    val sourcePreference = remember {
        runCatching { PreferencesManager(backdropContext).sourcePreference }.getOrDefault(0)
    }
    var versionMenu by remember(item.id) { mutableStateOf(false) }
    var versionIndex by remember(item.id, sources.joinToString { it.id.orEmpty() }, sourcePreference) {
        mutableIntStateOf(EmbyPresentation.defaultSourceIndex(sources, sourcePreference))
    }
    val selectedSource = sources.getOrNull(versionIndex)
    var artWash by remember(item.id) { mutableStateOf<String?>(null) }
    BackHandler(enabled = versionMenu) { versionMenu = false }
    CompositionLocalProvider(LocalHomeFont provides fontFamily) {
        com.xxxx.emby_tv.ui.motion.ProvideStageScroll {
        BoxWithConstraints(
            modifier
                .fillMaxSize()
                .background(Color(0xFF100E0C))
                .clipToBounds(),
        ) {
            CompositionLocalProvider(LocalArtworkSoften provides blurBackdrop) {
                HomeImage(
                    itemId = item.id,
                    fallbackArtId = null,
                    url = backdrop,
                    role = ArtRole.Backdrop,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (dim > 0.01f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(dim)))
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to Color.Black.copy(0.72f),
                            0.42f to Color.Black.copy(0.28f),
                            1f to Color.Transparent,
                        )
                    ),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFF100E0C).copy(0.92f)),
                        )
                    ),
            )
            val viewport = maxHeight
            stage.stagePx = (constraints.maxHeight * 0.08f).toInt().coerceIn(
                with(LocalDensity.current) { 36.dp.roundToPx() },
                with(LocalDensity.current) { 84.dp.roundToPx() },
            )
            val peekPx = with(LocalDensity.current) { com.xxxx.emby_tv.ui.motion.StageDock.CAST_HEAD_PEEK_DP.dp.roundToPx() }
            val heroHeight = with(LocalDensity.current) {
                com.xxxx.emby_tv.ui.motion.StageDock.heroBlockPx(constraints.maxHeight, peekPx).toDp()
            }
            var columnRoot by remember { mutableIntStateOf(0) }
            com.xxxx.emby_tv.ui.home.AmbientWash(
                url = artWash,
                strength = com.xxxx.emby_tv.ui.home.ArtworkWash.strength(
                    onHero = !blurBackdrop,
                    hasArtwork = !artWash.isNullOrBlank(),
                ),
                modifier = Modifier.fillMaxSize(),
            )
            val stageSpacer = with(LocalDensity.current) {
                com.xxxx.emby_tv.ui.motion.StageDock.bottomSpacer(constraints.maxHeight, stage.stagePx).toDp()
            }
            val titleStart = viewport * 0.35f
            val buttonBottom = viewport * 0.79f
            val actionHeight = 52.dp
            var titleHeight by remember(item.id) { mutableStateOf(170.dp) }
            val density = LocalDensity.current
            val beforeButtons = (buttonBottom - actionHeight - titleStart - titleHeight).coerceAtLeast(8.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { columnRoot = it.positionInRoot().y.toInt() }
                    .verticalScroll(scrollState, enabled = scrollOffset == 0.dp)
                    .offset(y = scrollOffset)
                    .padding(bottom = 28.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(if (scrollOffset == 0.dp) heroHeight else titleStart + beforeButtons + 220.dp)
                        .onGloballyPositioned {
                            val y = (it.positionInRoot().y - columnRoot + scrollState.value).toInt()
                            stage.record(0, y)
                        },
                ) {
                Column(Modifier.align(Alignment.BottomStart).padding(bottom = 12.dp)) {
                TitleBlockSpaced(
                    item,
                    serverUrl,
                    selectedSource,
                    Modifier
                        .padding(horizontal = 48.dp)
                        .onSizeChanged { titleHeight = with(density) { it.height.toDp() } },
                    awaitingCopy = awaitingCopy,
                )
                Spacer(Modifier.height(18.dp))
                ActionRow(
                    item = item,
                    focusRequester = playFocus,
                    down = if (people.isNotEmpty()) castFocus else boundCollections.firstOrNull()?.first?.id?.let { focusFor(it) }
                        ?: if (similar.isNotEmpty()) similarFocus else null,
                    forceFocused = forceFocus == DetailFocus.Play || forceFocus == DetailFocus.Version,
                    initialSlot = if (forceFocus == DetailFocus.Version) 1 else 0,
                    versionIndex = versionIndex,
                    onVersionIndex = { versionIndex = it },
                    onFocused = {
                        artWash = null
                        revealHero()
                    },
                    onPlay = { onPlay(selectedSource?.id, false) },
                    onPlayFromStart = { onPlay(selectedSource?.id, true) },
                    onPickVersion = {
                        versionMenu = EmbyPresentation.versionMenuAfterConfirm(versionMenu)
                    },
                    versionMenuOpen = versionMenu,
                    showVersions = sources.size > 1,
                    onFavorite = onToggleFavorite,
                    onPlayed = onTogglePlayed,
                    modifier = Modifier.padding(horizontal = 48.dp),
                )
                }
                }
                if (people.isEmpty() && awaitingCopy) {
                    com.xxxx.emby_tv.ui.motion.BreathingCards(
                        count = 6,
                        width = 92.dp,
                        height = 92.dp,
                        gap = 16.dp,
                        corner = 46.dp,
                        modifier = Modifier.padding(start = 48.dp, top = 18.dp),
                    )
                } else if (people.isNotEmpty()) {
                    Column(Modifier.onGloballyPositioned {
                        val y = (it.positionInRoot().y - columnRoot + scrollState.value).toInt()
                        stage.record(1, y)
                    }) {
                    SectionLabel(stringResource(R.string.detail_cast))
                    PersonRow(
                        people = people,
                        serverUrl = serverUrl,
                        apiKey = apiKey,
                        focusRequester = castFocus,
                        initialIndex = if (castReturn != null) castIndex else 0,
                        onOpenPerson = { person ->
                            val id = person.id ?: return@PersonRow
                            castReturn = id
                            onOpenPerson(id)
                        },
                        up = playFocus,
                        down = boundCollections.firstOrNull { it.second != null }?.first?.id?.let { focusFor(it) }
                            ?: if (similar.isNotEmpty()) similarFocus else null,
                        forceFocused = castReturn != null || forceFocus == DetailFocus.Cast,
                        onFocused = {
                            focusKey = "cast"
                            dockRow(1)
                        },
                    )
                    }
                }
                boundCollections.forEachIndexed { index, (box, works) ->
                    val row = 2 + index
                    val boxId = box.id.orEmpty()
                    val previous = boundCollections.take(index).lastOrNull { it.second != null }?.first?.id
                    val next = boundCollections.drop(index + 1).firstOrNull { it.second != null }?.first?.id
                    androidx.compose.runtime.key(boxId) {
                    Column(Modifier.onGloballyPositioned {
                        val y = (it.positionInRoot().y - columnRoot + scrollState.value).toInt()
                        stage.record(row, y)
                    }) {
                        if (box.name.isNullOrBlank()) {
                            com.xxxx.emby_tv.ui.motion.BreathingBlock(
                                Modifier.padding(start = 48.dp, top = 18.dp).width(220.dp).height(18.dp),
                            )
                        } else {
                            SectionLabel(box.name.orEmpty())
                        }
                        if (works == null) {
                            com.xxxx.emby_tv.ui.motion.BreathingCards(
                                count = 5,
                                width = 220.dp,
                                height = 124.dp,
                                gap = 16.dp,
                                modifier = Modifier.padding(start = 48.dp),
                            )
                        } else {
                        DetailSlotRow(
                            count = works.size,
                            cardWidth = 220.dp,
                            cardHeight = 124.dp,
                            gap = 16.dp,
                            cornerIsCircle = false,
                            focusRequester = focusFor(boxId),
                            up = previous?.let { focusFor(it) } ?: if (people.isNotEmpty()) castFocus else playFocus,
                            down = next?.let { focusFor(it) } ?: if (similar.isNotEmpty()) similarFocus else null,
                            forceFocused = false,
                            peekPrevious = true,
                            onActivate = { onOpenSimilar(works[it]) },
                            onFocused = {
                                focusKey = "box:$boxId"
                                dockRow(row)
                            },
                            onIndex = { i ->
                                artWash = if (serverUrl.isBlank()) null else EmbyPresentation.landscapeImageUrl(serverUrl, works[i])
                            },
                            prefetchItems = works,
                            caption = { i ->
                                HomeText(works[i].name.orEmpty(), 14.sp, Color.White, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.width(220.dp).padding(top = 8.dp))
                            },
                        ) { i ->
                            HomeImage(
                                itemId = works[i].id,
                                fallbackArtId = null,
                                url = if (serverUrl.isBlank()) "" else EmbyPresentation.landscapeImageUrl(serverUrl, works[i]),
                                role = ArtRole.Thumb,
                                contentDescription = works[i].name,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        }
                    }
                    }
                }
                if (similar.isNotEmpty()) {
                    Column(Modifier.onGloballyPositioned {
                        val y = (it.positionInRoot().y - columnRoot + scrollState.value).toInt()
                        stage.record(2 + boundCollections.size, y)
                    }) {
                    SectionLabel(stringResource(R.string.detail_more_like))
                    SimilarRow(
                        items = similar,
                        serverUrl = serverUrl,
                        focusRequester = similarFocus,
                        up = boundCollections.lastOrNull { it.second != null }?.first?.id?.let { focusFor(it) }
                            ?: if (people.isNotEmpty()) castFocus else playFocus,
                        forceFocused = forceFocus == DetailFocus.Similar,
                        onFocused = {
                            focusKey = "similar"
                            dockRow(2 + boundCollections.size)
                        },
                        onIndex = { i ->
                            artWash = if (serverUrl.isBlank()) null else EmbyPresentation.landscapeImageUrl(serverUrl, similar[i])
                        },
                        onOpen = onOpenSimilar,
                    )
                    }
                }
                Spacer(Modifier.height(stageSpacer))
            }
            if (versionMenu && sources.size > 1) {
                VersionPanel(
                    sources = sources,
                    selected = versionIndex.coerceIn(0, sources.lastIndex),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 36.dp),
                )
            }
        }
        }
    }
}

@Composable
private fun TitleBlockSpaced(
    item: BaseItemDto,
    serverUrl: String,
    source: MediaSourceInfoDto? = null,
    modifier: Modifier = Modifier,
    awaitingCopy: Boolean = false,
) {
    val raw = EmbyPresentation.displayName(item)
    val genres = EmbyPresentation.genresLine(item)
    val year = EmbyPresentation.yearLabel(item)
    val score = EmbyPresentation.starLabel(item.communityRating).orEmpty()
    val rating = item.officialRating.orEmpty()
    val logo = EmbyPresentation.logoUrl(serverUrl, item)
    Column(modifier.width(520.dp), horizontalAlignment = Alignment.Start) {
        if (logo.isNotBlank()) {
            coil3.compose.AsyncImage(
                model = coil3.request.ImageRequest.Builder(LocalContext.current).data(logo).build(),
                contentDescription = raw,
                alignment = Alignment.CenterStart,
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(56.dp).fillMaxWidth(),
            )
        } else {
            Text(
                text = raw,
                color = Color(0xFFD64532),
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (genres.isNotBlank()) {
                HomeText(genres, 12.sp, Color(0xFFE4E4E4))
                HomeText("  ·  ", 12.sp, Color(0xFFBDBDBD))
            }
            if (rating.isNotBlank()) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    HomeText(rating, 10.sp, Color.White, fontWeight = FontWeight.Medium)
                }
                HomeText("  ·  ", 12.sp, Color(0xFFBDBDBD))
            }
            if (year.isNotBlank()) HomeText(year, 12.sp, Color(0xFFE4E4E4))
            if (score.isNotBlank()) {
                HomeText("  ·  ", 12.sp, Color(0xFFBDBDBD))
                HomeText(score, 12.sp, Color(0xFFE4E4E4))
            }
        }
        val overview = item.overview.orEmpty()
        if (overview.isBlank() && awaitingCopy) {
            com.xxxx.emby_tv.ui.motion.BreathingLines()
        } else if (overview.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            HomeText(
                text = overview,
                fontSize = 13.sp,
                color = Color(0xFFE8E8E8),
                maxLines = 2,
            )
        }
        Spacer(Modifier.height(10.dp))
        MediaFactsRow(item, source)
    }
}

@Composable
internal fun MediaFactsRow(item: BaseItemDto, source: MediaSourceInfoDto? = null) {
    val facts = EmbyPresentation.sourceFacts(item, source)
    val runtime = facts.first.orEmpty()
    val resolution = facts.second.orEmpty()
    val audio = facts.third.orEmpty()
    val hdr = EmbyPresentation.hdrChip(item, source).orEmpty()
    if (runtime.isBlank() && resolution.isBlank() && audio.isBlank() && hdr.isBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (runtime.isNotBlank()) HomeText(runtime, 13.sp, Color.White)
        if (resolution.isNotBlank()) {
            if (runtime.isNotBlank()) Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                HomeText(resolution, 11.sp, Color(0xFF161616), fontWeight = FontWeight.SemiBold)
            }
        }
        if (hdr.isNotBlank()) {
            if (runtime.isNotBlank() || resolution.isNotBlank()) Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(0.16f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                HomeText(hdr, 11.sp, Color.White, fontWeight = FontWeight.Medium)
            }
        }
        if (audio.isNotBlank()) {
            if (runtime.isNotBlank() || resolution.isNotBlank() || hdr.isNotBlank()) Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(0.16f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                HomeText(audio, 11.sp, Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun Dot() {
    HomeText("  ·  ", 13.sp, Color(0xFFBDBDBD))
}

@Composable
internal fun ActionRow(
    item: BaseItemDto,
    focusRequester: FocusRequester,
    down: FocusRequester?,
    forceFocused: Boolean,
    onFocused: () -> Unit = {},
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit = {},
    onPickVersion: () -> Unit = {},
    onFavorite: () -> Unit,
    onPlayed: () -> Unit,
    showVersions: Boolean = true,
    playbackItem: BaseItemDto = item,
    initialSlot: Int = 0,
    versionIndex: Int = 0,
    onVersionIndex: (Int) -> Unit = {},
    onAction: (String) -> Unit = {},
    versionMenuOpen: Boolean = false,
    versionSources: List<MediaSourceInfoDto>? = null,
    modifier: Modifier = Modifier,
) {
    val sources = versionSources ?: item.mediaSources.orEmpty()
    val showVersion = showVersions && EmbyPresentation.showVersionButton(sources.size)
    val resumeChoice = EmbyPresentation.detailShowsStartOver(playbackItem)
    val actions = buildList {
        add("play")
        if (resumeChoice) add("restart")
        if (showVersion) add("version")
        add("favorite")
        add("played")
    }
    val versionSlot = actions.indexOf("version")
    var slot by remember(actions.joinToString()) {
        mutableIntStateOf(
            (if (initialSlot > 0 && versionSlot >= 0) versionSlot else 0)
                .coerceIn(0, actions.lastIndex)
        )
    }
    var rowFocused by remember { mutableStateOf(forceFocused) }
    var swallowVersionKeyUp by remember { mutableStateOf(false) }
    val label = EmbyPresentation.playActionLabel(playbackItem)
    val favorite = item.userData?.isFavorite == true
    val played = item.userData?.played == true
    val versionLabel = sources.getOrNull(versionIndex)?.let { EmbyPresentation.versionButtonLabel(it) }.orEmpty()
    val highlighted = rowFocused || forceFocused
    LaunchedEffect(slot, highlighted) {
        if (highlighted) onAction(actions[slot])
    }
    val actionsKey = actions.joinToString()
    val chipLeft = remember(actionsKey) { mutableStateMapOf<Int, Int>() }
    val chipTop = remember(actionsKey) { mutableStateMapOf<Int, Int>() }
    val chipWidth = remember(actionsKey) { mutableStateMapOf<Int, Int>() }
    val chipHeight = remember(actionsKey) { mutableStateMapOf<Int, Int>() }
    var rowX by remember(actionsKey) { mutableIntStateOf(0) }
    var rowY by remember(actionsKey) { mutableIntStateOf(0) }
    val sliderX = remember(actionsKey) { Animatable(0f) }
    val sliderY = remember(actionsKey) { Animatable(0f) }
    val sliderW = remember(actionsKey) { Animatable(0f) }
    val sliderH = remember(actionsKey) { Animatable(0f) }
    val sliderTrack = remember(actionsKey) { intArrayOf(Int.MIN_VALUE) }
    val sliderReady = remember(actionsKey) { booleanArrayOf(false) }
    val targetLeft = rowX + (chipLeft[slot] ?: 0)
    val targetTop = rowY + (chipTop[slot] ?: 0)
    val targetWidth = chipWidth[slot] ?: 0
    val targetHeight = chipHeight[slot] ?: 0
    LaunchedEffect(actionsKey, slot, targetLeft, targetTop, targetWidth, targetHeight) {
        if (targetWidth <= 0 || targetHeight <= 0) return@LaunchedEffect
        val left = targetLeft.toFloat()
        val top = targetTop.toFloat()
        val width = targetWidth.toFloat()
        val height = targetHeight.toFloat()
        if (ActionSliderMotion.followsLayout(sliderReady[0], sliderTrack[0], slot)) {
            sliderX.snapTo(left)
            sliderY.snapTo(top)
            sliderW.snapTo(width)
            sliderH.snapTo(height)
            sliderTrack[0] = slot
            sliderReady[0] = true
            return@LaunchedEffect
        }
        sliderTrack[0] = slot
        sliderReady[0] = true
        coroutineScope {
            launch { sliderX.animateTo(left, Motion.focus()) }
            launch { sliderY.animateTo(top, Motion.focus()) }
            launch { sliderW.animateTo(width, Motion.focus()) }
            launch { sliderH.animateTo(height, Motion.focus()) }
        }
    }
    val sliderLeft = sliderX.value
    val sliderTop = sliderY.value
    val sliderWidth = sliderW.value
    val sliderHeight = sliderH.value
    val showSlider = highlighted && sliderWidth > 0f && sliderHeight > 0f
    val buttonRects = buildList {
        chipWidth.keys.forEach { index ->
            val width = chipWidth[index] ?: return@forEach
            val height = chipHeight[index] ?: return@forEach
            val left = chipLeft[index] ?: return@forEach
            val top = chipTop[index] ?: return@forEach
            if (width <= 0 || height <= 0) return@forEach
            add(
                Rect(
                    left = (rowX + left).toFloat(),
                    top = (rowY + top).toFloat(),
                    right = (rowX + left + width).toFloat(),
                    bottom = (rowY + top + height).toFloat(),
                ),
            )
        }
    }
    fun track(index: Int): Modifier = Modifier.onGloballyPositioned { coords ->
        val pos = coords.positionInParent()
        val left = pos.x.roundToInt()
        val top = pos.y.roundToInt()
        val width = coords.size.width
        val height = coords.size.height
        if (chipLeft[index] != left) chipLeft[index] = left
        if (chipTop[index] != top) chipTop[index] = top
        if (chipWidth[index] != width) chipWidth[index] = width
        if (chipHeight[index] != height) chipHeight[index] = height
    }
    fun chromeFor(index: Int) = ActionChrome(
        showSlider = showSlider,
        sliderLeft = sliderLeft,
        sliderTop = sliderTop,
        sliderWidth = sliderWidth,
        sliderHeight = sliderHeight,
        buttonLeft = (rowX + (chipLeft[index] ?: 0)).toFloat(),
        buttonTop = (rowY + (chipTop[index] ?: 0)).toFloat(),
    )
    var cursor = 0
    val playIndex = cursor++
    val restartIndex = if (resumeChoice) cursor++ else -1
    val versionButtonIndex = if (showVersion) cursor++ else -1
    val favoriteIndex = cursor++
    val playedIndex = cursor++
    Box(
        modifier
            .focusRequester(focusRequester)
            .focusProperties { down?.let { this.down = it } }
            .onFocusChanged {
                rowFocused = it.isFocused || forceFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .onKeyEvent { event ->
                val confirmKey = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (event.type == KeyEventType.KeyUp) {
                    if (confirmKey && swallowVersionKeyUp) {
                        swallowVersionKeyUp = false
                        return@onKeyEvent true
                    }
                    return@onKeyEvent false
                }
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionRight -> {
                        if (slot < actions.lastIndex) slot++
                        true
                    }
                    Key.DirectionLeft -> {
                        if (slot == 0) false else {
                            slot--
                            true
                        }
                    }
                    Key.DirectionDown -> {
                        if (versionMenuOpen && actions[slot] == "version" && versionIndex < sources.lastIndex) {
                            onVersionIndex(versionIndex + 1)
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionUp -> {
                        if (versionMenuOpen && actions[slot] == "version" && versionIndex > 0) {
                            onVersionIndex(versionIndex - 1)
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        when (actions[slot]) {
                            "play" -> onPlay()
                            "restart" -> onPlayFromStart()
                            "version" -> {
                                val playSlot = EmbyPresentation.versionConfirmFocusSlot(versionMenuOpen)
                                onPickVersion()
                                if (playSlot != null) {
                                    slot = playSlot.coerceIn(0, actions.lastIndex)
                                    swallowVersionKeyUp = true
                                }
                            }
                            "favorite" -> onFavorite()
                            "played" -> onPlayed()
                        }
                        true
                    }
                    else -> false
                }
            }
            .drawBehind {
                if (!showSlider) return@drawBehind
                var gap = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = sliderLeft,
                            top = sliderTop,
                            right = sliderLeft + sliderWidth,
                            bottom = sliderTop + sliderHeight,
                            cornerRadius = CornerRadius(sliderHeight / 2f, sliderHeight / 2f),
                        ),
                    )
                }
                buttonRects.forEach { rect ->
                    val cut = Path().apply { addRect(rect) }
                    val next = Path()
                    gap = if (next.op(gap, cut, PathOperation.Difference)) next else gap
                }
                drawPath(gap, Color.White)
            },
    ) {
        Row(
            Modifier.onGloballyPositioned { coords ->
                val pos = coords.positionInParent()
                val x = pos.x.roundToInt()
                val y = pos.y.roundToInt()
                if (rowX != x) rowX = x
                if (rowY != y) rowY = y
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val playOn = highlighted && actions[slot] == "play"
            val restartOn = highlighted && actions[slot] == "restart"
            val versionOn = highlighted && actions[slot] == "version"
            val favoriteOn = highlighted && actions[slot] == "favorite"
            val playedOn = highlighted && actions[slot] == "played"
            PlayPill(
                label,
                focused = playOn,
                onClick = onPlay,
                chrome = chromeFor(playIndex),
                modifier = track(playIndex),
            )
            if (resumeChoice) {
                PlayPill(
                    label = stringResource(R.string.detail_start_over),
                    focused = restartOn,
                    onClick = onPlayFromStart,
                    chrome = chromeFor(restartIndex),
                    modifier = track(restartIndex),
                )
            }
            if (showVersion) {
                VersionMark(
                    label = versionLabel,
                    focused = versionOn,
                    onClick = onPickVersion,
                    chrome = chromeFor(versionButtonIndex),
                    modifier = track(versionButtonIndex),
                )
            }
            IconBubble(
                onClick = onFavorite,
                chrome = chromeFor(favoriteIndex),
                modifier = track(favoriteIndex),
            ) {
                Icon(
                    imageVector = if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = if (favoriteOn) Color(0xFF161616) else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconBubble(
                onClick = onPlayed,
                filled = played,
                chrome = chromeFor(playedIndex),
                modifier = track(playedIndex),
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = if (playedOn) Color(0xFF161616) else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private data class ActionChrome(
    val showSlider: Boolean,
    val sliderLeft: Float,
    val sliderTop: Float,
    val sliderWidth: Float,
    val sliderHeight: Float,
    val buttonLeft: Float,
    val buttonTop: Float,
)

private fun Modifier.actionFace(
    shape: Shape,
    idle: Color,
    chrome: ActionChrome,
): Modifier = drawWithContent {
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(outline, idle)
    if (chrome.showSlider && chrome.sliderWidth > 0f && chrome.sliderHeight > 0f) {
        val clip = Path().apply {
            when (outline) {
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Rectangle -> addRect(outline.rect)
                is Outline.Generic -> addPath(outline.path)
            }
        }
        clipPath(clip) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(
                    chrome.sliderLeft - chrome.buttonLeft,
                    chrome.sliderTop - chrome.buttonTop,
                ),
                size = Size(chrome.sliderWidth, chrome.sliderHeight),
                cornerRadius = CornerRadius(chrome.sliderHeight / 2f, chrome.sliderHeight / 2f),
            )
        }
    }
    drawContent()
}

@Composable
private fun PlayPill(
    label: String,
    focused: Boolean,
    onClick: () -> Unit,
    chrome: ActionChrome,
    modifier: Modifier = Modifier,
) {
    val fg = if (focused) Color(0xFF161616) else Color.White
    Box(
        modifier
            .actionFace(RoundedCornerShape(50), Color.White.copy(0.16f), chrome)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.PlayArrow, null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            HomeText(label, 15.sp, fg, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun VersionMark(
    label: String,
    focused: Boolean,
    onClick: () -> Unit,
    chrome: ActionChrome,
    modifier: Modifier = Modifier,
) {
    val showLabel = EmbyPresentation.versionShowsLabel(focused) && label.isNotBlank()
    val fg = if (focused) Color(0xFF161616) else Color.White
    Row(
        modifier
            .height(42.dp)
            .animateContentSize(Motion.focus())
            .actionFace(RoundedCornerShape(50), Color.White.copy(0.16f), chrome)
            .clickable(onClick = onClick)
            .padding(horizontal = if (showLabel) 12.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        if (showLabel) {
            Spacer(Modifier.width(8.dp))
            HomeText(label, 15.sp, fg, fontWeight = FontWeight.Medium, maxLines = 1)
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun IconBubble(
    onClick: () -> Unit,
    chrome: ActionChrome,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
    icon: @Composable BoxScope.() -> Unit,
) {
    val idle = if (filled) Color.White.copy(0.28f) else Color.White.copy(0.16f)
    Box(
        modifier
            .size(42.dp)
            .actionFace(CircleShape, idle, chrome)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = icon,
    )
}

@Composable
internal fun SectionLabel(text: String) {
    HomeText(
        text = text,
        fontSize = 22.sp,
        color = Color.White,
        modifier = Modifier.padding(start = 48.dp, top = 22.dp, bottom = 10.dp),
    )
}

@Composable
private fun PersonRow(
    people: List<PersonInfo>,
    serverUrl: String,
    apiKey: String,
    focusRequester: FocusRequester,
    up: FocusRequester?,
    down: FocusRequester?,
    forceFocused: Boolean,
    onFocused: () -> Unit = {},
    initialIndex: Int = 0,
    onOpenPerson: (PersonInfo) -> Unit = {},
) {
    DetailSlotRow(
        count = people.size,
        cardWidth = 108.dp,
        cardHeight = 108.dp,
        gap = 22.dp,
        cornerIsCircle = true,
        focusRequester = focusRequester,
        up = up,
        down = down,
        forceFocused = forceFocused,
        onFocused = onFocused,
        peekPrevious = true,
        initialWindowStart = initialIndex,
        onActivate = { index -> onOpenPerson(people[index]) },
        caption = { index ->
            val person = people[index]
            Column(
                Modifier
                    .width(108.dp)
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HomeText(
                    person.name.orEmpty(),
                    14.sp,
                    Color.White,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                val role = person.role.orEmpty()
                if (role.isNotBlank()) {
                    HomeText(
                        role,
                        12.sp,
                        Color(0xFFA3A3A3),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) { index ->
        val person = people[index]
        val url = EmbyPresentation.personImageUrl(serverUrl, person, apiKey)
        if (url.isNotBlank()) {
            com.xxxx.emby_tv.ui.home.CastAvatar(
                url = url,
                contentDescription = person.name,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            AvatarPlaceholder(person.name.orEmpty(), index, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun SimilarRow(
    items: List<BaseItemDto>,
    serverUrl: String,
    focusRequester: FocusRequester,
    up: FocusRequester?,
    forceFocused: Boolean,
    onFocused: () -> Unit = {},
    onIndex: (Int) -> Unit = {},
    onOpen: (BaseItemDto) -> Unit,
) {
    DetailSlotRow(
        count = items.size,
        cardWidth = 220.dp,
        cardHeight = 124.dp,
        gap = 16.dp,
        cornerIsCircle = false,
        focusRequester = focusRequester,
        up = up,
        down = null,
        forceFocused = forceFocused,
        onFocused = onFocused,
        onIndex = onIndex,
        peekPrevious = true,
        onActivate = {
            DetailPreviewStore.note(items[it])
            onOpen(items[it])
        },
        prefetchItems = items,
        caption = { index ->
            HomeText(
                items[index].name.orEmpty(),
                14.sp,
                Color.White,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(220.dp)
                    .padding(top = 8.dp),
            )
        },
    ) { index ->
        val item = items[index]
        HomeImage(
            itemId = item.id,
            fallbackArtId = null,
            url = if (serverUrl.isBlank()) "" else EmbyPresentation.landscapeImageUrl(serverUrl, item),
            role = ArtRole.Thumb,
            contentDescription = item.name,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun DetailSlotRow(
    count: Int,
    cardWidth: Dp,
    cardHeight: Dp,
    gap: Dp,
    cornerIsCircle: Boolean,
    focusRequester: FocusRequester,
    up: FocusRequester?,
    down: FocusRequester?,
    forceFocused: Boolean,
    onActivate: (Int) -> Unit,
    initialWindowStart: Int = 0,
    peekPrevious: Boolean = false,
    onFocused: () -> Unit = {},
    onIndex: (Int) -> Unit = {},
    prefetchItems: List<BaseItemDto> = emptyList(),
    caption: @Composable (Int) -> Unit,
    art: @Composable BoxScope.(Int) -> Unit,
) {
    if (count == 0) return
    val soundView = androidx.compose.ui.platform.LocalView.current
    val shape: Shape = if (cornerIsCircle) CircleShape else RoundedCornerShape(14.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stride = cardWidth + gap
        val fullSlots = (((maxWidth - 48.dp) + gap) / stride).toInt().coerceAtLeast(1)
        val maxStart = (count - fullSlots).coerceAtLeast(0)
        var windowStart by remember(count) {
            mutableIntStateOf(initialWindowStart.coerceIn(0, maxStart))
        }
        var slot by remember { mutableIntStateOf(0) }
        var rowFocused by remember { mutableStateOf(forceFocused) }
        if (windowStart > maxStart) windowStart = maxStart
        val lastSlot = (min(fullSlots, count - windowStart) - 1).coerceAtLeast(0)
        if (slot > lastSlot) slot = lastSlot
        val density = androidx.compose.ui.platform.LocalDensity.current
        val insetPx = with(density) { 48.dp.roundToPx() }
        val stridePx = with(density) { stride.roundToPx() }
        val slidePx = if (peekPrevious) {
            com.xxxx.emby_tv.ui.motion.LeadingPeek.slide(windowStart, insetPx, stridePx)
        } else {
            -windowStart * stridePx
        }
        val slide by animateDpAsState(
            with(density) { slidePx.toDp() },
            com.xxxx.emby_tv.ui.motion.Motion.row(),
            label = "detail-slide",
        )
        val focusIndex = (windowStart + slot).coerceIn(0, count - 1)
        val liftCards = !cornerIsCircle
        val prefetchContext = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(focusIndex, rowFocused, forceFocused, prefetchItems) {
            if (!(rowFocused || forceFocused)) return@LaunchedEffect
            val item = prefetchItems.getOrNull(focusIndex) ?: return@LaunchedEffect
            try {
                DetailPreviewStore.watch(prefetchContext, item)
                kotlinx.coroutines.awaitCancellation()
            } finally {
                DetailPreviewStore.cancelFlight(item.id)
            }
        }
        LaunchedEffect(focusIndex, rowFocused, forceFocused) {
            if (rowFocused || forceFocused) onIndex(focusIndex)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .focusProperties {
                    up?.let { this.up = it }
                    down?.let { this.down = it }
                }
                .onFocusChanged {
                    rowFocused = it.isFocused || forceFocused
                    if (it.isFocused) onFocused()
                }
                .focusable()
                .navigationSound()
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionRight -> {
                            val before = windowStart to slot
                            val more = count - windowStart - fullSlots
                            val end = (min(fullSlots, count - windowStart) - 1).coerceAtLeast(0)
                            if (slot == 0 && more > 0) windowStart++ else if (slot < end) slot++
                            if (before != windowStart to slot) playNavigationSound(soundView)
                            true
                        }
                        Key.DirectionLeft -> {
                            val before = windowStart to slot
                            if (slot > 0) slot-- else if (windowStart > 0) windowStart-- else return@onKeyEvent false
                            if (before != windowStart to slot) playNavigationSound(soundView)
                            true
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            if (com.xxxx.emby_tv.ui.library.LibraryActivation.opensOn(event.type, event.key)) {
                                prefetchItems.getOrNull(focusIndex)?.let { DetailPreviewStore.note(it) }
                                onActivate(focusIndex)
                            }
                            true
                        }
                        else -> false
                    }
                },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = if (peekPrevious) 0.dp else 48.dp)
                    .clipToBounds()
                    .padding(top = if (liftCards) com.xxxx.emby_tv.ui.motion.FocusLift.rise + 10.dp else 0.dp),
            ) {
                Row(
                    Modifier
                        .wrapContentWidth(align = Alignment.Start, unbounded = true)
                        .offset(x = slide),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    repeat(count) { index ->
                        val active = (rowFocused || forceFocused) && index == focusIndex
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            com.xxxx.emby_tv.ui.motion.FocusCard(
                                modifier = Modifier
                                    .size(cardWidth, cardHeight)
                                    .clickable { onActivate(index) },
                                focused = active,
                                shape = shape,
                                lift = liftCards,
                            ) {
                                art(index)
                            }
                            caption(index)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AvatarPlaceholder(name: String, index: Int, modifier: Modifier) {
    val colors = listOf(
        Color(0xFF8C5A3C), Color(0xFFC4A574), Color(0xFF6E5344),
        Color(0xFF3E4C63), Color(0xFF2F2A28), Color(0xFFD8C3A5), Color(0xFF5C6B73),
    )
    Box(modifier.background(colors[index % colors.size]), contentAlignment = Alignment.Center) {
        HomeText(name.take(1), 28.sp, Color.White.copy(0.9f))
    }
}

@Composable
internal fun VersionPanel(
    sources: List<MediaSourceInfoDto>,
    selected: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(320.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xF01A1A1A))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        HomeText(stringResource(R.string.choose_version), 20.sp, Color.White, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(12.dp))
        sources.forEachIndexed { index, source ->
            val on = index == selected
            val title = EmbyPresentation.versionLabel(source)
            val detail = EmbyPresentation.versionDetail(source)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) Color.White else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    HomeText(
                        title,
                        16.sp,
                        if (on) Color(0xFF161616) else Color.White,
                        fontWeight = FontWeight.Medium,
                    )
                    if (detail.isNotBlank()) {
                        HomeText(
                            detail,
                            12.sp,
                            if (on) Color(0xFF4A4A4A) else Color(0xFFB5B5B5),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                if (on) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color(0xFF161616),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun formatClock(ticks: Long): String {
    val totalMinutes = (ticks / 10_000_000L / 60L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0) "${hours}h ${minutes}min" else "${minutes}min"
}

private fun is4k(item: BaseItemDto): Boolean {
    val width = item.width ?: 0
    val height = item.height ?: 0
    if (width >= 3800 || height >= 2000) return true
    return item.mediaSources.orEmpty().any { source ->
        source.mediaStreams.orEmpty().any { stream ->
            (stream.width ?: 0) >= 3800 || (stream.height ?: 0) >= 2000
        }
    }
}

private fun personImageUrl(serverUrl: String, person: PersonInfo): String {
    if (serverUrl.isBlank() || person.id.isNullOrBlank() || person.primaryImageTag.isNullOrBlank()) return ""
    return "$serverUrl/emby/Items/${person.id}/Images/Primary?maxWidth=400&tag=${person.primaryImageTag}&quality=80"
}
