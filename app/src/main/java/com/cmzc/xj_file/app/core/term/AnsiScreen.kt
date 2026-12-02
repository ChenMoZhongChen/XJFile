package com.cmzc.xj_file.app.core.term

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction

/**
 * 一块 ANSI/VT100 屏幕缓冲。
 *
 * 为什么必须自己做：PTY 里跑的是真控制台，PowerShell 的 PSReadLine、cmd 的提示符重绘、
 * 彩色错误信息，吐的都是 ANSI 转义序列（光标移动、清行、SGR 颜色）。只把字节当文本贴出来，
 * 就会出现「一行一行往下刷、颜色全丢、方向键重绘错位」——之前那版就是这个问题。
 *
 * 支持的范围（够 PowerShell/cmd 日常用）：
 * - CR/LF/BS/TAB、自动折行、滚屏；
 * - CSI：光标上下左右、行列定位、清屏/清行、插删字符、插删行、滚动区域；
 * - SGR：粗体、16 色、256 色、默认色；
 * - OSC 标题等序列直接丢掉。
 *
 * 线程模型：远端读线程调 [feed]，UI 线程调 [snapshot]，内部用 [lock] 串起来。
 */
class AnsiScreen(
    initialCols: Int = 60,
    initialRows: Int = 36,
) {

    /** Compose 订阅用的版本号：每喂进一批字节 +1。 */
    var version by mutableIntStateOf(0)
        private set

    var cols = initialCols
        private set
    var rows = initialRows
        private set

    private val lock = Any()

    private var chars = Array(rows) { CharArray(cols) { ' ' } }
    private var fg = Array(rows) { IntArray(cols) { -1 } }
    private var bg = Array(rows) { IntArray(cols) { -1 } }
    private var bold = Array(rows) { BooleanArray(cols) }

    /** 滚出屏幕顶部的历史行（回滚缓冲）。 */
    private val history = ArrayList<Line>(1024)
    private val maxHistory = 10000

    private var cx = 0
    private var cy = 0
    private var curFg = -1
    private var curBg = -1
    private var curBold = false
    private var cursorVisible = true
    private var scrollTop = 0
    private var scrollBottom = rows - 1

    // 解析状态：0 普通 / 1 ESC / 2 CSI / 3 OSC
    private var state = 0
    private val params = StringBuilder()
    private var oscEsc = false

    /** 需要回写给远端的应答（DSR/DA），由 TerminalController 接到 PTY 写队列。 */
    var onReply: ((String) -> Unit)? = null

    private val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
    private val pending = ByteArrayOutputStream()

    /** 远端来的原始字节。 */
    fun feed(buf: ByteArray, len: Int) {
        synchronized(lock) {
            if (pending.size() > 0) pending.write(buf, 0, len) else pending.write(buf, 0, len)
            val bytes = pending.toByteArray()
            pending.reset()
            val bb = ByteBuffer.wrap(bytes)
            val cb = CharBuffer.allocate(bytes.size * 2 + 8)
            decoder.decode(bb, cb, false)
            // 被截断的多字节字符留到下一批（否则中文会变问号）
            if (bb.hasRemaining()) {
                val rest = ByteArray(bb.remaining())
                bb.get(rest)
                pending.write(rest, 0, rest.size)
            }
            cb.flip()
            val text = cb.toString()
            for (ch in text) process(ch)
            version++
        }
    }

    /** 给 UI 的不可变快照，避免渲染时和读线程抢同一份数组。 */
    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            cols = cols,
            rows = rows,
            chars = Array(rows) { chars[it].copyOf() },
            fg = Array(rows) { fg[it].copyOf() },
            bg = Array(rows) { bg[it].copyOf() },
            bold = Array(rows) { bold[it].copyOf() },
            cx = cx,
            cy = cy,
            cursorVisible = cursorVisible,
        )
    }

    /**
     * 视口尺寸变了（键盘弹出/收起、旋转、全屏）：按新尺寸重建网格。
     *
     * 保留左上角能放下的内容和回滚历史；光标夹回范围内。远端 PTY 也要跟着 resize。
     */
    fun resize(newCols: Int, newRows: Int) = synchronized(lock) {
        if (newCols == cols && newRows == rows) return@synchronized
        val nc = newCols.coerceAtLeast(8)
        val nr = newRows.coerceAtLeast(2)
        val nChars = Array(nr) { CharArray(nc) { ' ' } }
        val nFg = Array(nr) { IntArray(nc) { -1 } }
        val nBg = Array(nr) { IntArray(nc) { -1 } }
        val nBold = Array(nr) { BooleanArray(nc) }
        val copyCols = minOf(cols, nc)

        if (nr < rows) {
            // 变矮（键盘弹出）：顶部多出来的行进回滚缓冲，剩下的内容贴着底部保留，
            // 这样提示符不会被裁掉，翻历史也能看到滚出去的行。
            val drop = rows - nr
            for (r in 0 until drop) {
                history.add(
                    Line(chars[r].copyOf(), fg[r].copyOf(), bg[r].copyOf(), bold[r].copyOf())
                )
            }
            while (history.size > maxHistory) history.removeAt(0)
            for (r in 0 until nr) {
                val src = r + drop
                chars[src].copyInto(nChars[r], 0, 0, copyCols)
                fg[src].copyInto(nFg[r], 0, 0, copyCols)
                bg[src].copyInto(nBg[r], 0, 0, copyCols)
                bold[src].copyInto(nBold[r], 0, 0, copyCols)
            }
            cy -= drop
        } else {
            // 变高（键盘收起）：内容留在顶部，下面补空行。
            // 不要整体下移贴底 —— 那会让屏幕上半天出现一大块空白（真机反馈的问题）。
            for (r in 0 until rows) {
                chars[r].copyInto(nChars[r], 0, 0, copyCols)
                fg[r].copyInto(nFg[r], 0, 0, copyCols)
                bg[r].copyInto(nBg[r], 0, 0, copyCols)
                bold[r].copyInto(nBold[r], 0, 0, copyCols)
            }
        }
        chars = nChars
        fg = nFg
        bg = nBg
        bold = nBold
        cols = nc
        rows = nr
        scrollTop = 0
        scrollBottom = rows - 1
        cy = cy.coerceIn(0, rows - 1)
        cx = cx.coerceIn(0, cols - 1)
        version++
    }

    /** 当前回滚缓冲里有多少行（在活动屏幕之上）。 */
    val historySize: Int
        get() = synchronized(lock) { history.size }

    /** 回滚 + 活动屏幕的总行数。 */
    fun totalLines(): Int = synchronized(lock) { history.size + rows }

    /**
     * 活动屏幕里最后一个「有内容」的行号（0 起），全空返回 -1。
     *
     * 终端窗口贴底时用它当锚点，而不是用光标行：
     * PSReadLine 重绘时会把光标瞬间移到别处（甚至顶行），
     * 拿光标当锚点窗口就会「抖一下跳到上面」；按内容末行算则稳定。
     */
    fun lastContentRow(): Int = synchronized(lock) {
        for (r in rows - 1 downTo 0) {
            for (c in 0 until cols) {
                val ch = chars[r][c]
                if (ch != ' ' && ch != CONT) return@synchronized r
            }
        }
        -1
    }

    /**
     * 回滚视图逐行取内容：index 0 = 最老的历史行，最后 [rows] 行就是活动屏幕。
     * 只给 UI 画可见的那几十行用，每行复制一份，避免和读线程抢数组。
     */
    fun lineAt(index: Int): Line? = synchronized(lock) {
        when {
            index < 0 || index >= history.size + rows -> null
            index < history.size -> history[index]
            else -> {
                val r = index - history.size
                Line(chars[r].copyOf(), fg[r].copyOf(), bg[r].copyOf(), bold[r].copyOf())
            }
        }
    }

    class Line(
        val chars: CharArray,
        val fg: IntArray,
        val bg: IntArray,
        val bold: BooleanArray,
    )

    class Snapshot(
        val cols: Int,
        val rows: Int,
        val chars: Array<CharArray>,
        val fg: Array<IntArray>,
        val bg: Array<IntArray>,
        val bold: Array<BooleanArray>,
        val cx: Int,
        val cy: Int,
        val cursorVisible: Boolean,
    )


    /**
     * 「最后一行有内容的文字」末尾位置。
     *
     * 为什么不用解析器里的 cx/cy：PSReadLine 会做大量光标定位/清行，只要有一条序列
     * 没完全对上，cx/cy 就会和屏幕上的文字错开（真机就是差一两行）。
     * 屏幕实际显示的提示符总在最后一行文字末尾，用它既符合肉眼，也能让 DSR 应答自洽。
     */
    private fun lastTextCursor(): Pair<Int, Int> {
        for (r in rows - 1 downTo 0) {
            var c = cols - 1
            while (c >= 0 && (chars[r][c] == ' ' || chars[r][c] == CONT)) c--
            if (c >= 0) return r to (c + termCellWidth(chars[r][c]))
        }
        return 0 to 0
    }
    // ================= 解析 =================

    private fun process(c: Char) {
        when (state) {
            0 -> when (c) {
                '\u001b' -> state = 1
                '\r' -> cx = 0
                '\n' -> lineFeed()
                '\b' -> if (cx > 0) cx--
                '\t' -> cx = ((cx / 8) + 1) * 8
                '\u0007' -> Unit
                else -> if (c >= ' ') putChar(c)
            }
            1 -> when (c) {
                '[' -> { state = 2; params.setLength(0) }
                ']' -> { state = 3; oscEsc = false }
                'M' -> reverseIndex()
                'D' -> lineFeed()
                'E' -> { cx = 0; lineFeed() }
                else -> state = 0
            }
            2 -> {
                if (c in '@'..'~') {
                    csi(c)
                    state = 0
                } else {
                    params.append(c)
                }
            }
            else -> {
                if (c == '\u0007') state = 0
                else if (oscEsc && c == '\\') state = 0
                oscEsc = c == '\u001b'
            }
        }
    }

    private fun csi(final: Char) {
        var raw = params.toString()
        var priv = '\u0000'
        if (raw.startsWith("?")) {
            priv = '?'
            raw = raw.substring(1)
        }
        val nums: List<Int> = if (raw.isEmpty()) emptyList() else raw.split(';').map { it.toIntOrNull() ?: 0 }
        fun p(i: Int, def: Int): Int = nums.getOrNull(i)?.takeIf { it != 0 } ?: def

        when (final) {
            'm' -> sgr(if (nums.isEmpty()) listOf(0) else nums)
            'A' -> cy = (cy - p(0, 1)).coerceAtLeast(scrollTop)
            'B' -> cy = (cy + p(0, 1)).coerceAtMost(scrollBottom)
            'C' -> cx = (cx + p(0, 1)).coerceAtMost(cols - 1)
            'D' -> cx = (cx - p(0, 1)).coerceAtLeast(0)
            'G' -> cx = (p(0, 1) - 1).coerceIn(0, cols - 1)
            'd' -> cy = (p(0, 1) - 1).coerceIn(0, rows - 1)
            'H', 'f' -> {
                cy = (p(0, 1) - 1).coerceIn(0, rows - 1)
                cx = (p(1, 1) - 1).coerceIn(0, cols - 1)
            }
            'J' -> eraseDisplay(nums.getOrNull(0) ?: 0)
            'K' -> eraseLine(nums.getOrNull(0) ?: 0)
            'P' -> deleteChars(p(0, 1))
            '@' -> insertChars(p(0, 1))
            'L' -> insertLines(p(0, 1))
            'M' -> deleteLines(p(0, 1))
            'S' -> repeat(p(0, 1)) { scrollUp() }
            'T' -> repeat(p(0, 1)) { scrollDown() }
            'r' -> {
                scrollTop = (p(0, 1) - 1).coerceIn(0, rows - 1)
                scrollBottom = (p(1, rows) - 1).coerceIn(scrollTop, rows - 1)
                cx = 0
                cy = 0
            }
            'n' -> if (nums.getOrNull(0) == 6) {
                // DSR：PSReadLine/cmd 用它问「光标现在在哪」，不回它就会画错位置
                val (rr, cc) = lastTextCursor()
                onReply?.invoke("\u001b[${rr + 1};${cc + 1}R")
            }
            'c' -> {
                onReply?.invoke(if (priv == '>') "\u001b[>0;276;0c" else "\u001b[?6c")
            }
            'h', 'l' -> if (priv == '?') {
                val on = final == 'h'
                if (nums.contains(25)) cursorVisible = on
            }
            's' -> Unit
            'u' -> Unit
        }
    }

    private fun sgr(nums: List<Int>) {
        var i = 0
        while (i < nums.size) {
            when (val n = nums[i]) {
                0 -> { curFg = -1; curBg = -1; curBold = false }
                1 -> curBold = true
                22 -> curBold = false
                in 30..37 -> curFg = n - 30
                in 90..97 -> curFg = n - 90 + 8
                39 -> curFg = -1
                in 40..47 -> curBg = n - 40
                in 100..107 -> curBg = n - 100 + 8
                49 -> curBg = -1
                38 -> if (nums.getOrNull(i + 1) == 5 && i + 2 < nums.size) { curFg = nums[i + 2]; i += 2 }
                48 -> if (nums.getOrNull(i + 1) == 5 && i + 2 < nums.size) { curBg = nums[i + 2]; i += 2 }
            }
            i++
        }
    }

    private fun putChar(c: Char) {
        val w = termCellWidth(c)
        // 宽字符放不下（只剩最后一格）时先换行，和 xterm 行为一致
        if (cx + w > cols) {
            cx = 0
            lineFeed()
        }
        if (cy !in 0 until rows) cy = rows - 1
        chars[cy][cx] = c
        fg[cy][cx] = curFg
        bg[cy][cx] = curBg
        bold[cy][cx] = curBold
        if (w == 2) {
            // 第二格记成「续格」：不显示字符，只占位，渲染时跳过
            chars[cy][cx + 1] = CONT
            fg[cy][cx + 1] = curFg
            bg[cy][cx + 1] = curBg
            bold[cy][cx + 1] = curBold
        }
        cx += w
    }

    /** 宽字符的续格标记（渲染时跳过，宽度归前一个字符）。 */
    companion object {
        const val CONT = '\u0000'
    }

    private fun lineFeed() {
        if (cy == scrollBottom) scrollUp() else if (cy < rows - 1) cy++
    }

    private fun reverseIndex() {
        if (cy == scrollTop) scrollDown() else if (cy > 0) cy--
    }

    private fun scrollUp() {
        // 整屏上滚时，顶行进入回滚缓冲；滚动区域内的局部滚动不进历史
        if (scrollTop == 0) {
            history.add(
                Line(
                    chars[0].copyOf(),
                    fg[0].copyOf(),
                    bg[0].copyOf(),
                    bold[0].copyOf()
                )
            )
            while (history.size > maxHistory) history.removeAt(0)
        }
        for (r in scrollTop until scrollBottom) copyRow(r, r + 1)
        clearRow(scrollBottom)
    }

    private fun scrollDown() {
        for (r in scrollBottom downTo scrollTop + 1) copyRow(r, r - 1)
        clearRow(scrollTop)
    }

    private fun copyRow(dst: Int, src: Int) {
        chars[src].copyInto(chars[dst])
        fg[src].copyInto(fg[dst])
        bg[src].copyInto(bg[dst])
        bold[src].copyInto(bold[dst])
    }

    private fun clearRow(r: Int) {
        chars[r].fill(' ')
        fg[r].fill(-1)
        bg[r].fill(-1)
        bold[r].fill(false)
    }

    private fun eraseDisplay(mode: Int) {
        when (mode) {
            0 -> {
                for (c in cx until cols) blank(cy, c)
                for (r in cy + 1 until rows) clearRow(r)
            }
            1 -> {
                for (r in 0 until cy) clearRow(r)
                for (c in 0..cx.coerceAtMost(cols - 1)) blank(cy, c)
            }
            else -> for (r in 0 until rows) clearRow(r)
        }
    }

    private fun eraseLine(mode: Int) {
        when (mode) {
            0 -> for (c in cx until cols) blank(cy, c)
            1 -> for (c in 0..cx.coerceAtMost(cols - 1)) blank(cy, c)
            else -> clearRow(cy)
        }
    }

    private fun blank(r: Int, c: Int) {
        if (r !in 0 until rows || c !in 0 until cols) return
        chars[r][c] = ' '
        fg[r][c] = -1
        bg[r][c] = -1
        bold[r][c] = false
    }

    private fun deleteChars(n: Int) {
        if (cy !in 0 until rows) return
        for (c in cx until cols) {
            val src = c + n
            if (src < cols) {
                chars[cy][c] = chars[cy][src]
                fg[cy][c] = fg[cy][src]
                bg[cy][c] = bg[cy][src]
                bold[cy][c] = bold[cy][src]
            } else blank(cy, c)
        }
    }

    private fun insertChars(n: Int) {
        if (cy !in 0 until rows) return
        for (c in cols - 1 downTo cx) {
            val src = c - n
            if (src >= cx) {
                chars[cy][c] = chars[cy][src]
                fg[cy][c] = fg[cy][src]
                bg[cy][c] = bg[cy][src]
                bold[cy][c] = bold[cy][src]
            } else blank(cy, c)
        }
    }

    private fun insertLines(n: Int) {
        for (k in 0 until n) {
            for (r in scrollBottom downTo cy + 1) copyRow(r, r - 1)
            clearRow(cy)
        }
    }

    private fun deleteLines(n: Int) {
        for (k in 0 until n) {
            for (r in cy until scrollBottom) copyRow(r, r + 1)
            clearRow(scrollBottom)
        }
    }
}

