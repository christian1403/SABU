package com.example.sabu.ui.reader

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.sabu.SabuApplication
import com.example.sabu.data.local.ReadingMode
import com.example.sabu.data.model.Book
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.library.UNKNOWN_AUTHOR
import com.example.sabu.ui.library.coverColorOrDefault
import com.example.sabu.ui.library.coverImageUrl
import com.example.sabu.ui.theme.SabuApricot
import com.example.sabu.ui.theme.SabuPaper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val ReaderDesk = Color(0xFF2F2D29)
private val ReaderDeskLight = Color(0xFFE9E5DC)
private const val COVER_ASPECT = 0.7f
private const val OPEN_DURATION_MS = 900
private const val HIRES_RENDER_DELAY_MS = 150L
private const val MAX_SCROLL_RENDER_SCALE = 2f

@Composable
fun ReaderRoute(book: Book, onClose: () -> Unit) {
    val container = (LocalContext.current.applicationContext as SabuApplication).container
    val scope = rememberCoroutineScope()
    val controller = remember(book.id) {
        ReaderController(book, scope, container.bookFileRepository, container.readerPrefs)
    }
    DisposableEffect(controller) { onDispose { controller.close() } }
    val state by controller.state.collectAsStateWithLifecycle()

    BackHandler {
        if (state.settingsOpen) controller.closeSettings() else onClose()
    }

    ReaderScreen(
        state = state,
        onClose = onClose,
        onRetry = controller::retry,
        onPageChanged = controller::onPageChanged,
        onToggleChrome = controller::toggleChrome,
        onOpenSettings = controller::openSettings,
        onCloseSettings = controller::closeSettings,
        onModeChange = controller::setMode,
    )
}

@Composable
fun ReaderScreen(
    state: ReaderUiState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onToggleChrome: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onModeChange: (ReadingMode) -> Unit,
) {
    val ready = state.content as? ReaderContent.Ready
    var alreadyOpened by rememberSaveable(state.book.id) { mutableStateOf(false) }
    val openProgress = remember { Animatable(if (alreadyOpened) 1f else 0f) }
    LaunchedEffect(ready != null) {
        if (ready != null && openProgress.value < 1f) {
            openProgress.animateTo(1f, tween(OPEN_DURATION_MS, easing = FastOutSlowInEasing))
            alreadyOpened = true
        }
    }
    val bookOpen = openProgress.value >= 1f
    val horizontal = state.mode == ReadingMode.Horizontal

    ReaderSystemBars(darkBackground = horizontal || !bookOpen, hidden = bookOpen && !state.chromeVisible)

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .background(if (horizontal || !bookOpen) ReaderDesk else ReaderDeskLight),
    ) {
        if (ready != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = openProgress.value
                        alpha = (0.2f + p).coerceAtMost(1f)
                        scaleX = 0.94f + 0.06f * p
                        scaleY = 0.94f + 0.06f * p
                    },
            ) {
                if (horizontal) {
                    BookPager(ready.document, state.currentPage, onPageChanged, onToggleChrome)
                } else {
                    PageScroller(ready.document, state.currentPage, onPageChanged, onToggleChrome)
                }
            }
        }

        if (!bookOpen) {
            ClosedBook(
                book = state.book,
                content = state.content,
                openProgress = openProgress.value,
                onRetry = onRetry,
                onClose = onClose,
            )
        }

        AnimatedVisibility(
            visible = state.chromeVisible || !bookOpen,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ReaderTopBar(state.book, showSettings = ready != null, onClose = onClose, onOpenSettings = onOpenSettings)
        }

        if (ready != null) {
            AnimatedVisibility(
                visible = state.chromeVisible && bookOpen,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                ReaderBottomBar(state.currentPage, state.pageCount, onPageChanged)
            }
        }
    }

    if (state.settingsOpen) {
        ReaderSettingsSheet(mode = state.mode, onModeChange = onModeChange, onDismiss = onCloseSettings)
    }
}

@Composable
private fun ReaderSystemBars(darkBackground: Boolean, hidden: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = (view.context as? Activity)?.window ?: return
    DisposableEffect(window, darkBackground, hidden) {
        val controller = WindowCompat.getInsetsController(window, view)
        val wasLightStatus = controller.isAppearanceLightStatusBars
        val wasLightNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = !darkBackground
        controller.isAppearanceLightNavigationBars = !darkBackground
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hidden) controller.hide(WindowInsetsCompat.Type.systemBars()) else controller.show(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = wasLightStatus
            controller.isAppearanceLightNavigationBars = wasLightNav
        }
    }
}

@Composable
private fun ClosedBook(
    book: Book,
    content: ReaderContent,
    openProgress: Float,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val coverWidth = minOf(maxWidth * 0.62f, (maxHeight * 0.55f) * COVER_ASPECT)
        val density = LocalDensity.current
        Box(
            Modifier
                .align(Alignment.Center)
                .width(coverWidth)
                .aspectRatio(COVER_ASPECT)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    rotationY = -100f * openProgress
                    cameraDistance = 14f * density.density
                    alpha = if (openProgress > 0.85f) (1f - openProgress) / 0.15f else 1f
                },
        ) {
            BookCover(book)
        }
        if (openProgress == 0f) {
            LoadingOrError(
                content,
                onRetry,
                onClose,
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 56.dp)
                    .width(maxOf(coverWidth, 260.dp)),
            )
        }
    }
}

