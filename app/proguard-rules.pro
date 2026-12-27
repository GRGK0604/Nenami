# TerminalMouseHandler 读取 Termux 未公开的鼠标协议标志。
-keepclassmembers class com.termux.terminal.TerminalEmulator {
    int mCurrentDecSetFlags;
}