/**
 * 一个字符占几格。
 *
 * Windows 控制台把 CJK、全角符号、假名、谚文等按 **2 格**计；我们的网格必须一致，
 * 否则只要一行里混了中文，后面的列号、换行位置、光标就全歪。
 * 这里只处理 BMP（中文/日文/韩文/全角都在 BMP），emoji 走代理对暂不特殊处理。
 */
fun termCellWidth(c: Char): Int {
    val code = c.code
    return when {
        code < 0x1100 -> 1
        code in 0x1100..0x115F -> 2   // 谚文字母
        code in 0x2E80..0x303E -> 2   // CJK 部首/标点
        code in 0x3041..0x33FF -> 2   // 假名、CJK 兼容
        code in 0x3400..0x4DBF -> 2   // CJK 扩展 A
        code in 0x4E00..0x9FFF -> 2   // CJK 基本区
        code in 0xA000..0xA4CF -> 2   // 彝文/苗文
        code in 0xAC00..0xD7A3 -> 2   // 谚文音节
        code in 0xF900..0xFAFF -> 2   // CJK 兼容表意
        code in 0xFE30..0xFE4F -> 2   // CJK 兼容标点
        code in 0xFF00..0xFF60 -> 2   // 全角 ASCII
        code in 0xFFE0..0xFFE6 -> 2   // 全角符号
        else -> 1
    }
}

/**
 * ANSI 颜色索引 → RGB。
 *
 * 0-15 用 Windows 控制台那套配色（PowerShell 错误红、目录蓝都对得上），
 * 16-231 是 6×6×6 色立方，232-255 是灰阶。
 */
fun ansiRgb(index: Int): Int {
    val base = intArrayOf(
        0x0C0C0C, 0xC50F1F, 0x13A10E, 0xC19C00, 0x0037DA, 0x881798, 0x3A96DD, 0xCCCCCC,
        0x767676, 0xE74856, 0x16C60C, 0xF9F1A5, 0x3B78FF, 0xB4009E, 0x61D6D6, 0xF2F2F2,
    )
    if (index in 0..15) return base[index]
    if (index in 16..231) {
        val i = index - 16
        val r = i / 36
        val g = (i % 36) / 6
        val b = i % 6
        fun v(x: Int) = if (x == 0) 0 else 55 + x * 40
        return (v(r) shl 16) or (v(g) shl 8) or v(b)
    }
    if (index in 232..255) {
        val v = 8 + (index - 232) * 10
        return (v shl 16) or (v shl 8) or v
    }
    return 0xCCCCCC
}
