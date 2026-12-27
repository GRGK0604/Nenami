package com.sekusarisu.nenami.ui.screen.terminal

import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

@Composable
internal fun TerminalContent(viewModel: SshTerminalViewModel, fontSize: Int) {
    val terminalViewRef = remember { mutableStateOf<TerminalView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clientBridge.onTextChanged = {}
            terminalViewRef.value = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
                factory = { ctx ->
                    TerminalView(ctx, null).apply {
                        setTextSize(fontSize)
                        attachSession(viewModel.terminalBridge.session)
                        setTerminalViewClient(buildDisplayOnlyClient())
                        viewModel.clientBridge.onTextChanged = { post { invalidate() } }
                        terminalViewRef.value = this
                        addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
                            if (r - l > 0 && b - t > 0) {
                                post { readAndSendEmulatorSize(viewModel) }
                            }
                        }
                    }
                },
                update = { view ->
                    view.setTextSize(fontSize)
                    view.post { readAndSendEmulatorSize(viewModel) }
                },
                modifier = Modifier.fillMaxSize()
        )

        AndroidView(
                factory = { ctx ->
                    TerminalInputCapture(ctx).apply {
                        onInput = viewModel::sendInput
                        onTouchInput = { event ->
                            handleTouchAsTerminalMouse(
                                    event = event,
                                    terminalView = terminalViewRef.value,
                                    sendRawInput = viewModel::sendRawInput
                            )
                        }
                        onFontSizeChange = { delta ->
                            viewModel.onEvent(SshTerminalContract.Event.FontSizeChanged(delta))
                        }
                        isCursorAppMode = viewModel.terminalBridge::isCursorAppMode
                        requestFocus()
                    }
                },
                modifier = Modifier.fillMaxSize()
        )
    }
}

private fun readAndSendEmulatorSize(viewModel: SshTerminalViewModel) {
    val emulator = viewModel.terminalBridge.session.emulator ?: return
    if (emulator.mColumns > 0 && emulator.mRows > 0) {
        viewModel.sendResize(emulator.mColumns, emulator.mRows)
    }
}

private fun buildDisplayOnlyClient(): TerminalViewClient =
        object : TerminalViewClient {

            override fun onScale(scale: Float): Float = scale

            override fun onSingleTapUp(e: MotionEvent) {}

            override fun shouldBackButtonBeMappedToEscape(): Boolean = false

            override fun shouldEnforceCharBasedInput(): Boolean = false

            override fun shouldUseCtrlSpaceWorkaround(): Boolean = false

            override fun isTerminalViewSelected(): Boolean = true

            override fun copyModeChanged(copyMode: Boolean) {}

            override fun onKeyDown(
                    keyCode: Int,
                    e: KeyEvent,
                    session: TerminalSession
            ): Boolean = false

            override fun onKeyUp(keyCode: Int, e: KeyEvent): Boolean = false

            override fun onLongPress(e: MotionEvent): Boolean = false

            override fun readControlKey(): Boolean = false

            override fun readAltKey(): Boolean = false

            override fun readFnKey(): Boolean = false

            override fun readShiftKey(): Boolean = false

            override fun onCodePoint(
                    codePoint: Int,
                    ctrlDown: Boolean,
                    session: TerminalSession
            ): Boolean = false

            override fun onEmulatorSet() {}

            override fun logError(tag: String?, message: String?) {}

            override fun logWarn(tag: String?, message: String?) {}

            override fun logInfo(tag: String?, message: String?) {}

            override fun logDebug(tag: String?, message: String?) {}

            override fun logVerbose(tag: String?, message: String?) {}

            override fun logStackTraceWithMessage(
                    tag: String?,
                    message: String?,
                    e: Exception?
            ) {}

            override fun logStackTrace(tag: String?, e: Exception?) {}
        }
