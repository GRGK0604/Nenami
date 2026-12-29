package com.sekusarisu.nenami.ui.screen.terminal

import android.content.Context
import android.util.Log
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.data.local.preferences.UserPreferencesRepository
import com.sekusarisu.nenami.data.remote.NezhaApi
import com.sekusarisu.nenami.data.remote.terminal
import com.sekusarisu.nenami.data.remote.terminalInput
import com.sekusarisu.nenami.data.remote.terminalResize
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.ui.screen.withActiveSession
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalOutput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.websocket.Frame
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

class SshTerminalViewModel(
        private val uuid: String,
        private val serverRepository: ServerRepository,
        private val api: NezhaApi,
        private val userPreferencesRepository: UserPreferencesRepository,
        private val context: Context
) :
        MviViewModel<SshTerminalContract.State, SshTerminalContract.Event, SshTerminalContract.Effect>(
                SshTerminalContract.State()
        ) {

    companion object {
        private const val TAG = "SshTerminalVM"
    }

    private val sendQueue = Channel<Frame.Binary>(Channel.BUFFERED)
    internal var onRedraw: (() -> Unit)? = null
    internal var emulator: TerminalEmulator? = null
        private set

    init {
        // 从 DataStore 读取上次保存的字号，恢复用户偏好
        screenModelScope.launch {
            userPreferencesRepository.terminalFontSize.collect { size ->
                setState { copy(fontSize = size) }
            }
        }
    }

    override fun onEvent(event: SshTerminalContract.Event) {
        when (event) {
            is SshTerminalContract.Event.FontSizeChanged -> {
                val newSize = (currentState.fontSize + event.delta).coerceIn(8, 32)
                setState { copy(fontSize = newSize) }
                screenModelScope.launch { userPreferencesRepository.setTerminalFontSize(newSize) }
            }
            is SshTerminalContract.Event.ToggleCtrl ->
                    setState { copy(ctrlActive = !ctrlActive, altActive = false) }
            is SshTerminalContract.Event.ToggleAlt ->
                    setState { copy(altActive = !altActive, ctrlActive = false) }
            is SshTerminalContract.Event.ToggleFn -> setState { copy(fnMode = !fnMode) }
        }
    }

    internal fun isCursorAppMode() = emulator?.isCursorKeysApplicationMode == true

    internal fun resize(cols: Int, rows: Int, cellWidth: Int, cellHeight: Int) {
        val current = emulator
        if (current == null) {
            // 先取得真实尺寸并初始化模拟器，避免首帧在视图布局前丢失。
            val terminal = TerminalEmulator(
                RemoteOutput { enqueue(terminalInput(it)) }, cols, rows, cellWidth, cellHeight, 3000, null
            )
            emulator = terminal
            connect(terminal)
            return
        }
        val changed = cols != current.mColumns || rows != current.mRows
        current.resize(cols, rows, cellWidth, cellHeight)
        if (changed) enqueue(terminalResize(cols, rows))
    }

    fun sendInput(bytes: ByteArray) {
        val state = currentState
        if (!state.isConnected || bytes.isEmpty()) return
        val input = when {
            state.ctrlActive && bytes.size == 1 -> byteArrayOf((bytes[0].toInt() and 0x1f).toByte())
            state.altActive -> byteArrayOf(27) + bytes
            else -> bytes
        }
        if (state.ctrlActive || state.altActive) setState { copy(ctrlActive = false, altActive = false) }
        enqueue(terminalInput(input))
    }

    private fun enqueue(frame: Frame.Binary) {
        if (!currentState.isConnected) return
        // 队列满时中止会话，避免在丢失按键后继续执行残缺输入。
        if (sendQueue.trySend(frame).isFailure) {
            sendQueue.close(IllegalStateException(context.getString(R.string.ssh_input_overflow)))
        }
    }

    private fun connect(terminal: TerminalEmulator) {
        screenModelScope.launch {
            try {
                serverRepository.withActiveSession(context, R.string.guest_ssh_not_supported, onError = { e, recovery ->
                    Log.w(TAG, "WebSocket error: ${e.message}")
                    val message = if (recovery != null) context.getString(R.string.ssh_auth_failed)
                        else context.getString(R.string.ssh_connect_failed, e.message)
                    setState { copy(error = message) }
                    sendEffect(SshTerminalContract.Effect.ShowToast(message))
                }) { session, _ ->
                    api.terminal(session, uuid) { runTerminal(terminal) }
                    sendEffect(SshTerminalContract.Effect.NavigateBack)
                }
            } finally {
                setState { copy(isConnecting = false, isConnected = false) }
                sendQueue.cancel()
            }
        }
    }

    private suspend fun DefaultClientWebSocketSession.runTerminal(terminal: TerminalEmulator) {
        // 读写 TerminalEmulator 和 View 触摸、尺寸回调都在主线程上进行。
        withContext(Dispatchers.Main.immediate) {
            setState { copy(isConnecting = false, isConnected = true) }
            val sender = launch {
                send(terminalResize(terminal.mColumns, terminal.mRows))
                for (frame in sendQueue) send(frame)
            }
            try {
                for (frame in incoming) {
                    if (frame is Frame.Binary) {
                        terminal.append(frame.data, frame.data.size)
                        onRedraw?.invoke()
                    }
                }
            } finally {
                sender.cancel()
            }
        }
    }
}

// 模拟器的协议应答和鼠标事件直接返回远端，不经过键盘修饰键处理。
private class RemoteOutput(private val send: (ByteArray) -> Unit) : TerminalOutput() {
    override fun write(data: ByteArray, offset: Int, count: Int) {
        send(if (offset == 0 && count == data.size) data else data.copyOfRange(offset, offset + count))
    }

    override fun titleChanged(oldTitle: String?, newTitle: String?) {}
    override fun onCopyTextToClipboard(text: String?) {}
    override fun onPasteTextFromClipboard() {}
    override fun onBell() {}
    override fun onColorsChanged() {}
}
