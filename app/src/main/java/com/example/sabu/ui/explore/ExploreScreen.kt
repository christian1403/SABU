package com.example.sabu.ui.explore

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sabu.data.model.ExploreSection
import com.example.sabu.data.model.ExternalBook
import com.example.sabu.data.model.User
import com.example.sabu.data.model.formatFileSize
import com.example.sabu.ui.components.MessageState
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.components.UserTopBar
import com.example.sabu.ui.theme.SABUTheme
import com.example.sabu.ui.theme.SabuInk
import com.example.sabu.ui.theme.SabuPaper
import com.example.sabu.ui.theme.SabuSkeleton
import com.example.sabu.ui.theme.SabuTeal
import com.example.sabu.ui.theme.SabuTealContainer
import com.example.sabu.ui.theme.SabuTealDeep
import androidx.core.graphics.toColorInt
import androidx.compose.ui.graphics.Color

/** Tab Jelajah (mockup 3A–3G). Sheet kategori ada di [AddToCategorySheet]. */
@Composable
fun ExploreRoute(
    user: User,
    viewModel: ExploreViewModel,
    onLogout: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Tombol Back Android: dari pencarian / "Lihat semua" kembali ke beranda Jelajah.
    BackHandler(enabled = state.mode != ExploreMode.Home && state.sheet == null, onBack = viewModel::backToHome)

    ExploreScreen(
        state = state,
        user = user,
        onLogout = onLogout,
        onOpenSearch = viewModel::openSearch,
        onBack = viewModel::backToHome,
        onQueryChange = viewModel::onQueryChange,
        onSubmitSearch = viewModel::submitSearch,
        onClearQuery = viewModel::clearQuery,
        onRetry = viewModel::retry,
        onOpenSection = viewModel::openSection,
        onBookClick = viewModel::openAddToCategory,
        onOpenLibrary = onOpenLibrary,
        modifier = modifier,
    )

    state.sheet?.let { sheet ->
        AddToCategorySheet(
            state = sheet,
            onToggle = viewModel::toggleCategory,
            onSave = viewModel::save,
            onDismiss = viewModel::dismissSheet,
            onShowNewCategory = viewModel::showNewCategory,
            onBackToList = viewModel::backToCategoryList,
            onNewCategoryNameChange = viewModel::onNewCategoryNameChange,
            onCreateAndAdd = viewModel::createCategoryAndAdd,
        )
    }
}

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    user: User,
    onLogout: () -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onClearQuery: () -> Unit,
    onRetry: () -> Unit,
    onOpenSection: (ExploreSection) -> Unit,
    onBookClick: (ExternalBook) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (val mode = state.mode) {
            ExploreMode.Home -> {
                UserTopBar(title = "Jelajah", user = user, onLogout = onLogout)
                IdleSearchBar(onClick = onOpenSearch)
                ExploreHome(state, onRetry, onOpenSection, onBookClick, onOpenLibrary)
            }
            ExploreMode.Search -> {
                ActiveSearchBar(
                    query = state.query,
                    loading = state.resultsLoading,
                    onBack = onBack,
                    onQueryChange = onQueryChange,
                    onSubmit = onSubmitSearch,
                    onClear = onClearQuery,
                )
                SearchResults(state, onClearQuery, onRetry, onBookClick, onOpenLibrary)
            }
            is ExploreMode.Section -> {
                SectionTopBar(title = mode.title, onBack = onBack)
                SearchResults(state, onClearQuery, onRetry, onBookClick, onOpenLibrary)
            }
        }
    }
}

// ---------- Kotak cari ----------

/** Kotak cari di beranda Jelajah (3A); diketuk → mode pencarian. */
@Composable
private fun IdleSearchBar(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClickLabel = "Buka pencarian", onClick = onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(SabuIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Cari judul atau penulis", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Kotak cari aktif (3B/3E): tombol kembali, input, hapus, dan garis loading di bawahnya. */
@Composable
private fun ActiveSearchBar(
    query: String,
    loading: Boolean,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    LaunchedEffect(Unit) { if (query.isEmpty()) focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(SabuIcons.ArrowBack, contentDescription = "Kembali") }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSubmit() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = "Cari judul atau penulis" },
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                "Cari judul atau penulis",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(SabuIcons.Close, contentDescription = "Hapus teks pencarian", modifier = Modifier.size(22.dp))
                }
            }
        }
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 28.dp).fillMaxWidth().height(3.dp),
                trackColor = SabuTealContainer,
            )
        }
    }
}

@Composable
private fun SectionTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(SabuIcons.ArrowBack, contentDescription = "Kembali") }
        Text(
            title,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
    }
}

// ---------- 3A: beranda ----------

