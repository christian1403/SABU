package com.example.sabu.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sabu.ui.theme.SabuApricot
import com.example.sabu.ui.theme.SabuInkMuted
import com.example.sabu.ui.theme.SabuPaper
import com.example.sabu.ui.theme.SabuTeal
import com.example.sabu.ui.theme.SabuTealContainer

/** Ikon tumpukan buku SABU (digambar ulang dari SVG di mockup, viewBox 96×96). */
@Composable
fun SabuLogoMark(modifier: Modifier = Modifier, size: Dp = 76.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(SabuTeal, RoundedCornerShape(size * 0.27f))
            .semantics { contentDescription = "Logo SABU" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.79f)) {
            val u = this.size.width / 96f
            fun book(x: Float, y: Float, w: Float, color: Color) {
                drawRoundRect(color, Offset(x * u, y * u), Size(w * u, 18 * u), CornerRadius(4 * u))
                drawRoundRect(SabuTeal, Offset((x + w - 12) * u, (y + 3) * u), Size(9 * u, 12 * u), CornerRadius(1.5f * u))
            }
            book(10f, 64f, 64f, SabuPaper)
            book(18f, 44f, 60f, SabuTealContainer)
            book(26f, 24f, 56f, SabuApricot)

            val star = Path().apply {
                moveTo(86 * u, 4 * u)
                lineTo(88.2f * u, 9.8f * u); lineTo(94 * u, 12 * u); lineTo(88.2f * u, 14.2f * u)
                lineTo(86 * u, 20 * u); lineTo(83.8f * u, 14.2f * u); lineTo(78 * u, 12 * u)
                lineTo(83.8f * u, 9.8f * u); close()
            }
            drawPath(star, SabuApricot)
        }
    }
}

/** Header kecil: logo 48dp + "SABU" (layar Daftar, mockup 1C). */
@Composable
fun SabuCompactHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SabuLogoMark(size = 48.dp)
        Text(
            text = "SABU",
            fontSize = 28.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.1.sp,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Logo + wordmark "SABU / Satuan Buku" seperti di header layar Masuk. */
@Composable
fun SabuBrandHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SabuLogoMark()
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "SABU",
                fontSize = 44.sp,
                lineHeight = 48.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.8.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "SATUAN BUKU",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.2.sp,
                color = SabuInkMuted,
            )
        }
    }
}
