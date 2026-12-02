package com.cmzc.xj_file.app.core.fs

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream

/**
 * 一条**带 PTY 的交互式进程**（真终端）。
 *
 * 为什么用 exec + PTY 而不是 shell 通道：shell 通道会先起服务器默认 shell（这台机器是 cmd，
 * 带自己的 banner 和提示符），再让我们敲 `powershell.exe`——屏幕上就会先出现一段 cmd 的
 * banner 和一行 `powershell.exe` 回显。exec + PTY 直接把选中的 shell 作为进程启动，
 * 屏幕上从第一行就是真正的 PowerShell / cmd。
 *
 * 生命周期挂在 [close] 上：关标签页 = 断通道 + 断会话，不留孤儿进程。
 */
class PtyShell internal constructor(
    private val channel: com.jcraft.jsch.Channel,
    private val session: com.jcraft.jsch.Session,
    val input: InputStream,
    private val output: OutputStream,
) : Closeable {

    @Volatile
    var closed: Boolean = false
        private set

    /** 写入用户按键/命令字节。调用方保证串行（见 TerminalController 的写队列）。 */
    fun write(bytes: ByteArray) {
        if (closed) return
        output.write(bytes)
        output.flush()
    }

    fun write(text: String) = write(text.toByteArray(Charsets.UTF_8))

    /** 改 PTY 窗口大小（旋转/键盘弹出时用）。 */
    fun resize(cols: Int, rows: Int) {
        runCatching {
            when (channel) {
                is com.jcraft.jsch.ChannelShell ->
                    channel.setPtySize(cols, rows, cols * 8, rows * 16)
                is com.jcraft.jsch.ChannelExec ->
                    channel.setPtySize(cols, rows, cols * 8, rows * 16)
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { channel.disconnect() }
        runCatching { session.disconnect() }
    }
}