@Composable
private fun ExploreHome(
    state: ExploreUiState,
    onRetry: () -> Unit,
    onOpenSection: (ExploreSection) -> Unit,
    onBookClick: (ExternalBook) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    when {
        state.sectionsLoading && state.sections.isEmpty() -> ShelfSkeleton()
        state.sectionsError != null && state.sections.isEmpty() ->
            ListErrorState(state.sectionsError, onRetry, onOpenLibrary)
        else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            state.sections.forEach { section ->
                item(key = "header-${section.id}") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            section.title,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        TextButton(onClick = { onOpenSection(section) }) {
                            Text("Lihat semua", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item(key = "row-${section.id}") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(section.books, key = { it.id }) { book ->
                            ShelfBookCard(book = book, onClick = { onBookClick(book) })
                        }
                    }
                }
            }
        }
    }
}

fun ExternalBook.coverColorOrDefault(): Color =
    coverColor?.let { runCatching { Color(it.toColorInt()) }.getOrNull() } ?: SabuTeal

/** "EPUB · 1,8 MB" */
private fun ExternalBook.formatAndSize(): String =
    listOfNotNull(format?.uppercase(), formatFileSize(sizeBytes)).joinToString(" · ")

/** Kartu buku di rak horizontal (3A). Label "Di Pustaka" bila sudah ditambahkan. */
@Composable
private fun ShelfBookCard(book: ExternalBook, onClick: () -> Unit) {
    val author = book.author ?: "Penulis belum diketahui"
    Column(
        modifier = Modifier
            .width(112.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = "Tambahkan ke kategori", onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append("${book.title}, $author, sumber eksternal")
                    if (book.isInLibrary) append(", sudah di Pustaka")
                }
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(book.coverColorOrDefault())
                .padding(8.dp),
        ) {
            Text(
                if (book.isInLibrary) "Di Pustaka" else "Eksternal",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                color = if (book.isInLibrary) SabuTealDeep else SabuInk,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(if (book.isInLibrary) SabuTealContainer else SabuPaper, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .clearAndSetSemantics { },
            )
            Text(
                book.title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = SabuPaper,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).clearAndSetSemantics { },
            )
        }
        Text(book.title, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
        Text(author, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- 3B / 3E / 3F / 3G: daftar hasil ----------

@Composable
private fun SearchResults(
    state: ExploreUiState,
    onClearQuery: () -> Unit,
    onRetry: () -> Unit,
    onBookClick: (ExternalBook) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val isSearch = state.mode == ExploreMode.Search
    val hasResults = state.results.isNotEmpty()
    when {
        state.resultsLoading && !hasResults -> {
            MetaText("Memuat buku…")
            ResultSkeleton()
        }
        state.resultsError != null -> ListErrorState(state.resultsError, onRetry, onOpenLibrary)
        isSearch && state.searchedQuery.isEmpty() -> MessageState(
            icon = SabuIcons.Search,
            title = "Cari ebook dari sumber eksternal",
            body = "Ketik judul atau nama penulis, misalnya “hikayat” atau “Marah Rusli”.",
            muted = true,
            topPadding = 96.dp,
        )
        !hasResults -> MessageState(
            icon = SabuIcons.Search,
            title = "“${state.searchedQuery}” tidak ditemukan",
            body = "Coba kata lain, periksa ejaan, atau cari nama penulisnya.",
            secondaryAction = "Hapus pencarian" to onClearQuery,
            muted = true,
            topPadding = 96.dp,
        )
        else -> {
            MetaText(
                if (isSearch) "${state.results.size} hasil dari sumber eksternal"
                else "${state.results.size} buku"
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(state.results, key = { it.id }) { book ->
                    ResultRow(book = book, onClick = { onBookClick(book) })
                }
            }
        }
    }
}

@Composable
private fun MetaText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        letterSpacing = 0.4.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
    )
}

/** Satu baris hasil (3B): sampul kecil, judul, penulis, label EKSTERNAL + sumber · format · ukuran, tombol kategori. */
@Composable
private fun ResultRow(book: ExternalBook, onClick: () -> Unit) {
    val author = book.author ?: "Penulis belum diketahui"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 108.dp)
            .clickable(onClickLabel = "Tambahkan ke kategori", onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallCover(book, width = 56, height = 84)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(book.title, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(author, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (book.isInLibrary) "DI PUSTAKA" else "EKSTERNAL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    color = SabuTealDeep,
                    modifier = Modifier.background(SabuTealContainer, RoundedCornerShape(4.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                )
                Text(
                    listOf(book.sourceName, book.formatAndSize()).filter { it.isNotEmpty() }.joinToString(" · "),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onClick) {
            if (book.isInLibrary) {
                Icon(SabuIcons.FolderCheck, contentDescription = "Sudah di Pustaka, atur kategori", tint = MaterialTheme.colorScheme.primary)
            } else {
                Icon(SabuIcons.FolderPlus, contentDescription = "Tambahkan ke kategori", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun SmallCover(book: ExternalBook, width: Int, height: Int) {
    Box(
        modifier = Modifier
            .size(width.dp, height.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(book.coverColorOrDefault())
            .padding(5.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        if (width >= 56) {
            Text(
                book.title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                color = SabuPaper,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

/** 3G offline atau error lain. */
@Composable
private fun ListErrorState(error: ListError, onRetry: () -> Unit, onOpenLibrary: () -> Unit) {
    when (error) {
        ListError.Offline -> MessageState(
            icon = SabuIcons.WifiOff,
            title = "Kamu sedang offline",
            body = "Pencarian eksternal butuh internet. Buku di Pustaka tetap bisa dibuka.",
            primaryAction = "Coba lagi" to onRetry,
            secondaryAction = "Buka Pustaka" to onOpenLibrary,
            muted = true,
            topPadding = 96.dp,
        )
        is ListError.Other -> MessageState(
            icon = SabuIcons.Refresh,
            title = "Belum bisa memuat buku",
            body = error.message,
            primaryAction = "Coba lagi" to onRetry,
            muted = true,
            topPadding = 96.dp,
        )
    }
}

// ---------- 3E: kerangka loading ----------

@Composable
private fun pulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    return alpha
}

@Composable
private fun SkeletonBox(width: Int, height: Int, radius: Int = 4) {
    Box(Modifier.size(width.dp, height.dp).background(SabuSkeleton, RoundedCornerShape(radius.dp)))
}

@Composable
private fun ResultSkeleton() {
    val widths = listOf(180 to 110, 150 to 90, 200 to 120, 160 to 80, 190 to 100, 140 to 96)
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(pulseAlpha())
            .semantics { contentDescription = "Memuat buku" },
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        widths.forEach { (a, b) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonBox(56, 84, radius = 8)
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(a, 14)
                    SkeletonBox(b, 12)
                    Spacer(Modifier.height(6.dp))
                    SkeletonBox(120, 10)
                }
            }
        }
    }
}

@Composable
private fun ShelfSkeleton() {
    Column(
        modifier = Modifier
            .padding(16.dp)
            .alpha(pulseAlpha())
            .semantics { contentDescription = "Memuat rekomendasi" },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(2) {
            SkeletonBox(160, 16)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonBox(112, 168, radius = 8)
                        SkeletonBox(90, 12)
                        SkeletonBox(60, 10)
                    }
                }
            }
        }
    }
}

// ---------- Preview ----------

private val previewUser = User(1, "Christian", "demo@sabu.id")
private val previewHikayat = listOf(
    ExternalBook("1", "Hikayat Hang Tuah", "Anonim", "Project Gutenberg", "epub", 1_800_000, coverColor = "#2F4B3A", libraryBookId = 6),
    ExternalBook("2", "Hikayat Abdullah", "Abdullah Munsyi", "Open Library", "pdf", 3_200_000, coverColor = "#5C4300"),
    ExternalBook("3", "Hikayat Raja-Raja Pasai", "Anonim", "Project Gutenberg", "epub", 900_000, coverColor = "#1E5A6B"),
    ExternalBook("4", "Hikayat Bayan Budiman", "Anonim", "Open Library", "epub", 1_100_000, coverColor = "#8A4B12"),
)

@Composable
private fun PreviewExplore(state: ExploreUiState) = SABUTheme(darkTheme = false) {
    ExploreScreen(state, previewUser, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview(name = "3A · Jelajah", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ExploreHomePreview() = PreviewExplore(
    ExploreUiState(
        sectionsLoading = false,
        sections = listOf(ExploreSection("popular", "Populer minggu ini", previewHikayat), ExploreSection("hikayat", "Hikayat & sastra lama", previewHikayat)),
    )
)

@Preview(name = "3B · Hasil pencarian", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ExploreResultsPreview() = PreviewExplore(
    ExploreUiState(mode = ExploreMode.Search, query = "hikayat", searchedQuery = "hikayat", results = previewHikayat)
)

@Preview(name = "3E · Loading", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ExploreLoadingPreview() = PreviewExplore(
    ExploreUiState(mode = ExploreMode.Search, query = "hikayat", resultsLoading = true)
)

@Preview(name = "3F · Tidak ada hasil", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ExploreEmptyPreview() = PreviewExplore(
    ExploreUiState(mode = ExploreMode.Search, query = "hikayat kancil 3", searchedQuery = "hikayat kancil 3")
)

@Preview(name = "3G · Offline", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ExploreOfflinePreview() = PreviewExplore(
    ExploreUiState(mode = ExploreMode.Search, query = "hikayat", searchedQuery = "hikayat", resultsError = ListError.Offline)
)
