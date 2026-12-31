package com.example.sabu.ui.main

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.User
import com.example.sabu.data.remote.ApiClient
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.explore.ExploreRoute
import com.example.sabu.ui.explore.ExploreViewModel
import com.example.sabu.ui.importbook.ImportFlowHost
import com.example.sabu.ui.importbook.ImportSummary
import com.example.sabu.ui.importbook.ImportViewModel
import com.example.sabu.ui.library.LibraryRoute
import com.example.sabu.ui.library.LibraryViewModel
import com.example.sabu.ui.reader.ReaderRoute
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

enum class MainTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    Explore("Jelajah", SabuIcons.Explore, SabuIcons.Explore),
    Library("Pustaka", SabuIcons.LibraryOutline, SabuIcons.Library),
}

@Composable
fun MainScreen(user: User, onLogout: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Library) }
    val snackbar = remember { SnackbarHostState() }

    val libraryViewModel: LibraryViewModel = viewModel(key = "library-${user.id}", factory = LibraryViewModel.Factory)
    val importViewModel: ImportViewModel = viewModel(key = "import-${user.id}", factory = ImportViewModel.Factory)
    val exploreViewModel: ExploreViewModel = viewModel(key = "explore-${user.id}", factory = ExploreViewModel.Factory)

    var readingBook by rememberSaveable(stateSaver = BookSaver) { mutableStateOf<Book?>(null) }

    LaunchedEffect(importViewModel) {
        importViewModel.uiState.map { it.result }.filterNotNull().collect { summary ->
            importViewModel.consumeResult()
            if (summary.added.isNotEmpty()) {
                tab = MainTab.Library
                libraryViewModel.onBooksImported(summary.added.map { it.id }.toSet())
            }
            val (message, action) = importSnackbarText(summary) ?: return@collect
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) {
                if (action == ACTION_READ) readingBook = summary.added.first() else importViewModel.showDetails()
            }
        }
    }

    LaunchedEffect(libraryViewModel) {
        libraryViewModel.uiState.map { it.message }.filterNotNull().collect { message ->
            libraryViewModel.consumeMessage()
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    LaunchedEffect(exploreViewModel) {
        exploreViewModel.uiState.map { it.message }.filterNotNull().collect { message ->
            exploreViewModel.consumeMessage()
            if (message.isNewInLibrary) {
                libraryViewModel.onBooksImported(setOf(message.book.id))
            } else {
                libraryViewModel.refresh()
            }
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message.text, actionLabel = ACTION_OPEN_LIBRARY, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) tab = MainTab.Library
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { item ->
                    val selected = item == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { tab = item },
                        icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                        label = { Text(item.label, fontWeight = FontWeight.SemiBold) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when (tab) {
            MainTab.Library -> LibraryRoute(
                user = user,
                onLogout = onLogout,
                onImportClick = importViewModel::start,
                onBookClick = { readingBook = it },
                modifier = contentModifier,
                viewModel = libraryViewModel,
            )
            MainTab.Explore -> ExploreRoute(
                user = user,
                viewModel = exploreViewModel,
                onLogout = onLogout,
                onOpenLibrary = { tab = MainTab.Library },
                modifier = contentModifier,
            )
        }
    }

    ImportFlowHost(importViewModel)

    readingBook?.let { book ->
        ReaderRoute(book = book, onClose = { readingBook = null })
    }
}

private val BookSaver = Saver<Book?, String>(
    save = { book -> book?.let { ApiClient.json.encodeToString(Book.serializer(), it) } ?: "" },
    restore = { raw -> raw.takeIf { it.isNotEmpty() }?.let { ApiClient.json.decodeFromString(Book.serializer(), it) } },
)

private const val ACTION_READ = "Baca"
private const val ACTION_DETAILS = "Lihat detail"
private const val ACTION_OPEN_LIBRARY = "Buka"

private fun importSnackbarText(summary: ImportSummary): Pair<String, String?>? {
    val added = summary.added.size
    val notAdded = summary.notAddedCount
    return when {
        added == 0 && notAdded == 0 -> null
        summary.categoryNotSaved.isNotEmpty() && notAdded == 0 ->
            "$added buku ditambahkan, tetapi kategorinya gagal disimpan" to ACTION_DETAILS
        added == 1 && notAdded == 0 -> "Buku masuk ke Pustaka" to ACTION_READ
        notAdded == 0 -> "$added buku ditambahkan" to null
        added == 0 -> "Tidak ada buku yang ditambahkan" to ACTION_DETAILS
        else -> "$added buku ditambahkan, $notAdded dilewati" to ACTION_DETAILS
    }
}
