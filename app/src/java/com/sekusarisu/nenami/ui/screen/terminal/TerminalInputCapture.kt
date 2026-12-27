package com.sekusarisu.nenami.ui.screen.terminal

import android.content.Context
import android.text.InputType
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager

/**
 * 透明终端输入捕获层
 *
 * 覆盖在 [com.termux.view.TerminalView] 上方，拦截所有来自软键盘和硬件键盘的输入，
 * 通过 [onInput] 回调将字节序列路由到 WebSocket，而不写入任何本地进程。
 *
 * 技术原理：
 * - 重写 [onCreateInputConnection] 提供自定义 [InputConnection]，拦截软键盘文字输入和退格
 * - 重写 [onKeyDown] 拦截硬件键盘特殊键（方向键、Enter、Tab 等）
 * - 将所有输入转换为对应的 ANSI/VT100 字节序列
 */
class TerminalInputCapture
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    /** 字节输入回调：所有来自键盘的输入最终都通过此回调路由到 WebSocket */
    var onInput: (ByteArray) -> Unit = {}

    /** 音量键字号调整回调：delta = +1 增大 / -1 减小 */
    var onFontSizeChange: (delta: Int) -> Unit = {}

    /** 查询 TerminalEmulator 当前是否处于 Application Cursor Keys 模式 (DECCKM) */
    var isCursorAppMode: () -> Boolean = { false }

    /** 触摸事件回调：用于将触屏映射为终端鼠标事件（由 Screen 层处理协议编码与发送） */
    var onTouchInput: (MotionEvent) -> Unit = {}

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        // TYPE_NULL：禁止自动补全、预测文字、标点替换，保证原始字符输入
        outAttrs.inputType = InputType.TYPE_NULL
        return TerminalInputConnection(this)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        onTouchInput(event)
        if (event.action == MotionEvent.ACTION_UP) {
            requestFocus()
            val imm = context.getSystemService(InputMethodManager::class.java)
            imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
        }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // 音量键：调整字号，消费事件防止系统调节音量
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> { onFontSizeChange(+1); return true }
            KeyEvent.KEYCODE_VOLUME_DOWN -> { onFontSizeChange(-1); return true }
        }
        val bytes = keyCodeToBytes(keyCode, event, isCursorAppMode()) ?: return super.onKeyDown(keyCode, event)
        onInput(bytes)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        // 仅消费 onKeyDown 也会消费的按键，保持一致性
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> true
            else -> keyCodeToBytes(keyCode, event, isCursorAppMode()) != null
        }
    }

    // ─── 内部 InputConnection 实现 ───

    private inner class TerminalInputConnection(view: View) : BaseInputConnection(view, false) {

        /** 软键盘提交文本（包括正常字符和中文输入法上屏） */
        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            text?.toString()?.toByteArray(Charsets.UTF_8)?.let { onInput(it) }
            return true
        }

        /** 软键盘退格：发送 DEL (0x7F) */
        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            if (beforeLength > 0) {
                onInput(ByteArray(beforeLength) { 127.toByte() })
            }
            return true
        }

        /** 将软键盘触发的 KeyEvent 转交给 View.onKeyDown 统一处理 */
        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) {
                return this@TerminalInputCapture.onKeyDown(event.keyCode, event)
            }
            return super.sendKeyEvent(event)
        }
    }

    private fun keyCodeToBytes(keyCode: Int, event: KeyEvent, cursorApp: Boolean): ByteArray? {
        terminalKeyBytes(keyCode, cursorApp)?.let { return it }
        var unicodeChar = event.getUnicodeChar(event.metaState)
        // 部分蓝牙键盘没有修饰键映射，需要读取基础字符。
        if (unicodeChar == 0 && (event.isCtrlPressed || event.isAltPressed)) {
            unicodeChar = event.getUnicodeChar(0)
        }
        if (unicodeChar <= 0) return null
        val bytes = if (event.isCtrlPressed) {
            byteArrayOf((unicodeChar and 0x1f).toByte())
        } else {
            String(Character.toChars(unicodeChar)).toByteArray(Charsets.UTF_8)
        }
        return if (event.isAltPressed) byteArrayOf(27) + bytes else bytes
    }
}
