package com.example.sabu.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object SabuIcons {

    private fun strokeIcon(name: String, filled: Boolean = false, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private val openBook: PathBuilder.() -> Unit = {
        moveTo(4f, 6f); curveTo(7f, 4.5f, 10f, 4.5f, 12f, 6.5f); verticalLineTo(19.5f)
        curveTo(10f, 17.5f, 7f, 17.5f, 4f, 19f); close()
        moveTo(20f, 6f); curveTo(17f, 4.5f, 14f, 4.5f, 12f, 6.5f); verticalLineTo(19.5f)
        curveTo(14f, 17.5f, 17f, 17.5f, 20f, 19f); close()
    }

    val Library: ImageVector by lazy { strokeIcon("library", filled = true, block = openBook) }
    val LibraryOutline: ImageVector by lazy { strokeIcon("library_outline", block = openBook) }

    val Explore: ImageVector by lazy {
        strokeIcon("explore") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 3f, 12f)
            arcTo(9f, 9f, 0f, true, true, 21f, 12f)
            close()
            moveTo(15.5f, 8.5f); lineTo(13.5f, 13.5f); lineTo(8.5f, 15.5f); lineTo(10.5f, 10.5f); close()
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("search") {
            moveTo(17f, 11f)
            arcTo(6f, 6f, 0f, true, true, 5f, 11f)
            arcTo(6f, 6f, 0f, true, true, 17f, 11f)
            close()
            moveTo(20f, 20f); lineTo(15.5f, 15.5f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("close") { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
    }

    val Import: ImageVector by lazy {
        strokeIcon("import") {
            moveTo(14f, 3f); horizontalLineTo(7f); arcTo(2f, 2f, 0f, false, false, 5f, 5f)
            verticalLineTo(19f); arcTo(2f, 2f, 0f, false, false, 7f, 21f)
            horizontalLineTo(17f); arcTo(2f, 2f, 0f, false, false, 19f, 19f)
            verticalLineTo(8f); close()
            moveTo(14f, 3f); verticalLineTo(8f); horizontalLineTo(19f)
            moveTo(12f, 18f); verticalLineTo(12f)
            moveTo(9f, 14f); lineTo(12f, 11f); lineTo(15f, 14f)
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("info") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 3f, 12f)
            arcTo(9f, 9f, 0f, true, true, 21f, 12f)
            close()
            moveTo(12f, 11f); lineTo(12f, 16f)
            moveTo(12f, 7.8f); lineTo(12f, 8.2f)
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("plus") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }
    }

    val Clock: ImageVector by lazy {
        strokeIcon("clock") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 3f, 12f)
            arcTo(9f, 9f, 0f, true, true, 21f, 12f)
            close()
            moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15f, 14f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon("arrow_back") { moveTo(15f, 6f); lineTo(9f, 12f); lineTo(15f, 18f) }
    }

    private val folder: PathBuilder.() -> Unit = {
        moveTo(3f, 7f); arcTo(2f, 2f, 0f, false, true, 5f, 5f); horizontalLineTo(9f); lineTo(11f, 7f)
        horizontalLineTo(19f); arcTo(2f, 2f, 0f, false, true, 21f, 9f); verticalLineTo(18f)
        arcTo(2f, 2f, 0f, false, true, 19f, 20f); horizontalLineTo(5f); arcTo(2f, 2f, 0f, false, true, 3f, 18f); close()
    }

    val FolderPlus: ImageVector by lazy {
        strokeIcon("folder_plus") { folder(); moveTo(12f, 10.5f); verticalLineTo(16.5f); moveTo(9f, 13.5f); horizontalLineTo(15f) }
    }

    val Folder: ImageVector by lazy {
        strokeIcon("folder") { folder() }
    }

    val FolderCheck: ImageVector by lazy {
        strokeIcon("folder_check") { folder(); moveTo(9f, 13.5f); lineTo(11.2f, 15.7f); lineTo(15f, 11.5f) }
    }

    val WifiOff: ImageVector by lazy {
        strokeIcon("wifi_off") {
            moveTo(2f, 8.5f); arcTo(15f, 15f, 0f, false, true, 22f, 8.5f)
            moveTo(5f, 12f); arcTo(10f, 10f, 0f, false, true, 19f, 12f)
            moveTo(8.5f, 15.5f); arcTo(5f, 5f, 0f, false, true, 15.5f, 15.5f)
            moveTo(12f, 19f); lineTo(12.01f, 19f)
            moveTo(3f, 3f); lineTo(21f, 21f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("refresh") {
            moveTo(20f, 12f); arcTo(8f, 8f, 0f, true, true, 17.7f, 6.3f)
            moveTo(20f, 4f); verticalLineTo(9f); horizontalLineTo(15f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("check") { moveTo(5f, 12f); lineTo(10f, 17f); lineTo(19f, 7f) }
    }

    val Error: ImageVector by lazy {
        strokeIcon("error") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 3f, 12f)
            arcTo(9f, 9f, 0f, true, true, 21f, 12f)
            close()
            moveTo(12f, 7.5f); lineTo(12f, 13f)
            moveTo(12f, 16.2f); lineTo(12f, 16.5f)
        }
    }

    val Visibility: ImageVector by lazy {
        strokeIcon("visibility") {
            moveTo(2f, 12f)
            curveTo(4.5f, 7f, 8f, 5f, 12f, 5f)
            curveTo(16f, 5f, 19.5f, 7f, 22f, 12f)
            curveTo(19.5f, 17f, 16f, 19f, 12f, 19f)
            curveTo(8f, 19f, 4.5f, 17f, 2f, 12f)
            close()
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, true, true, 9f, 12f)
            arcTo(3f, 3f, 0f, true, true, 15f, 12f)
            close()
        }
    }

    val Tune: ImageVector by lazy {
        strokeIcon("tune") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 17f); lineTo(20f, 17f)
            moveTo(9f, 4.5f); lineTo(9f, 9.5f)
            moveTo(15f, 14.5f); lineTo(15f, 19.5f)
        }
    }

    val SwipeHorizontal: ImageVector by lazy {
        strokeIcon("swipe_horizontal") {
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(8f, 8f); lineTo(4f, 12f); lineTo(8f, 16f)
            moveTo(16f, 8f); lineTo(20f, 12f); lineTo(16f, 16f)
        }
    }

    val SwipeVertical: ImageVector by lazy {
        strokeIcon("swipe_vertical") {
            moveTo(12f, 4f); lineTo(12f, 20f)
            moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
            moveTo(8f, 16f); lineTo(12f, 20f); lineTo(16f, 16f)
        }
    }

    val MoreVert: ImageVector by lazy {
        strokeIcon("more_vert") {
            moveTo(12f, 5.8f); lineTo(12f, 6.2f)
            moveTo(12f, 11.8f); lineTo(12f, 12.2f)
            moveTo(12f, 17.8f); lineTo(12f, 18.2f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("trash") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
            moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
            moveTo(10f, 11f); lineTo(10f, 16f)
            moveTo(14f, 11f); lineTo(14f, 16f)
        }
    }

    val Image: ImageVector by lazy {
        strokeIcon("image") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(4f, 16f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(15.5f, 12.5f); lineTo(20f, 17f)
            moveTo(16.5f, 8.8f); lineTo(16.5f, 9.2f)
        }
    }

    val Camera: ImageVector by lazy {
        strokeIcon("camera") {
            moveTo(3f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5.5f); lineTo(15f, 5.5f); lineTo(16.5f, 8f)
            lineTo(21f, 8f); lineTo(21f, 19f); lineTo(3f, 19f); close()
            moveTo(15.5f, 13.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 8.5f, 13.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 15.5f, 13.5f)
            close()
        }
    }

    val VisibilityOff: ImageVector by lazy {
        strokeIcon("visibility_off") {
            moveTo(2f, 12f)
            curveTo(4.5f, 7f, 8f, 5f, 12f, 5f)
            curveTo(16f, 5f, 19.5f, 7f, 22f, 12f)
            curveTo(19.5f, 17f, 16f, 19f, 12f, 19f)
            curveTo(8f, 19f, 4.5f, 17f, 2f, 12f)
            close()
            moveTo(3f, 3f); lineTo(21f, 21f)
        }
    }
}