@Composable
private fun BookCover(book: Book) {
    val shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp)
    Box(
        Modifier
            .fillMaxSize()
            .shadow(16.dp, shape)
            .clip(shape)
            .background(book.coverColorOrDefault()),
    ) {
        Column(
            Modifier.align(Alignment.BottomStart).padding(start = 22.dp, end = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                book.title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                color = SabuPaper,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                book.author ?: UNKNOWN_AUTHOR,
                fontSize = 13.sp,
                color = SabuPaper.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        book.coverImageUrl()?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxHeight()
                .width(14.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.35f), Color.White.copy(alpha = 0.08f), Color.Transparent),
                    ),
                ),
        )
    }
}

@Composable
private fun LoadingOrError(content: ReaderContent, onRetry: () -> Unit, onClose: () -> Unit, modifier: Modifier) {
    Column(
        modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (content) {
            is ReaderContent.Loading -> {
                val progress = content.progress
                Text(
                    if (progress == null) "Membuka buku…" else "Mengunduh buku… ${(progress * 100).roundToInt()}%",
                    color = SabuPaper,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (progress == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = SabuApricot, trackColor = Color.White.copy(alpha = 0.15f))
                } else {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = SabuApricot,
                        trackColor = Color.White.copy(alpha = 0.15f),
                        drawStopIndicator = {},
                    )
                }
            }
            is ReaderContent.Failed -> {
                Text(
                    content.message,
                    color = SabuPaper,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onClose) { Text("Tutup", color = SabuPaper, fontWeight = FontWeight.SemiBold) }
                    if (content.canRetry) {
                        Button(onClick = onRetry) { Text("Coba lagi", fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            is ReaderContent.Ready -> Unit
        }
    }
}

@Composable
private fun BookPager(
    document: BookDocument,
    currentPage: Int,
    onPageChanged: (Int) -> Unit,
    onToggleChrome: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = currentPage) { document.pageCount }
    val zoom = remember { ZoomState(panVertically = true) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            zoom.reset()
            onPageChanged(page)
        }
    }
    LaunchedEffect(currentPage) {
        if (!pagerState.isScrollInProgress && pagerState.settledPage != currentPage) pagerState.scrollToPage(currentPage)
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .zoomGestures(zoom)
            .pointerInput(zoom) {
                detectTapGestures(
                    onDoubleTap = { pos -> scope.launch { zoom.toggleAt(pos, size.toSize()) } },
                    onTap = { pos ->
                        val zone = size.width * 0.25f
                        when {
                            zoom.isZoomed -> onToggleChrome()
                            pos.x < zone -> scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) }
                            pos.x > size.width - zone -> scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(document.pageCount - 1))
                            }
                            else -> onToggleChrome()
                        }
                    },
                )
            },
    ) {
        val area = this
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            userScrollEnabled = !zoom.isZoomed,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val isCurrent = page == pagerState.currentPage
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(offset)
                    .graphicsLayer {
                        translationX = offset * size.width
                        alpha = if (abs(offset) >= 1f) 0f else 1f
                        if (offset > 0f) {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            rotationY = -90f * offset.coerceIn(0f, 1f)
                            cameraDistance = 16f * density.density
                        }
                        if (isCurrent && zoom.isZoomed) {
                            scaleX = zoom.scale
                            scaleY = zoom.scale
                            translationX += zoom.offset.x
                            translationY = zoom.offset.y
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val shade = when {
                    offset > 0f -> 0.35f * offset.coerceIn(0f, 1f)
                    offset < 0f -> 0.25f * (-offset).coerceIn(0f, 1f)
                    else -> 0f
                }
                val renderScale = if (isCurrent) zoom.renderScale else 1f
                FittedPage(document, page, area.maxWidth, area.maxHeight, shade, renderScale)
            }
        }
    }
}

@Composable
private fun FittedPage(document: BookDocument, page: Int, maxWidth: Dp, maxHeight: Dp, shade: Float, renderScale: Float) {
    val aspect = document.pageAspect(page)
    val availableWidth = maxWidth - 24.dp
    val availableHeight = maxHeight - 48.dp
    val width = minOf(availableWidth, availableHeight * aspect)
    PaperPage(document, page, Modifier.width(width).aspectRatio(aspect), shade, spine = true, renderScale = renderScale)
}

