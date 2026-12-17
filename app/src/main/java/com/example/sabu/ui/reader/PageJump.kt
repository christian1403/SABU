package com.example.sabu.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

internal fun parsePageInput(text: String, pageCount: Int): Int? {
    val number = text.trim().toIntOrNull() ?: return null
    return if (number in 1..pageCount) number - 1 else null
}

@Composable
internal fun GoToPageDialog(
    currentPage: Int,
    pageCount: Int,
    onGo: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = (currentPage + 1).toString()
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    val target = parsePageInput(input.text, pageCount)
    val showError = input.text.isNotBlank() && target == null
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun go(page: Int) {
        onGo(page)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lompat ke halaman") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { new -> input = new.copy(text = new.text.filter(Char::isDigit).take(6)) },
                    label = { Text("Nomor halaman") },
                    suffix = { Text("dari $pageCount") },
                    singleLine = true,
                    isError = showError,
                    supportingText = { Text(if (showError) "Isi angka 1 sampai $pageCount." else "Halaman sekarang: ${currentPage + 1}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { target?.let(::go) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { go(0) }, label = { Text("Halaman pertama") }, enabled = currentPage != 0)
                    AssistChip(onClick = { go(pageCount - 1) }, label = { Text("Terakhir") }, enabled = currentPage != pageCount - 1)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { target?.let(::go) }, enabled = target != null) { Text("Buka") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
