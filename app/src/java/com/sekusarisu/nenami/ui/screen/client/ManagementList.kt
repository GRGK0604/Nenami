package com.sekusarisu.nenami.ui.screen.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sekusarisu.nenami.R
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun <T> ManagementList(
    rows: List<T>,
    key: (T) -> String,
    emptyMessage: Int,
    sorting: Boolean,
    busy: Boolean,
    onCommit: (List<String>) -> Unit,
    sortCard: @Composable (T, Boolean, Modifier) -> Unit,
    card: @Composable (T) -> Unit
) {
    val listState = rememberLazyListState()
    var ordered by remember(rows, sorting) { mutableStateOf(rows) }
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        if (sorting && !busy) ordered = ordered.moveItem(from.index, to.index)
    }
    if (rows.isEmpty()) {
        Text(stringResource(emptyMessage), style = MaterialTheme.typography.bodyMedium)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(if (sorting) ordered else rows, key = key) { item ->
            if (sorting) {
                ReorderableItem(state = reorder, key = key(item)) { dragging ->
                    sortCard(
                        item, dragging,
                        Modifier.longPressDraggableHandle(
                            enabled = !busy,
                            onDragStopped = { onCommit(ordered.map(key)) }
                        )
                    )
                }
            } else {
                card(item)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
internal fun SortToggle(checked: Boolean, busy: Boolean, onChange: (Boolean) -> Unit) {
    Text(stringResource(R.string.management_sort_mode), style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.width(8.dp))
    Switch(checked = checked, enabled = !busy, onCheckedChange = onChange)
}

@Composable
internal fun SortHint(sorting: Boolean, saving: Boolean) {
    val message = when {
        saving -> R.string.management_reordering
        sorting -> R.string.management_sort_mode_hint
        else -> return
    }
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(Modifier.height(8.dp))
}
