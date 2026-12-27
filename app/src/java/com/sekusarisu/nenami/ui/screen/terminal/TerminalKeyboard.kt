package com.sekusarisu.nenami.ui.screen.terminal

import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sekusarisu.nenami.ui.screen.soundClick

private data class ToolbarKey(val label: String, val keyCode: Int? = null) {
    fun bytes(cursorApp: Boolean): ByteArray =
        if (keyCode == null) label.toByteArray()
        else checkNotNull(terminalKeyBytes(keyCode, cursorApp))
}

private val ROW1_KEYS =
        listOf(
                ToolbarKey("ESC", KeyEvent.KEYCODE_ESCAPE),
                ToolbarKey("/"),
                ToolbarKey("|"),
                ToolbarKey("-"),
                ToolbarKey("HOME", KeyEvent.KEYCODE_MOVE_HOME),
                ToolbarKey("↑", KeyEvent.KEYCODE_DPAD_UP),
                ToolbarKey("END", KeyEvent.KEYCODE_MOVE_END),
                ToolbarKey("PGUP", KeyEvent.KEYCODE_PAGE_UP),
        )

private val ROW2_ARROW_KEYS =
        listOf(
                ToolbarKey("←", KeyEvent.KEYCODE_DPAD_LEFT),
                ToolbarKey("↓", KeyEvent.KEYCODE_DPAD_DOWN),
                ToolbarKey("→", KeyEvent.KEYCODE_DPAD_RIGHT),
                ToolbarKey("PGDN", KeyEvent.KEYCODE_PAGE_DOWN),
        )

private val FN_ROW1_KEYS =
        listOf(
                ToolbarKey("F1", KeyEvent.KEYCODE_F1),
                ToolbarKey("F2", KeyEvent.KEYCODE_F2),
                ToolbarKey("F3", KeyEvent.KEYCODE_F3),
                ToolbarKey("F4", KeyEvent.KEYCODE_F4),
                ToolbarKey("F5", KeyEvent.KEYCODE_F5),
                ToolbarKey("F6", KeyEvent.KEYCODE_F6),
        )

private val FN_ROW2_KEYS =
        listOf(
                ToolbarKey("F7", KeyEvent.KEYCODE_F7),
                ToolbarKey("F8", KeyEvent.KEYCODE_F8),
                ToolbarKey("F9", KeyEvent.KEYCODE_F9),
                ToolbarKey("F10", KeyEvent.KEYCODE_F10),
                ToolbarKey("F11", KeyEvent.KEYCODE_F11),
                ToolbarKey("F12", KeyEvent.KEYCODE_F12),
        )

private val BTN_PADDING = PaddingValues(horizontal = 1.dp)
private val BTN_HEIGHT = 36.dp

@Composable
internal fun SpecialKeysToolbar(
        ctrlActive: Boolean,
        altActive: Boolean,
        fnMode: Boolean,
        onKey: (ByteArray) -> Unit,
        onToggleCtrl: () -> Unit,
        onToggleAlt: () -> Unit,
        onToggleFn: () -> Unit,
        isCursorAppMode: () -> Boolean,
        modifier: Modifier = Modifier
) {
    @Composable
    fun KeyBtn(key: ToolbarKey, modifier: Modifier) {
        ToolbarButton(key.label, modifier = modifier) { onKey(key.bytes(isCursorAppMode())) }
    }

    Column(modifier = modifier.padding(horizontal = 2.dp, vertical = 2.dp)) {
        if (fnMode) {
            Row(Modifier.fillMaxWidth()) {
                FN_ROW1_KEYS.forEach { KeyBtn(it, Modifier.weight(1f)) }
                ToolbarButton("FN", true, Modifier.weight(1f), onToggleFn)
            }
            Row(Modifier.fillMaxWidth()) {
                FN_ROW2_KEYS.forEach { KeyBtn(it, Modifier.weight(1f)) }
                KeyboardButton(Modifier.weight(1f))
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                ROW1_KEYS.take(5).forEach { KeyBtn(it, Modifier.weight(0.8f)) }
                ROW1_KEYS.drop(5).forEach { KeyBtn(it, Modifier.weight(1f)) }
                ToolbarButton("FN", false, Modifier.weight(1f), onToggleFn)
            }
            Row(Modifier.fillMaxWidth()) {
                KeyBtn(ToolbarKey("TAB", KeyEvent.KEYCODE_TAB), Modifier.weight(1f))
                ToolbarButton("CTRL", ctrlActive, Modifier.weight(1f), onToggleCtrl)
                ToolbarButton("ALT", altActive, Modifier.weight(1f), onToggleAlt)
                ROW2_ARROW_KEYS.forEach { KeyBtn(it, Modifier.weight(1f)) }
                KeyboardButton(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ToolbarButton(
    label: String,
    active: Boolean = false,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val normalColor = MaterialTheme.colorScheme.onPrimaryContainer
    TextButton(
            onClick = soundClick { onClick() },
            modifier = modifier.height(BTN_HEIGHT),
            contentPadding = BTN_PADDING,
            border = if (active) BorderStroke(1.dp, activeColor) else null
    ) {
        Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) activeColor else normalColor,
                maxLines = 1
        )
    }
}

@Composable
private fun KeyboardButton(modifier: Modifier) {
    val context = LocalContext.current
    IconButton(
            onClick = soundClick {
                val imm = context.getSystemService(InputMethodManager::class.java)
                @Suppress("DEPRECATION")
                imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0)
            },
            modifier = modifier.height(BTN_HEIGHT)
    ) {
        Icon(
                imageVector = Icons.Filled.Keyboard,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp)
        )
    }
}
