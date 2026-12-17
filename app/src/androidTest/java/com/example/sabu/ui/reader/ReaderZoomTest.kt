package com.example.sabu.ui.reader

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.doubleClick
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.sabu.data.local.ReadingMode
import com.example.sabu.data.model.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderZoomTest {
    @get:Rule
    val rule = createComposeRule()

    private val document = object : BookDocument {
        override val pageCount = 3
        override fun pageAspect(index: Int) = 0.7f
        override suspend fun render(index: Int, widthPx: Int): Bitmap =
            Bitmap.createBitmap(widthPx, (widthPx / 0.7f).toInt(), Bitmap.Config.ARGB_8888)
        override fun close() = Unit
    }

    private var page by mutableIntStateOf(0)

    private fun show(mode: ReadingMode) {
        rule.setContent {
            ReaderScreen(
                state = ReaderUiState(
                    book = Book(id = 1, title = "Uji"),
                    mode = mode,
                    content = ReaderContent.Ready(document),
                    currentPage = page,
                ),
                onClose = {},
                onRetry = {},
                onPageChanged = { page = it },
                onToggleChrome = {},
                onOpenSettings = {},
                onCloseSettings = {},
                onModeChange = {},
            )
        }
        rule.waitForIdle()
    }

    private fun pageLeft(): Float =
        rule.onNodeWithContentDescription("Halaman 1").fetchSemanticsNode().positionInRoot.x

    @Test
    fun horizontal_doubleTapZoomsAndBlocksPageTurnUntilZoomedOut() {
        show(ReadingMode.Horizontal)
        val before = pageLeft()
        assertTrue(before >= 0f)

        rule.onRoot().performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        assertTrue("page should grow past the screen edge, x=${pageLeft()}", pageLeft() < 0f)

        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(0, page)

        rule.onRoot().performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        assertEquals(before, pageLeft(), 1f)

        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(1, page)
    }

    @Test
    fun horizontal_pinchZooms() {
        show(ReadingMode.Horizontal)
        rule.onRoot().performTouchInput {
            pinch(
                start0 = center - Offset(50f, 0f), end0 = center - Offset(300f, 0f),
                start1 = center + Offset(50f, 0f), end1 = center + Offset(300f, 0f),
            )
        }
        rule.waitForIdle()
        assertTrue("x=${pageLeft()}", pageLeft() < 0f)
        assertEquals(0, page)
    }

    @Test
    fun vertical_doubleTapZooms() {
        show(ReadingMode.Vertical)
        val before = pageLeft()
        rule.onRoot().performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        assertTrue("x=${pageLeft()}", pageLeft() < before - 100f)
    }
}