@Composable
private fun PaperPage(
    document: BookDocument,
    page: Int,
    modifier: Modifier,
    shade: Float,
    spine: Boolean,
    renderScale: Float = 1f,
) {
    val shape = RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 4.dp, bottomEnd = 4.dp)
    BoxWithConstraints(
        modifier
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Color.White)
            .semantics { contentDescription = "Halaman ${page + 1}" },
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val targetWidth = (widthPx * renderScale).roundToInt()
        var bitmap by remember(document, page) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(document, page, targetWidth) {
            if (bitmap != null) delay(HIRES_RENDER_DELAY_MS)
            document.render(page, targetWidth)?.let { bitmap = it }
        }
        val rendered = bitmap
        if (rendered != null) {
            Image(
                bitmap = rendered.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), strokeWidth = 2.dp)
        }
        if (spine) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(18.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent))),
            )
        }
        if (shade > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = shade)))
        }
    }
}

@Composable
private fun PageScroller(
    document: BookDocument,
    currentPage: Int,
    onPageChanged: (Int) -> Unit,
    onToggleChrome: () -> Unit,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
    val zoom = remember { ZoomState(panVertically = false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(listState) {
        snapshotFlow { listState.centerItemIndex() }.collect(onPageChanged)
    }
    LaunchedEffect(currentPage) {
        if (!listState.isScrollInProgress && listState.centerItemIndex() != currentPage) listState.scrollToItem(currentPage)
    }

    Box(
        Modifier
            .fillMaxSize()
            .zoomGestures(zoom)
            .pointerInput(zoom) {
                detectTapGestures(
                    onDoubleTap = { pos -> scope.launch { zoom.toggleAt(pos, size.toSize()) } },
                    onTap = { onToggleChrome() },
                )
            },
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 80.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                },
        ) {
            items(document.pageCount, key = { it }) { page ->
                PaperPage(
                    document,
                    page,
                    Modifier.fillMaxWidth().aspectRatio(document.pageAspect(page)),
                    shade = 0f,
                    spine = false,
                    renderScale = minOf(zoom.renderScale, MAX_SCROLL_RENDER_SCALE),
                )
            }
        }
    }
}

private fun LazyListState.centerItemIndex(): Int {
    val info = layoutInfo
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.firstOrNull { it.offset <= center && it.offset + it.size > center }?.index
        ?: firstVisibleItemIndex
}

@Composable
private fun ReaderTopBar(book: Book, showSettings: Boolean, onClose: () -> Unit, onOpenSettings: () -> Unit) {
    Surface(color = ReaderDesk.copy(alpha = 0.92f), contentColor = SabuPaper, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(SabuIcons.ArrowBack, contentDescription = "Tutup buku") }
            Column(Modifier.weight(1f)) {
                Text(book.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    book.author ?: UNKNOWN_AUTHOR,
                    style = MaterialTheme.typography.bodySmall,
                    color = SabuPaper.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showSettings) {
                IconButton(onClick = onOpenSettings) { Icon(SabuIcons.Tune, contentDescription = "Pengaturan baca") }
            }
        }
    }
}

@Composable
private fun ReaderBottomBar(currentPage: Int, pageCount: Int, onPageChanged: (Int) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(currentPage.toFloat()) }
    val shown = if (dragging) dragValue.roundToInt() else currentPage
    var jumpOpen by rememberSaveable { mutableStateOf(false) }
    if (jumpOpen) {
        GoToPageDialog(currentPage, pageCount, onGo = onPageChanged, onDismiss = { jumpOpen = false })
    }
    Surface(color = ReaderDesk.copy(alpha = 0.92f), contentColor = SabuPaper, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Surface(
                onClick = { jumpOpen = true },
                enabled = pageCount > 1,
                shape = RoundedCornerShape(50),
                color = SabuPaper.copy(alpha = 0.12f),
                contentColor = SabuPaper,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    "Halaman ${shown + 1} dari $pageCount",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            if (pageCount > 1) {
                Slider(
                    value = if (dragging) dragValue else currentPage.toFloat(),
                    onValueChange = {
                        dragging = true
                        dragValue = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        onPageChanged(dragValue.roundToInt())
                    },
                    valueRange = 0f..(pageCount - 1).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = SabuApricot,
                        activeTrackColor = SabuApricot,
                        inactiveTrackColor = SabuPaper.copy(alpha = 0.25f),
                    ),
                )
            } else {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSettingsSheet(mode: ReadingMode, onModeChange: (ReadingMode) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Pengaturan baca", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "ARAH MEMBACA",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ModeOption(
                selected = mode == ReadingMode.Horizontal,
                icon = SabuIcons.SwipeHorizontal,
                title = "Horizontal",
                description = "Geser atau ketuk tepi layar untuk membalik halaman, seperti buku.",
                onClick = { onModeChange(ReadingMode.Horizontal) },
            )
            ModeOption(
                selected = mode == ReadingMode.Vertical,
                icon = SabuIcons.SwipeVertical,
                title = "Vertikal",
                description = "Gulir terus ke bawah, halaman tersusun memanjang.",
                onClick = { onModeChange(ReadingMode.Vertical) },
            )
        }
    }
}

@Composable
private fun ModeOption(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RadioButton(selected = selected, onClick = null)
        }
    }
}
