package com.sekusarisu.nenami.ui.screen.terminal

import android.util.Log
import android.view.MotionEvent
import com.termux.terminal.TerminalEmulator
import com.termux.view.TerminalView

private const val DECSET_BIT_MOUSE_TRACKING_BUTTON_EVENT = 1 shl 7
private const val DECSET_BIT_MOUSE_PROTOCOL_SGR = 1 shl 9

// Termux 的公开接口只能判断是否启用鼠标跟踪，无法区分拖动和 SGR 模式。
private val decSetFlagsField by lazy {
    try {
        TerminalEmulator::class.java.getDeclaredField("mCurrentDecSetFlags").apply {
            isAccessible = true
        }
    } catch (e: NoSuchFieldException) {
        Log.w("TerminalMouse", "无法读取 Termux 鼠标模式", e)
        null
    }
}

internal fun handleTouchAsTerminalMouse(
        event: MotionEvent,
        terminalView: TerminalView?,
        sendRawInput: (ByteArray) -> Unit
) {
    val view = terminalView ?: return
    val session = view.currentSession ?: return
    val emulator = session.emulator ?: return
    if (!emulator.isMouseTrackingActive()) return

    val action = event.actionMasked
    val flags = decSetFlagsField?.getInt(emulator) ?: 0
    val trackingMove = flags and DECSET_BIT_MOUSE_TRACKING_BUTTON_EVENT != 0
    val buttonAndPressed =
            when (action) {
                MotionEvent.ACTION_DOWN -> TerminalEmulator.MOUSE_LEFT_BUTTON to true
                MotionEvent.ACTION_UP -> TerminalEmulator.MOUSE_LEFT_BUTTON to false
                MotionEvent.ACTION_CANCEL -> TerminalEmulator.MOUSE_LEFT_BUTTON to false
                MotionEvent.ACTION_MOVE -> {
                    if (!trackingMove) return
                    TerminalEmulator.MOUSE_LEFT_BUTTON_MOVED to true
                }
                else -> return
            }

    val point = view.getColumnAndRow(event, false)
    if (point.size < 2) return
    val column = (point[0] + 1).coerceIn(1, emulator.mColumns)
    val row = (point[1] + 1).coerceIn(1, emulator.mRows)
    val sgr = flags and DECSET_BIT_MOUSE_PROTOCOL_SGR != 0
    val encoded =
            encodeMouseEventBytes(
                    mouseButton = buttonAndPressed.first,
                    column = column,
                    row = row,
                    pressed = buttonAndPressed.second,
                    useSgrProtocol = sgr
            ) ?: return
    sendRawInput(encoded)
}

private fun encodeMouseEventBytes(
        mouseButton: Int,
        column: Int,
        row: Int,
        pressed: Boolean,
        useSgrProtocol: Boolean
): ByteArray? {
    if (useSgrProtocol) {
        return "\u001b[<$mouseButton;$column;$row${if (pressed) 'M' else 'm'}".toByteArray()
    }

    val buttonCode = if (pressed) mouseButton else 3
    if (column > 255 - 32 || row > 255 - 32) return null
    return byteArrayOf(
            27,
            '['.code.toByte(),
            'M'.code.toByte(),
            (32 + buttonCode).toByte(),
            (32 + column).toByte(),
            (32 + row).toByte()
    )
}
