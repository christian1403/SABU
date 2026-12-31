package com.example.sabu.ui.importbook

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sabu.BuildConfig
import com.example.sabu.data.model.BookFormat
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.PickedFile
import com.example.sabu.data.model.formatFileSize
import com.example.sabu.ui.auth.AuthTextField
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.components.rememberNotificationPermissionRequest
import com.example.sabu.ui.theme.SABUTheme
import com.example.sabu.ui.theme.SabuChipMuted
import com.example.sabu.ui.theme.SabuInk
import com.example.sabu.ui.theme.SabuOnPdfContainer
import com.example.sabu.ui.theme.SabuPaper
import com.example.sabu.ui.theme.SabuPdfContainer
import com.example.sabu.ui.theme.SabuSuccess
import com.example.sabu.ui.theme.SabuTealContainer
import com.example.sabu.ui.theme.SabuTealDeep
import com.example.sabu.ui.theme.SabuTrack

private const val SUPPORTED_FORMATS_NOTE = "SABU saat ini membuka file EPUB dan PDF."

@Composable
fun ImportFlowHost(viewModel: ImportViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.onFilesPicked(uris.map { readPickedFile(context, it) })
    }
    val launchPicker: () -> Unit = {
        try {
            picker.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            viewModel.onFilesPicked(emptyList())
        }
    }
    val requestNotificationPermission = rememberNotificationPermissionRequest()
    val coverPicker = rememberCoverPicker(
        onPicked = viewModel::onCoverPicked,
        onUnavailable = viewModel::onCoverUnavailable,
        onRemove = viewModel::removeCover,
    )

    ImportSheet(
        step = state.step,
        categories = state.categories,
        onDismiss = viewModel::dismiss,
        onPickFiles = { requestNotificationPermission(launchPicker) },
        onUseSamples = { files -> requestNotificationPermission { viewModel.onFilesPicked(files) } },
        onTitleChange = viewModel::onTitleChange,
        onAuthorChange = viewModel::onAuthorChange,
        onToggleCategory = viewModel::toggleCategory,
        onNewCategory = viewModel::openNewCategory,
        onCoverActions = coverPicker,
        onConfirmReview = viewModel::confirmReview,
        onCancelRemaining = viewModel::cancelRemaining,
    )

    (state.step as? ImportStep.Unsupported)?.let { step ->
        UnsupportedFormatDialog(
            step = step,
            onSkip = viewModel::skipUnsupported,
            onPickAnother = { viewModel.start(); launchPicker() },
            onDismiss = viewModel::dismiss,
        )
    }

    state.newCategoryDialog?.let { dialog ->
        NewCategoryDialog(
            state = dialog,
            onNameChange = viewModel::onNewCategoryNameChange,
            onSave = viewModel::saveNewCategory,
            onDismiss = viewModel::closeNewCategory,
        )
    }

    state.detailSummary?.let { summary ->
        ImportSummaryDialog(summary = summary, onDismiss = viewModel::hideDetails)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportSheet(
    step: ImportStep,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onPickFiles: () -> Unit,
    onUseSamples: (List<PickedFile>) -> Unit,
    onTitleChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onToggleCategory: (Long) -> Unit,
    onNewCategory: () -> Unit,
    onCoverActions: CoverActions,
    onConfirmReview: () -> Unit,
    onCancelRemaining: () -> Unit,
) {
    if (step !is ImportStep.Intro && step !is ImportStep.Review && step !is ImportStep.Progress) return

    val inProgress by rememberUpdatedState(step is ImportStep.Progress)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !inProgress },
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            when (step) {
                ImportStep.Intro -> IntroContent(onPickFiles, onDismiss, onUseSamples)
                is ImportStep.Review -> ReviewContent(
                    step, categories, onTitleChange, onAuthorChange, onToggleCategory, onNewCategory, onCoverActions, onDismiss, onConfirmReview,
                )
                is ImportStep.Progress -> ProgressContent(step, onCancelRemaining)
                else -> Unit
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun IntroContent(onPickFiles: () -> Unit, onLater: () -> Unit, onUseSamples: (List<PickedFile>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SheetTitle("Impor buku")
        Text(
            "Pilih file dari penyimpanan perangkatmu. Bisa satu atau beberapa file sekaligus.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Format yang didukung")
            FormatRow(BookFormat.EPUB, "EPUB (.epub)", "Teks menyesuaikan layar & ukuran huruf")
            FormatRow(BookFormat.PDF, "PDF (.pdf)", "Tata letak halaman tetap seperti aslinya")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(SabuIcons.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                "SABU menyimpan salinan. File aslimu tidak berubah.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column {
            Button(onClick = onPickFiles, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(SabuIcons.Import, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pilih file", fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth()) {
                Text("Nanti saja", fontWeight = FontWeight.SemiBold)
            }
        }
        if (BuildConfig.USE_DUMMY_LIBRARY) {
            HorizontalDivider()
            Text(
                "Mode dummy · coba tanpa file sungguhan:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onUseSamples(SampleFiles.single) }, modifier = Modifier.weight(1f)) {
                    Text("1 file contoh")
                }
                OutlinedButton(onClick = { onUseSamples(SampleFiles.multiple) }, modifier = Modifier.weight(1f)) {
                    Text("5 file contoh")
                }
            }
        }
    }
}

@Composable
private fun FormatBadge(format: BookFormat?, modifier: Modifier = Modifier) {
    val (bg, fg) = when (format) {
        BookFormat.PDF -> SabuPdfContainer to SabuOnPdfContainer
        else -> SabuTealContainer to SabuTealDeep
    }
    Box(
        modifier = modifier.size(40.dp).background(bg, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(format?.label ?: "?", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, color = fg)
    }
}

@Composable
private fun FormatRow(format: BookFormat, title: String, description: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FormatBadge(format)
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SabuInk)
            Text(description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val COVER_COLORS = listOf(0xFF47473F, 0xFF2F4B3A, 0xFF1E5A6B, 0xFF6B3A0A, 0xFF004E5D).map { Color(it) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewContent(
    step: ImportStep.Review,
    categories: List<Category>,
    onTitleChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onToggleCategory: (Long) -> Unit,
    onNewCategory: () -> Unit,
    coverActions: CoverActions,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val file = step.file
    val coverPreview = rememberCoverPreview(step.coverUri)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SheetTitle("Periksa detail buku")

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(108.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(COVER_COLORS[Math.floorMod(file.name.hashCode(), COVER_COLORS.size)]),
                contentAlignment = Alignment.BottomStart,
            ) {
                when (coverPreview) {
                    is CoverPreview.Ready -> Image(
                        bitmap = coverPreview.bitmap,
                        contentDescription = "Sampul buku",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    CoverPreview.Loading -> CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center).size(20.dp),
                        strokeWidth = 2.dp,
                        color = SabuPaper,
                    )
                    else -> Text(
                        step.title.ifBlank { "Tanpa judul" },
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        color = SabuPaper,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(6.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val meta = listOfNotNull("LOKAL", file.format?.label, formatFileSize(file.sizeBytes)).joinToString(" · ")
                Text(
                    meta,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    color = SabuInk,
                    modifier = Modifier.background(SabuChipMuted, RoundedCornerShape(4.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                )
                Text(file.name, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Judul diambil dari nama file", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        CoverSection(
            hasCover = step.coverUri != null,
            error = step.coverError
                ?: if (coverPreview == CoverPreview.Failed) "Gambar ini tidak bisa dibaca. Pilih gambar lain." else null,
            actions = coverActions,
        )

        AuthTextField(value = step.title, onValueChange = onTitleChange, label = "Judul", error = step.titleError)
        AuthTextField(value = step.author, onValueChange = onAuthorChange, label = "Penulis", placeholder = "Belum diketahui")

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Kategori")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { category ->
                    val selected = category.id in step.selectedCategoryIds
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleCategory(category.id) },
                        label = { Text(category.name, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = if (selected) {
                            { Icon(SabuIcons.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                        } else null,
                    )
                }
                AssistChip(
                    onClick = onNewCategory,
                    label = { Text("Kategori baru", fontWeight = FontWeight.SemiBold) },
                    leadingIcon = { Icon(SabuIcons.Plus, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                    colors = AssistChipDefaults.assistChipColors(
                        labelColor = MaterialTheme.colorScheme.primary,
                        leadingIconContentColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = onCancel) { Text("Batal", fontWeight = FontWeight.SemiBold) }
            Button(onClick = onConfirm) { Text("Tambahkan ke Pustaka", fontWeight = FontWeight.SemiBold) }
        }
    }
}

class CoverActions(
    val pickFromGallery: () -> Unit,
    val pickFromFiles: () -> Unit,
    val takePhoto: () -> Unit,
    val remove: () -> Unit,
) {
    companion object {
        val None = CoverActions({}, {}, {}, {})
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverSection(hasCover: Boolean, error: String?, actions: CoverActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Sampul (opsional)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
                onClick = actions.pickFromGallery,
                label = { Text(if (hasCover) "Ganti dari galeri" else "Galeri", fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(SabuIcons.Image, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            )
            AssistChip(
                onClick = actions.pickFromFiles,
                label = { Text("File", fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(SabuIcons.Folder, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            )
            AssistChip(
                onClick = actions.takePhoto,
                label = { Text(if (hasCover) "Foto ulang" else "Kamera", fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(SabuIcons.Camera, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            )
            if (hasCover) {
                AssistChip(
                    onClick = actions.remove,
                    label = { Text("Hapus", fontWeight = FontWeight.SemiBold) },
                    leadingIcon = { Icon(SabuIcons.Close, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                    colors = AssistChipDefaults.assistChipColors(
                        labelColor = MaterialTheme.colorScheme.error,
                        leadingIconContentColor = MaterialTheme.colorScheme.error,
                    ),
                )
            }
        }
        error?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun ProgressContent(step: ImportStep.Progress, onCancelRemaining: () -> Unit) {
    val percent = (step.overallProgress * 100).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SheetTitle(
            if (step.finishedCount == step.total) "Impor selesai"
            else "Mengimpor ${step.currentNumber} dari ${step.total}",
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearProgressIndicator(
                progress = { step.overallProgress },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                trackColor = SabuTrack,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
            )
            Text(
                "$percent% · jangan tutup SABU sampai selesai",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Column(Modifier.heightIn(max = 336.dp).verticalScroll(rememberScrollState())) {
            step.items.forEach { ImportItemRow(it) }
        }
        OutlinedButton(
            onClick = onCancelRemaining,
            enabled = step.finishedCount < step.total,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (step.total == 1) "Batalkan" else "Batalkan sisanya", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ImportItemRow(item: ImportItem) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when (item.status) {
                ImportStatus.Done -> Icon(SabuIcons.Check, contentDescription = null, tint = SabuSuccess)
                ImportStatus.Copying -> CircularProgressIndicator(
                    progress = { item.progress.coerceAtLeast(0.05f) },
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                    trackColor = SabuTrack,
                )
                ImportStatus.Waiting -> Icon(SabuIcons.Clock, contentDescription = null, tint = muted)
                ImportStatus.Failed -> Icon(SabuIcons.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                ImportStatus.Cancelled -> Icon(SabuIcons.Close, contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                item.file.name,
                fontSize = 14.sp,
                fontWeight = if (item.status == ImportStatus.Copying) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.error?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
        }
        val (label, color) = when (item.status) {
            ImportStatus.Done -> "Selesai" to SabuSuccess
            ImportStatus.Copying -> "Menyalin…" to muted
            ImportStatus.Waiting -> "Menunggu" to muted
            ImportStatus.Failed -> "Gagal" to MaterialTheme.colorScheme.error
            ImportStatus.Cancelled -> "Dibatalkan" to muted
        }
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (item.status == ImportStatus.Done || item.status == ImportStatus.Failed) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
        )
    }
}

@Composable
private fun UnsupportedFormatDialog(
    step: ImportStep.Unsupported,
    onSkip: () -> Unit,
    onPickAnother: () -> Unit,
    onDismiss: () -> Unit,
) {
    val names = step.unsupported.map { it.name }
    val message = buildString {
        if (names.size == 1) append("“${names.single()}” tidak bisa diimpor. ")
        else append("${names.size} file tidak bisa diimpor: ${names.joinToString { "“$it”" }}. ")
        append(SUPPORTED_FORMATS_NOTE)
        if (step.supported.isNotEmpty()) {
            append("\n\n${step.supported.size} file lainnya tetap bisa diimpor.")
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(SabuIcons.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Format file ini belum bisa dibaca", textAlign = TextAlign.Center) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onPickAnother) { Text("Pilih file lain", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onSkip) {
                Text(if (step.supported.isEmpty()) "Batal" else "Lewati", fontWeight = FontWeight.SemiBold)
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    )
}

@Composable
internal fun NewCategoryDialog(
    state: NewCategoryDialogState,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    title: String = "Kategori baru",
    confirmLabel: String = "Buat",
) {
    AlertDialog(
        onDismissRequest = { if (!state.isSaving) onDismiss() },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = state.name,
                onValueChange = onNameChange,
                label = { Text("Nama kategori") },
                placeholder = { Text("mis. Sejarah") },
                singleLine = true,
                enabled = !state.isSaving,
                isError = state.error != null,
                supportingText = state.error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(8.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !state.isSaving) {
                if (state.isSaving) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSaving) { Text("Batal", fontWeight = FontWeight.SemiBold) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    )
}

@Composable
private fun ImportSummaryDialog(summary: ImportSummary, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hasil impor") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummarySection("Ditambahkan", summary.added.map { it.title })
                SummarySection("Kategori gagal disimpan", summary.categoryNotSaved.map { it.title })
                SummarySection("Dilewati, format tidak didukung", summary.skipped.map { it.name })
                SummarySection("Gagal", summary.failed.map { (file, reason) -> "${file.name}: $reason" })
                SummarySection("Dibatalkan", summary.cancelled.map { it.name })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", fontWeight = FontWeight.SemiBold) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    )
}

@Composable
private fun SummarySection(title: String, lines: List<String>) {
    if (lines.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$title (${lines.size})", fontWeight = FontWeight.SemiBold)
        lines.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun PreviewSheet(content: @Composable () -> Unit) = SABUTheme(darkTheme = false) {
    Column(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(24.dp),
    ) { content() }
}

@Preview(name = "4A · Mulai impor", widthDp = 390)
@Composable
private fun IntroPreview() = PreviewSheet { IntroContent({}, {}, {}) }

@Preview(name = "4C · Periksa detail", widthDp = 390)
@Composable
private fun ReviewPreview() = PreviewSheet {
    ReviewContent(
        step = ImportStep.Review(SampleFiles.single.single(), title = "Catatan Kuliah", selectedCategoryIds = setOf(4)),
        categories = listOf(Category(1, "Novel"), Category(2, "Hikayat"), Category(4, "Kuliah"), Category(5, "Puisi")),
        {}, {}, {}, {}, CoverActions.None, {}, {},
    )
}

@Preview(name = "4D · Progres", widthDp = 390)
@Composable
private fun ProgressPreview() = PreviewSheet {
    val files = SampleFiles.multiple.filter { it.isSupported }
    ProgressContent(
        ImportStep.Progress(
            listOf(
                ImportItem(files[0], ImportStatus.Done, 1f),
                ImportItem(files[1], ImportStatus.Copying, 0.4f),
                ImportItem(files[2]),
                ImportItem(files[3]),
            )
        ),
        onCancelRemaining = {},
    )
}
