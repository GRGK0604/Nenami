package com.sekusarisu.nenami.ui.screen.terminal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalEmulator
import com.termux.view.TerminalRenderer
import kotlin.math.ceil

@Composable
internal fun TerminalContent(viewModel: SshTerminalViewModel, fontSize: Int) {
    AndroidView(
        factory = { context ->
            RemoteTerminalView(context).apply {
                model = viewModel
                viewModel.onRedraw = { invalidate() }
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { viewModel.onRedraw = null },
        update = { it.setFontSize(fontSize) }
    )
}

private class RemoteTerminalView(context: Context) : View(context) {
    lateinit var model: SshTerminalViewModel
    private lateinit var renderer: TerminalRenderer
    private var fontSize = 0
    private var topInset = 0

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        requestFocus()
    }

    fun setFontSize(size: Int) {
        if (fontSize == size) return
        fontSize = size
        renderer = TerminalRenderer(size, Typeface.MONOSPACE)
        // 与 TerminalRenderer 的第一行基线保持一致，触摸坐标和可见行数使用同一偏移。
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = size.toFloat()
        }
        topInset = renderer.fontLineSpacing + ceil(paint.ascent()).toInt()
        resizeTerminal()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = resizeTerminal()

    private fun resizeTerminal() {
        if (width <= 0 || height <= 0 || !::renderer.isInitialized) return
        val cols = (width / renderer.fontWidth).toInt().coerceIn(4, 1000)
        val rows = ((height - topInset) / renderer.fontLineSpacing).coerceIn(4, 500)
        model.resize(cols, rows, renderer.fontWidth.toInt(), renderer.fontLineSpacing)
    }

    override fun onDraw(canvas: Canvas) {
        val emulator = model.emulator ?: return
        renderer.render(emulator, canvas, 0, -1, -1, -1, -1)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val emulator = model.emulator
        val action = event.actionMasked
        if (emulator != null && emulator.isMouseTrackingActive) {
            val button = when (action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    TerminalEmulator.MOUSE_LEFT_BUTTON
                MotionEvent.ACTION_MOVE -> TerminalEmulator.MOUSE_LEFT_BUTTON_MOVED
                else -> return true
            }
            val col = (event.x / renderer.fontWidth).toInt() + 1
            val row = ((event.y - topInset) / renderer.fontLineSpacing).toInt() + 1
            emulator.sendMouseEvent(button, col, row, action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE)
        }
        if (action == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        // TYPE_NULL：禁止自动补全、预测文字、标点替换，保证原始字符输入
        outAttrs.inputType = InputType.TYPE_NULL
        return TerminalInputConnection(this)
    }

    override fun performClick(): Boolean {
        super.performClick()
        requestFocus()
        context.getSystemService(InputMethodManager::class.java)
            .showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // 音量键：调整字号，消费事件防止系统调节音量
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> { model.onEvent(SshTerminalContract.Event.FontSizeChanged(1)); return true }
            KeyEvent.KEYCODE_VOLUME_DOWN -> { model.onEvent(SshTerminalContract.Event.FontSizeChanged(-1)); return true }
        }
        val bytes = keyCodeToBytes(keyCode, event, model.isCursorAppMode()) ?: return super.onKeyDown(keyCode, event)
        model.sendInput(bytes)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        // 仅消费 onKeyDown 也会消费的按键，保持一致性
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> true
            else -> keyCodeToBytes(keyCode, event, model.isCursorAppMode()) != null
        }
    }

    // ─── 内部 InputConnection 实现 ───

    private inner class TerminalInputConnection(view: View) : BaseInputConnection(view, false) {

        /** 软键盘提交文本（包括正常字符和中文输入法上屏） */
        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            text?.toString()?.toByteArray(Charsets.UTF_8)?.let { model.sendInput(it) }
            return true
        }

        /** 软键盘退格：发送 DEL (0x7F) */
        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            if (beforeLength > 0) {
                model.sendInput(ByteArray(beforeLength) { 127.toByte() })
            }
            return true
        }

        /** 将软键盘触发的 KeyEvent 转交给 View.onKeyDown 统一处理 */
        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) {
                return this@RemoteTerminalView.onKeyDown(event.keyCode, event)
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
