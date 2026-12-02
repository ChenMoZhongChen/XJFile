package com.cmzc.xj_file.app.vm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cmzc.xj_file.app.core.fs.PtyShell
import com.cmzc.xj_file.app.core.term.AnsiScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 一个真终端标签页：一块 ANSI 屏幕 + 一条 PTY 会话。
 *
 * 和上一版的区别：不再「一条命令一次 exec」，而是开一条带 PTY 的 shell 通道，
 * 远端自己出提示符、自己处理方向键/颜色/历史，本地只做屏幕渲染和按键转发。
 */
class TerminalTab(val id: Long, val shell: ShellKind) {

    val title: String = if (shell == ShellKind.POWERSHELL) "PowerShell" else "CMD"

    val screen = AnsiScreen(COLS, ROWS)

    /** 是否已经发起过连接（尺寸要等视图量出来之后再连，PTY 宽度必须一开始就对）。 */
    internal var opening = false

    var session: PtyShell? by mutableStateOf(null)
        internal set

    /** 非空时显示在终端底部（正在连接 / 重连中）。 */
    var status: String by mutableStateOf("正在连接…")
        internal set

    /** 正在跑的那条协程：连会话、或者等下一次重连。关标签时取消它。 */
    internal var job: Job? = null

    /** 已经被关掉了：重连逻辑靠它刹车，避免关标签后又自己连回来。 */
    internal var closed = false

    private var writer: Job? = null
    private val outQueue = Channel<ByteArray>(Channel.UNLIMITED)

    /**
     * 整个标签只跑一个写协程，永远往「当前 session」里写。
     * 重连后 session 会换新对象，写协程不用重建，也不会出现两个消费者抢同一个队列。
     */
    internal fun startWriter(scope: CoroutineScope) {
        if (writer != null) return
        writer = scope.launch(Dispatchers.IO) {
            for (bytes in outQueue) {
                runCatching { session?.write(bytes) }
            }
        }
    }

    internal fun send(bytes: ByteArray) {
        outQueue.trySend(bytes)
    }

    /** 视口尺寸变化：只改本地网格。远端 PTY 的 window-change 会让 Windows OpenSSH 断掉回显。 */
    fun resize(cols: Int, rows: Int) {
        screen.resize(cols, rows)
    }

    fun close() {
        closed = true
        job?.cancel()
        writer?.cancel()
        outQueue.close()
        runCatching { session?.close() }
        session = null
    }

    companion object {
        const val COLS = 56
        const val ROWS = 26
    }
}

/**
 * 管理终端标签页。
 *
 * 每个标签页独立一条 PTY 会话：切标签不断开会话，关标签才断（不留孤儿进程）。
 */
class TerminalController(
    private val scope: CoroutineScope,
    val defaultShell: ShellKind,
    private val openShell: suspend (ShellKind, Int, Int) -> PtyShell?,
) {

    val tabs = mutableStateListOf<TerminalTab>()

    var activeId by mutableStateOf(0L)
        private set

    private var nextId = 1L

    val active: TerminalTab? get() = tabs.firstOrNull { it.id == activeId }

    /**
     * 新建标签页。**先不连**：等 TerminalView 量出可视区尺寸再连，
     * 这样 PTY 的列宽从第一帧起就和本地网格一致。
     */
    fun openTab(shell: ShellKind = defaultShell) {
        val tab = TerminalTab(nextId++, shell)
        tab.status = "正在连接…"
        tabs.add(tab)
        activeId = tab.id
    }

    /** 真正的连接：尺寸已经确定。 */
    private fun connect(tab: TerminalTab, cols: Int, rows: Int) {
        if (tab.opening || tab.closed) return
        tab.opening = true
        tab.screen.resize(cols, rows)
        openSession(tab, cols, rows, attempt = 0)
    }

    /**
     * 开一条 PTY 会话。失败或者中途断了，会自己安排下一次重连（见 [scheduleReconnect]）。
     *
     * 断线重连是用户明确要求的：**自动重连，不要点击重连**，等待期间状态栏显示「重连中……」。
     */
    private fun openSession(tab: TerminalTab, cols: Int, rows: Int, attempt: Int) {
        if (tab.closed) return
        tab.status = if (attempt == 0) "正在连接…" else "重连中……"
        tab.job = scope.launch {
            // 用实测尺寸开 PTY：本地网格有多大，远端控制台就得有多大，
            // 否则 PSReadLine 按旧的 26 行布局，提示符停在屏幕中间，回显就写到错误行。
            val sh = runCatching { openShell(tab.shell, cols, rows) }.getOrNull()
            if (sh == null) {
                if (tab.closed) return@launch
                scheduleReconnect(tab, cols, rows, attempt)
                return@launch
            }
            if (tab.closed) {
                runCatching { sh.close() }
                return@launch
            }
            tab.session = sh
            tab.status = ""
            tab.startWriter(scope)
            // DSR/DA 应答要回给远端，PSReadLine 靠它算光标位置
            tab.screen.onReply = { seq -> tab.send(seq.toByteArray(Charsets.UTF_8)) }
            tab.job = scope.launch(Dispatchers.IO) {
                val buf = ByteArray(8192)
                try {
                    while (true) {
                        val n = sh.input.read(buf)
                        if (n < 0) break
                        if (n > 0) {
                            tab.screen.feed(buf, n)
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    // 会话结束：先收拾干净，再决定要不要重连
                    tab.screen.onReply = null
                    tab.session = null
                    runCatching { sh.close() }
                    if (!tab.closed) {
                        // 注意 finally 在 IO 线程上，scheduleReconnect 只做状态赋值 + launch，安全
                        scheduleReconnect(tab, cols, rows, attempt)
                    }
                }
            }
        }
    }

    /**
     * 安排下一次重连。退避：前两次等 1 秒，之后 2 秒，多次失败后固定 5 秒。
     * 不设次数上限 —— 只要标签页还开着就继续试；关标签会立刻取消。
     */
    private fun scheduleReconnect(tab: TerminalTab, cols: Int, rows: Int, attempt: Int) {
        if (tab.closed) return
        val delayMs = when {
            attempt < 2 -> 1_000L
            attempt < 4 -> 2_000L
            else -> 5_000L
        }
        tab.status = "重连中……"
        tab.job = scope.launch {
            kotlinx.coroutines.delay(delayMs)
            if (!tab.closed) openSession(tab, cols, rows, attempt + 1)
        }
    }

    fun close(id: Long) {
        val idx = tabs.indexOfFirst { it.id == id }
        if (idx < 0) return
        tabs[idx].close()
        tabs.removeAt(idx)
        if (activeId == id) {
            activeId = tabs.getOrNull(idx)?.id ?: tabs.getOrNull(idx - 1)?.id ?: 0L
        }
    }

    fun select(id: Long) {
        activeId = id
    }

    /**
     * 视口尺寸变化（首帧、键盘弹出/收起、旋转）。
     *
     * 只在第一次拿到尺寸时连接：PTY 和本地网格都用这个尺寸，之后**不再改网格**。
     * 键盘弹出只是 UI 的显示窗口变矮（窗口跟随光标），网格本身不动，
     * 这样既不会把内容推进历史/裁掉，也不会和 PSReadLine 的光标定位错位。
     */
    fun resizeActive(cols: Int, rows: Int) {
        val tab = tabs.firstOrNull { it.id == activeId } ?: return
        if (!tab.opening) {
            connect(tab, cols, rows)
        }
    }

    fun closeAll() {
        tabs.toList().forEach { close(it.id) }
    }
}
