package com.monuk7735.nope.remote.composables

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.session.TvApp
import com.monuk7735.nope.remote.session.TvAppCatalog

/**
 * Favourite TV apps; tap opens the app on the TV, long-press or ✎ edits the row.
 * [apps] is what to show; [seenApps] are apps observed on this TV (offered when adding).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppLauncherRow(
    apps: List<TvApp>,
    seenApps: List<TvApp>,
    onLaunch: (TvApp) -> Unit,
    onSave: (List<TvApp>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf(false) }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(apps, key = { it.packageName + it.link }) { app ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .combinedClickable(
                        onClick = { onLaunch(app) },
                        onLongClick = { editing = true },
                    ),
            ) {
                TvAppMonogram(app, size = 52)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .combinedClickable(onClick = { editing = true }),
            ) {
                Pebble(
                    shape = RoundedCornerShape(16.dp),
                    style = PebbleStyle.Ghost,
                    onClick = { editing = true },
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(
                        imageVector = if (apps.isEmpty()) Icons.Outlined.Add else Icons.Outlined.Edit,
                        contentDescription = "Edit apps",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (apps.isEmpty()) "Add apps" else "Edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (editing) {
        AppLauncherEditor(
            initial = apps,
            seenApps = seenApps,
            onDismiss = { editing = false },
            onSave = {
                onSave(it)
                editing = false
            },
        )
    }
}

@Composable
private fun AppLauncherEditor(
    initial: List<TvApp>,
    seenApps: List<TvApp>,
    onDismiss: () -> Unit,
    onSave: (List<TvApp>) -> Unit,
) {
    val list = remember { mutableStateListOf<TvApp>().apply { addAll(initial) } }
    var customInput by remember { mutableStateOf("") }

    val candidates = (seenApps + TvAppCatalog.suggestions)
        .distinctBy { it.packageName }
        .filter { c -> list.none { it.packageName == c.packageName } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TV apps") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                item {
                    Text(
                        "In the launcher",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (list.isEmpty()) {
                    item {
                        Text(
                            "No apps yet. Add some below.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
                itemsIndexed(list, key = { _, a -> "in-" + a.packageName + a.link }) { index, app ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        TvAppMonogram(app, size = 32)
                        Spacer(Modifier.width(10.dp))
                        Text(app.label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(enabled = index > 0, onClick = {
                            list.add(index - 1, list.removeAt(index))
                        }) { Icon(Icons.Outlined.ArrowUpward, "Move up") }
                        IconButton(enabled = index < list.lastIndex, onClick = {
                            list.add(index + 1, list.removeAt(index))
                        }) { Icon(Icons.Outlined.ArrowDownward, "Move down") }
                        IconButton(onClick = { list.removeAt(index) }) { Icon(Icons.Outlined.Close, "Remove") }
                    }
                }
                item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
                if (candidates.isNotEmpty()) {
                    item {
                        Text(
                            "Add (apps seen on this TV first)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(candidates, key = { "add-" + it.packageName }) { app ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(onClick = { list.add(app) })
                                .padding(vertical = 4.dp),
                        ) {
                            TvAppMonogram(app, size = 32)
                            Spacer(Modifier.width(10.dp))
                            Text(app.label, modifier = Modifier.weight(1f))
                            Icon(Icons.Outlined.Add, "Add")
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { customInput = it.trim() },
                        singleLine = true,
                        label = { Text("Other app: package or link") },
                        placeholder = { Text("com.example.app or https://…") },
                        trailingIcon = {
                            IconButton(enabled = customInput.isNotEmpty(), onClick = {
                                val input = customInput
                                val app = if (input.contains("://")) {
                                    TvApp(
                                        packageName = input,
                                        label = TvAppCatalog.prettify(
                                            input.substringAfter("://").substringBefore('/'),
                                        ),
                                        color = TvAppCatalog.resolve(input).color,
                                        link = input,
                                    )
                                } else {
                                    TvAppCatalog.resolve(input)
                                }
                                list.add(app)
                                customInput = ""
                            }) { Icon(Icons.Outlined.Add, "Add") }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(list.toList()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
