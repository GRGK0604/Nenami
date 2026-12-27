package com.sekusarisu.nenami.ui.screen.terminal

import android.view.KeyEvent

internal fun terminalKeyBytes(keyCode: Int, cursorApp: Boolean): ByteArray? =
    when (keyCode) {
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER -> byteArrayOf(13) // CR
        KeyEvent.KEYCODE_DEL -> byteArrayOf(127) // DEL (backspace)
        KeyEvent.KEYCODE_FORWARD_DEL -> byteArrayOf(27, 91, 51, 126) // ESC [ 3 ~
        KeyEvent.KEYCODE_ESCAPE -> byteArrayOf(27)
        KeyEvent.KEYCODE_TAB -> byteArrayOf(9) // HT
        // 方向键：Application Cursor Keys 模式下 ESC O x，Normal 模式下 ESC [ x
        KeyEvent.KEYCODE_DPAD_UP    -> if (cursorApp) byteArrayOf(27, 79, 65) else byteArrayOf(27, 91, 65)
        KeyEvent.KEYCODE_DPAD_DOWN  -> if (cursorApp) byteArrayOf(27, 79, 66) else byteArrayOf(27, 91, 66)
        KeyEvent.KEYCODE_DPAD_RIGHT -> if (cursorApp) byteArrayOf(27, 79, 67) else byteArrayOf(27, 91, 67)
        KeyEvent.KEYCODE_DPAD_LEFT  -> if (cursorApp) byteArrayOf(27, 79, 68) else byteArrayOf(27, 91, 68)
        KeyEvent.KEYCODE_MOVE_HOME -> byteArrayOf(27, 91, 72) // ESC [ H
        KeyEvent.KEYCODE_MOVE_END -> byteArrayOf(27, 91, 70) // ESC [ F
        KeyEvent.KEYCODE_PAGE_UP -> byteArrayOf(27, 91, 53, 126) // ESC [ 5 ~
        KeyEvent.KEYCODE_PAGE_DOWN -> byteArrayOf(27, 91, 54, 126) // ESC [ 6 ~
        KeyEvent.KEYCODE_INSERT -> byteArrayOf(27, 91, 50, 126) // ESC [ 2 ~
        // F1–F12（蓝牙键盘通过 Fn 组合键发送）
        KeyEvent.KEYCODE_F1 -> byteArrayOf(27, 79, 80)           // ESC O P
        KeyEvent.KEYCODE_F2 -> byteArrayOf(27, 79, 81)           // ESC O Q
        KeyEvent.KEYCODE_F3 -> byteArrayOf(27, 79, 82)           // ESC O R
        KeyEvent.KEYCODE_F4 -> byteArrayOf(27, 79, 83)           // ESC O S
        KeyEvent.KEYCODE_F5 -> byteArrayOf(27, 91, 49, 53, 126) // ESC [ 1 5 ~
        KeyEvent.KEYCODE_F6 -> byteArrayOf(27, 91, 49, 55, 126) // ESC [ 1 7 ~
        KeyEvent.KEYCODE_F7 -> byteArrayOf(27, 91, 49, 56, 126) // ESC [ 1 8 ~
        KeyEvent.KEYCODE_F8 -> byteArrayOf(27, 91, 49, 57, 126) // ESC [ 1 9 ~
        KeyEvent.KEYCODE_F9 -> byteArrayOf(27, 91, 50, 48, 126) // ESC [ 2 0 ~
        KeyEvent.KEYCODE_F10 -> byteArrayOf(27, 91, 50, 49, 126) // ESC [ 2 1 ~
        KeyEvent.KEYCODE_F11 -> byteArrayOf(27, 91, 50, 51, 126) // ESC [ 2 3 ~
        KeyEvent.KEYCODE_F12 -> byteArrayOf(27, 91, 50, 52, 126) // ESC [ 2 4 ~
        else -> null
    }
