package com.monuk7735.nope.remote.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Wait this long after the last keystroke before mirroring to the TV. */
private const val LIVE_TYPING_DEBOUNCE_MS = 60L

/**
 * What turns the TV field from [old] into [new]: backspaces to the common prefix, then the
 * rest of [new]. Counts code points so an emoji is deleted with one backspace.
 */
internal fun imeDiff(old: String, new: String): Pair<Int, String> {
    var prefix = 0
    val max = minOf(old.length, new.length)
    while (prefix < max && old[prefix] == new[prefix]) prefix++
    if (prefix > 0 && Character.isHighSurrogate(old[prefix - 1])) prefix--
    return old.codePointCount(prefix, old.length) to new.substring(prefix)
}

/**
 * Phone keyboard for a TV text field. Text is mirrored to the TV live while typing: the
 * TV inserts whatever it receives, so only the change is sent ([onEdit] with a backspace
 * count and the new characters). The keyboard's Search key submits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TvKeyboardSheet(
    initialText: String,
    label: String?,
    onEdit: (deleteCount: Int, insert: String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val currentOnEdit by rememberUpdatedState(onEdit)

    var field by remember {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    var lastSent by remember { mutableStateOf(initialText) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    // Live typing: mirror the field to the TV shortly after each change.
    fun sendChange(edit: (Int, String) -> Unit) {
        val text = field.text
        if (text == lastSent) return
        val (deleteCount, insert) = imeDiff(lastSent, text)
        edit(deleteCount, insert)
        lastSent = text
    }

    LaunchedEffect(field.text) {
        if (field.text == lastSent) return@LaunchedEffect
        delay(LIVE_TYPING_DEBOUNCE_MS)
        sendChange(currentOnEdit)
    }

    fun flush() = sendChange(onEdit)

    fun submit() {
        flush()
        onSubmit()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = {
            flush()
            onDismiss()
        },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .imePadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Keyboard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = label?.takeIf { it.isNotBlank() } ?: "Typing on TV",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Text appears on the TV as you type",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = field,
                onValueChange = { field = it },
                singleLine = true,
                placeholder = { Text("Search or type…") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { submit() },
                    onDone = { submit() },
                    onGo = { submit() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AssistChip(
                    onClick = { field = TextFieldValue("") },
                    label = { Text("Clear") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Clear, null, Modifier.size(AssistChipDefaults.IconSize))
                    },
                )
                AssistChip(
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotEmpty()) {
                            val text = field.text + pasted
                            field = TextFieldValue(text, TextRange(text.length))
                        }
                    },
                    label = { Text("Paste") },
                    leadingIcon = {
                        Icon(Icons.Outlined.ContentPaste, null, Modifier.size(AssistChipDefaults.IconSize))
                    },
                )
                Spacer(Modifier.weight(1f))
                Button(onClick = { submit() }) {
                    Icon(Icons.AutoMirrored.Outlined.Send, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Search")
                }
            }
        }
    }
}
