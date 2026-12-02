package com.cmzc.xj_file.app.ui

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cmzc.xj_file.app.R
import com.cmzc.xj_file.app.core.settings.AppSettings
import com.cmzc.xj_file.app.core.term.AnsiScreen
import com.cmzc.xj_file.app.core.term.KeyHaptics
import com.cmzc.xj_file.app.core.term.ansiRgb
import com.cmzc.xj_file.app.core.term.termCellWidth
import com.cmzc.xj_file.app.vm.ShellKind
import com.cmzc.xj_file.app.vm.TerminalController
import com.cmzc.xj_file.app.vm.TerminalTab
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// 经典控制台配色：PowerShell 深蓝 #012456，CMD 纯黑 #0C0C0C
private val PowerShellBg = Color(0xFF012456)
private val PowerShellFg = Color(0xFFEEEDF0)
private val CmdBg = Color(0xFF0C0C0C)
private val CmdFg = Color(0xFFCCCCCC)
private val TabBarBg = Color(0xFF1B1B1B)
private val TabLine = Color(0xFF333333)
private val KeyBg = Color(0xFF2A2A2A)
private val KeyFg = Color(0xFFE0E0E0)

private val TermStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 10.sp,
    lineHeight = 13.sp,
)

/** 按键行发出去的 ANSI 序列（真终端键码，不是本地动作）。 */
private object Keys {
    val ESC = "\u001b"
    val HOME = "\u001b[H"
    val END = "\u001b[F"
    val UP = "\u001b[A"
    val DOWN = "\u001b[B"
    val RIGHT = "\u001b[C"
    val LEFT = "\u001b[D"
    val PGUP = "\u001b[5~"
    val PGDN = "\u001b[6~"
    val INSERT = "\u001b[2~"
}

/**
 * 真终端页：PTY 会话 + ANSI 屏幕缓冲 + 标签页。
 *
 * 和上一版最大区别：远端开的是带 PTY 的 shell 通道，提示符、颜色、方向键、
 * PSReadLine 全部由远端自己处理；本地只负责「把字节画成屏幕格子」和「把按键发回去」。
 */
@Composable
fun TerminalScreen(
    controller: TerminalController,
    onBack: () -> Unit,
) {
    val tab = controller.active
    val context = LocalContext.current
    val view = LocalView.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var shiftOn by remember { mutableStateOf(false) }
    var ctrlOn by remember { mutableStateOf(false) }
    // 内置英文键盘（60% 配列）是否展开
    var builtInIme by remember { mutableStateOf(false) }
    var showShellPicker by remember { mutableStateOf(false) }
    var imeText by remember { mutableStateOf(TextFieldValue("")) }
    // 输入框里累积的是「这一行已经打出来的字符」，用它算增量，避免整段重发
    var lastSentLength by remember { mutableStateOf(0) }
    val clipboard = LocalClipboardManager.current

    // ===== 选区（Shift+方向键）与剪贴板 =====
    // 绝对坐标：[0]=行（回滚+活动屏幕），[1]=列
    var selAnchor by remember(tab?.id) { mutableStateOf<IntArray?>(null) }
    var selFocus by remember(tab?.id) { mutableStateOf<IntArray?>(null) }

    fun clearSelection() {
        selAnchor = null
        selFocus = null
    }

    fun absCursor(): IntArray? {
        val s = tab?.screen ?: return null
        val sn = s.snapshot()
        return intArrayOf(s.historySize + sn.cy, sn.cx)
    }

    /** Shift+方向键：从当前光标起选，或继续扩展当前选区终点。 */
    fun extendSelection(dRow: Int, dCol: Int) {
        val s = tab?.screen ?: return
        val base = selFocus ?: absCursor() ?: return
        if (selAnchor == null) selAnchor = base.copyOf()
        val total = s.totalLines()
        val nr = (base[0] + dRow).coerceIn(0, (total - 1).coerceAtLeast(0))
        val nc = (base[1] + dCol).coerceIn(0, (s.cols - 1).coerceAtLeast(0))
        selFocus = intArrayOf(nr, nc)
    }

    /** 抽出选区文本（跨行用 \n 连接，跳过 CJK 的续格）。 */
    fun selectionText(): String? {
        val a = selAnchor ?: return null
        val b = selFocus ?: return null
        val s = tab?.screen ?: return null
        val r1 = minOf(a[0], b[0])
        val r2 = maxOf(a[0], b[0])
        val forward = a[0] < b[0] || (a[0] == b[0] && a[1] <= b[1])
        val c1 = if (forward) a[1] else b[1]
        val c2 = if (forward) b[1] else a[1]
        val sb = StringBuilder()
        for (r in r1..r2) {
            val line = s.lineAt(r) ?: continue
            val from = if (r == r1) c1 else 0
            val to = if (r == r2) c2 else line.chars.size - 1
            if (from > to) continue
            var c = from
            while (c <= to && c < line.chars.size) {
                val ch = line.chars[c]
                if (ch != com.cmzc.xj_file.app.core.term.AnsiScreen.CONT) sb.append(ch)
                c++
            }
            if (r != r2) sb.append('\n')
        }
        return sb.toString()
    }

    fun copySelection(): Boolean {
        val t = selectionText() ?: return false
        if (t.isEmpty()) return false
        clipboard.setText(androidx.compose.ui.text.AnnotatedString(t))
        clearSelection()
        return true
    }

    // 切标签页：输入框清空，别把上一页的半行命令发到新会话
    LaunchedEffect(tab?.id) {
        imeText = TextFieldValue("")
        lastSentLength = 0
    }

    BackHandler { onBack() }

    // 终端页进出全屏：隐藏状态栏；退出时恢复
    DisposableEffect(Unit) {
        val controller0 = view.context.findActivity()?.window
            ?.let { WindowCompat.getInsetsController(it, view) }
        controller0?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { controller0?.show(WindowInsetsCompat.Type.statusBars()) }
    }

    fun send(text: String) {
        // 任何真正发给 shell 的输入都会移动光标，先取消选区
        clearSelection()
        val t = tab ?: return
        t.send(text.toByteArray(Charsets.UTF_8))
    }

    fun sendTyped(text: String) {
        clearSelection()
        val t = tab ?: return
        for (ch in text) {
            when {
                ch == '\n' || ch == '\r' -> t.send(byteArrayOf(0x0d))
                ctrlOn && ch.isLetter() -> {
                    t.send(byteArrayOf((ch.uppercaseChar().code - 'A'.code + 1).toByte()))
                    ctrlOn = false
                }
                shiftOn && ch.isLetter() -> {
                    t.send(ch.uppercaseChar().toString().toByteArray(Charsets.UTF_8))
                    shiftOn = false
                }
                else -> t.send(ch.toString().toByteArray(Charsets.UTF_8))
            }
        }
    }


    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            TerminalTabBar(
                controller = controller,
                onPickShell = { showShellPicker = true }
            )

            if (tab != null) {
                TerminalView(
                    tab = tab,
                    modifier = Modifier.weight(1f),
                    onTap = {
                        // 点一下终端：清掉选区，再决定要不要拉系统输入法
                        selAnchor = null
                        selFocus = null
                        if (!builtInIme) {
                            focusRequester.requestFocus()
                            keyboard?.show()
                        }
                    },
                    onResize = { c, r -> controller.resizeActive(c, r) },
                    selAnchor = selAnchor,
                    selFocus = selFocus,
                )

                // 隐藏输入框：只负责接输入法/软键盘的字符，真正显示的是上面的 ANSI 屏幕
                BasicTextField(
                    value = imeText,
                    onValueChange = { v ->
                        // 输入法有输入 = 光标会动，先取消选区
                        clearSelection()
                        val t = v.text
                        val nl = t.indexOfAny(charArrayOf('\n', '\r'))
                        if (nl >= 0) {
                            val head = t.substring(0, nl)
                            if (head.length > lastSentLength) sendTyped(head.substring(lastSentLength))
                            tab.send(byteArrayOf(0x0d))
                            imeText = TextFieldValue("")
                            lastSentLength = 0
                        } else {
                            // 和「上次已发送的内容」做前缀比对：
                            // 输入法的清空/删除/替换都会走到这里，按差异补发退格 + 新字符，
                            // 不能只看长度——清空时长度变化和光标位置容易对不上。
                            val old = imeText.text
                            var p = 0
                            while (p < old.length && p < t.length && old[p] == t[p]) p++
                            val removed = old.length - p
                            repeat(removed) { tab.send(byteArrayOf(0x7f)) }
                            val added = t.substring(p)
                            if (added.isNotEmpty()) sendTyped(added)
                            lastSentLength = t.length
                            imeText = v
                        }
                    },
                    modifier = Modifier
                        .size(1.dp)
                        .focusRequester(focusRequester),
                    textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                    cursorBrush = SolidColor(Color.Transparent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.None)
                )

                ExtraKeysRow(
                    shiftOn = shiftOn,
                    onShift = { shiftOn = !shiftOn },
                    ctrlOn = ctrlOn,
                    onCtrl = { ctrlOn = !ctrlOn },
                    onEsc = {
                        clearSelection()
                        send(Keys.ESC)
                    },
                    onInput = {
                        builtInIme = false
                        focusRequester.requestFocus()
                        keyboard?.show()
                    },
                    onBuiltIn = {
                        builtInIme = !builtInIme
                        if (builtInIme) keyboard?.hide()
                    },
                    onHome = { send(Keys.HOME) },
                    onEnd = { send(Keys.END) },
                    onUp = { if (shiftOn) extendSelection(-1, 0) else send(Keys.UP) },
                    onDown = { if (shiftOn) extendSelection(1, 0) else send(Keys.DOWN) },
                    onLeft = { if (shiftOn) extendSelection(0, -1) else send(Keys.LEFT) },
                    onRight = { if (shiftOn) extendSelection(0, 1) else send(Keys.RIGHT) },
                    onEnter = {
                        clearSelection()
                        send("\r")
                    },
                    onInsert = {
                        // Insert / Shift+Insert：优先粘贴剪贴板，空了才发真正的 Insert 键
                        val clip = clipboard.getText()?.text
                        if (!clip.isNullOrEmpty()) send(clip) else send(Keys.INSERT)
                    },
                )

                if (builtInIme) {
                    // 和「终端区 / 两排按钮」之间那条白线一致的分隔
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White)
                    )
                    BuiltInKeyboard(
                        modifier = Modifier.fillMaxWidth(),
                        onText = { text ->
                            clearSelection()
                            tab.send(text.toByteArray(Charsets.UTF_8))
                        },
                        onKey = { code ->
                            clearSelection()
                            tab.send(byteArrayOf(code.toByte()))
                        },
                        onCopy = { copySelection() },
                        onCut = { copySelection() },
                        onPaste = { clip ->
                            if (clip.isNotEmpty()) tab.send(clip.toByteArray(Charsets.UTF_8))
                        },
                    )
                }
            }
        }
    }

    if (showShellPicker) {
        TerminalShellPickerDialog(
            onDismiss = { showShellPicker = false },
            onPick = { shell ->
                controller.openTab(shell)
                showShellPicker = false
            }
        )
    }
}

// ================= 终端渲染 =================
@Composable
private fun TerminalView(
    tab: TerminalTab,
    modifier: Modifier,
    onTap: () -> Unit,
    onResize: (Int, Int) -> Unit,
    selAnchor: IntArray?,
    selFocus: IntArray?,
) {
    val snap = remember(tab.screen.version) { tab.screen.snapshot() }
    val bg = if (tab.shell == ShellKind.POWERSHELL) PowerShellBg else CmdBg
    val fg = if (tab.shell == ShellKind.POWERSHELL) PowerShellFg else CmdFg
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val metrics = remember(measurer) { measurer.measure("M", TermStyle) }
    val charW = metrics.size.width.toFloat()
    val rowH = metrics.size.height.toFloat()
    val padX = with(density) { 4.dp.toPx() }
    val padY = with(density) { 2.dp.toPx() }

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    // 1=最灵敏（约 0.4 行高滑一行），5=最迟钝（约 1.6 行高滑一行）
    val scrollStep by AppSettings.termScrollStep.collectAsStateWithLifecycle()
    // 0 = 贴在底部；>0 = 往上翻了多少行（回滚）
    var scrollOffset by remember(tab.id) { mutableIntStateOf(0) }

    val cols = if (viewport.width > 0) {
        ((viewport.width - padX) / charW).toInt().coerceAtLeast(8)
    } else {
        tab.screen.cols
    }
    val viewRows = if (viewport.height > 0) {
        ((viewport.height - padY) / rowH).toInt().coerceAtLeast(2)
    } else {
        tab.screen.rows
    }

    // 视口尺寸（键盘弹出/收起、旋转）变化 → 本地网格和远端 PTY 一起 resize
    LaunchedEffect(tab.id, cols, viewRows) {
        if (viewport.width > 0 && (tab.screen.cols != cols || tab.screen.rows != viewRows)) {
            onResize(cols, viewRows)
        }
    }

    val total = tab.screen.totalLines()
    val maxScroll = (total - viewRows).coerceAtLeast(0)
    // pointerInput 的块只在 key 变化时重建；maxScroll 会随后续 resize 变化，
    // 直接捕获会拿到旧值（永远是 0），所以用 rememberUpdatedState 读最新的。
    val maxScrollState = rememberUpdatedState(maxScroll)
    LaunchedEffect(maxScroll) {
        if (scrollOffset > maxScroll) scrollOffset = maxScroll
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .pointerInput(tab.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragged = false
                    var accum = 0f
                    var scrollAccum = 0f
                    // 灵敏度：1=最灵敏（0.4 行高翻一行），5=最迟钝（1.6 行高翻一行）
                    val pxPerLine = rowH * (0.4f + 0.3f * (scrollStep - 1))
                    verticalDrag(down.id) { change ->
                        val dy = change.positionChange().y
                        if (!dragged) {
                            accum += dy
                            if (abs(accum) > viewConfiguration.touchSlop) {
                                dragged = true
                                scrollAccum = 0f
                            }
                        } else {
                            change.consume()
                            // 手指移动累计到 pxPerLine 才翻一行：慢滑也能一行一行走。
                            // 方向：手指往下（dy>0）翻历史，往上（dy<0）回新内容。
                            scrollAccum += dy
                            while (scrollAccum >= pxPerLine) {
                                scrollAccum -= pxPerLine
                                scrollOffset = (scrollOffset + 1).coerceIn(0, maxScrollState.value)
                            }
                            while (scrollAccum <= -pxPerLine) {
                                scrollAccum += pxPerLine
                                scrollOffset = (scrollOffset - 1).coerceIn(0, maxScrollState.value)
                            }
                        }
                    }
                    if (!dragged) {
                        // 点击终端：回到最底部并聚焦（真实终端里点一下也是回到输入行）
                        scrollOffset = 0
                        onTap()
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { viewport = it.size }
        ) {
            drawScreen(
                screen = tab.screen,
                snap = snap,
                scrollOffset = scrollOffset,
                viewRows = viewRows,
                // 锚点取「光标行」和「最后有内容的行」的较大者：
                // 正常输出两行都会前进；PSReadLine 重绘把光标瞬间移到上面时，
                // 内容末行还留着，窗口就不会跳。
                followRow = tab.screen.historySize +
                    maxOf(snap.cy, tab.screen.lastContentRow()),
                defaultFg = fg,
                defaultBg = bg,
                measurer = measurer,
                charW = charW,
                rowH = rowH,
                padX = padX,
                padY = padY,
                selRow1 = selAnchor?.getOrNull(0) ?: -1,
                selCol1 = selAnchor?.getOrNull(1) ?: -1,
                selRow2 = selFocus?.getOrNull(0) ?: -1,
                selCol2 = selFocus?.getOrNull(1) ?: -1,
            )
        }

        if (tab.status.isNotEmpty()) {
            Text(
                text = tab.status,
                color = Color(0xFFFFD54F),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * 按格子画可见区域。
 *
 * 行来自 screen 的「回滚缓冲 + 活动屏幕」，从 [scrollOffset] 行往上数；
 * 所有字符按 col * charW 定位，CJK 横向缩放塞进 2 格，光标是整格反色块。
 */
private fun DrawScope.drawScreen(
    screen: AnsiScreen,
    snap: AnsiScreen.Snapshot,
    scrollOffset: Int,
    viewRows: Int,
    followRow: Int,
    defaultFg: Color,
    defaultBg: Color,
    measurer: TextMeasurer,
    charW: Float,
    rowH: Float,
    padX: Float,
    padY: Float,
    selRow1: Int,
    selCol1: Int,
    selRow2: Int,
    selCol2: Int,
) {
    drawRect(defaultBg)
    val total = screen.totalLines()
    // 先按画布的实际高度算出能画几行，再用它算窗口起点。
    // 之前用 viewRows 算：键盘弹起时 viewRows 还是上一帧的大值，窗口会整体偏上，
    // 提示符就跑到输出中间去了（录屏里那个 bug）。
    val fitRows = ((size.height - padY) / rowH).toInt().coerceAtLeast(0)
    val rows = minOf(viewRows, fitRows)
    val maxOffset = (total - rows).coerceAtLeast(0)
    val off = scrollOffset.coerceIn(0, maxOffset)
    // 不滚动时让窗口跟着光标：键盘弹起窗口变矮，光标（提示符）始终可见；
    // 网格本身不变，所以不会出现「内容被推到历史里」。
    val start = if (off > 0) {
        (total - rows - off).coerceAtLeast(0)
    } else {
        (followRow - rows + 1).coerceIn(0, maxOffset)
    }
    for (i in 0 until rows) {
        val line = screen.lineAt(start + i) ?: continue
        // 这一行要反色显示的列范围
        var from = -1
        var to = -1
        if (selRow1 >= 0 && selRow2 >= 0) {
            val a = start + i
            val r1 = minOf(selRow1, selRow2)
            val r2 = maxOf(selRow1, selRow2)
            if (a in r1..r2) {
                val forward = selRow1 < selRow2 || (selRow1 == selRow2 && selCol1 <= selCol2)
                val c1 = if (forward) selCol1 else selCol2
                val c2 = if (forward) selCol2 else selCol1
                from = if (a == r1) c1 else 0
                to = if (a == r2) c2 else screen.cols - 1
                if (to < from) {
                    from = -1
                    to = -1
                }
            }
        }
        drawLine(line, i, defaultFg, defaultBg, measurer, charW, rowH, padX, padY, from, to)
    }
    // 只有贴底时才画光标，翻历史时不画
    if (off == 0 && snap.cursorVisible) {
        val cursorViewRow = followRow - start
        if (cursorViewRow in 0 until rows) {
            drawCursor(
                snap, cursorViewRow, defaultFg, defaultBg,
                measurer, charW, rowH, padX, padY
            )
        }
    }
}
private fun DrawScope.drawLine(
    line: AnsiScreen.Line,
    rowIndex: Int,
    defaultFg: Color,
    defaultBg: Color,
    measurer: TextMeasurer,
    charW: Float,
    rowH: Float,
    padX: Float,
    padY: Float,
    // 选区：这一行需要反色显示的列范围（-1 表示没有）
    selFrom: Int = -1,
    selTo: Int = -1,
) {
    val y = padY + rowIndex * rowH
    if (y >= size.height) return
    // 先把选区整块刷成前景色，再把字用背景色描上去 = 反色
    if (selFrom >= 0 && selTo >= selFrom) {
        drawRect(
            color = defaultFg,
            topLeft = Offset(padX + selFrom * charW, y),
            size = Size((selTo - selFrom + 1) * charW, rowH)
        )
    }
    val cols = line.chars.size
    var col = 0
    while (col < cols) {
        val ch = line.chars[col]
        if (ch == AnsiScreen.CONT) {
            col++
            continue
        }
        val f = line.fg[col]
        val b = line.bg[col]
        val bold = line.bold[col]
        val inv = selFrom >= 0 && col in selFrom..selTo
        val color = when {
            inv -> defaultBg
            f < 0 -> defaultFg
            else -> Color(ansiRgb(f) or 0xFF000000.toInt())
        }
        val cells = termCellWidth(ch)
        if (b >= 0 && !inv) {
            drawRect(
                color = Color(ansiRgb(b) or 0xFF000000.toInt()),
                topLeft = Offset(padX + col * charW, y),
                size = Size(charW * cells, rowH)
            )
        }
        if (cells == 2) {
            val layout = measurer.measure(
                ch.toString(),
                TermStyle.copy(color = color, fontWeight = if (bold) FontWeight.Bold else null)
            )
            val glyphW = layout.size.width.toFloat()
            val scaleX = if (glyphW > 0f) (charW * 2f) / glyphW else 1f
            withTransform({
                translate(left = padX + col * charW, top = y)
                scale(scaleX = scaleX, scaleY = 1f, pivot = Offset.Zero)
            }) {
                drawText(layout, topLeft = Offset.Zero)
            }
            col += 2
        } else {
            val sb = StringBuilder()
            var end = col
            while (end < cols) {
                val c2 = line.chars[end]
                if (c2 == AnsiScreen.CONT || termCellWidth(c2) == 2) break
                val inv2 = selFrom >= 0 && end in selFrom..selTo
                if (inv2 != inv) break
                if (line.fg[end] != f || line.bg[end] != b || line.bold[end] != bold) break
                sb.append(c2)
                end++
            }
            drawText(
                textMeasurer = measurer,
                text = sb.toString(),
                topLeft = Offset(padX + col * charW, y),
                style = TermStyle.copy(
                    color = color,
                    fontWeight = if (bold) FontWeight.Bold else null
                ),
                softWrap = false
            )
            col = end
        }
    }
}

private fun DrawScope.drawCursor(
    snap: AnsiScreen.Snapshot,
    viewRow: Int,
    defaultFg: Color,
    defaultBg: Color,
    measurer: TextMeasurer,
    charW: Float,
    rowH: Float,
    padX: Float,
    padY: Float,
) {
    var c0 = snap.cx.coerceIn(0, snap.cols - 1)
    if (snap.chars[snap.cy][c0] == AnsiScreen.CONT && c0 > 0) c0--
    val curCh = snap.chars[snap.cy][c0]
    val wide = curCh != AnsiScreen.CONT && termCellWidth(curCh) == 2
    val cw = if (wide) 2 else 1
    val x = padX + c0 * charW
    val y = padY + viewRow * rowH
    if (y >= size.height) return
    drawRect(defaultFg, Offset(x, y), Size(charW * cw, rowH))
    if (curCh != ' ' && curCh != AnsiScreen.CONT) {
        val layout = measurer.measure(curCh.toString(), TermStyle.copy(color = defaultBg))
        if (wide) {
            val glyphW = layout.size.width.toFloat()
            val scaleX = if (glyphW > 0f) (charW * 2f) / glyphW else 1f
            withTransform({
                translate(left = x, top = y)
                scale(scaleX = scaleX, scaleY = 1f, pivot = Offset.Zero)
            }) {
                drawText(layout, topLeft = Offset.Zero)
            }
        } else {
            drawText(layout, topLeft = Offset(x, y))
        }
    }
}

// ================= 标签栏 =================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TerminalTabBar(
    controller: TerminalController,
    onPickShell: () -> Unit,
) {
    val tabs = controller.tabs
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(TabBarBg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 平分宽度：1 个占满，2 个各半……越开越多慢慢挤小，窄到只够图标就长按删除
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            val count = tabs.size.coerceAtLeast(1)
            val per = maxWidth / count
            val minWidth = 46.dp
            if (per >= minWidth) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { t ->
                        TabHeader(
                            controller = controller,
                            tab = t,
                            width = per,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { t ->
                        TabHeader(
                            controller = controller,
                            tab = t,
                            width = minWidth,
                            modifier = Modifier.width(minWidth)
                        )
                    }
                }
            }
        }
        IconButton(onClick = { controller.openTab() }, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.Add, contentDescription = "新建标签页", tint = KeyFg)
        }
        IconButton(onClick = onPickShell, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.ArrowDropDown, contentDescription = "选择新标签页类型", tint = KeyFg)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabHeader(
    controller: TerminalController,
    tab: TerminalTab,
    width: Dp,
    modifier: Modifier = Modifier,
) {
    val selected = tab.id == controller.activeId
    val showTitle = width >= 66.dp
    val showClose = width >= 104.dp
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(if (selected) Color.Black else TabBarBg)
            // 分隔线画在格子最右边 1px，不占布局宽度：之前用 Box 当子元素，
            // 线会挤在 X 旁边、看起来像穿模。
            .drawBehind {
                drawRect(
                    color = TabLine,
                    topLeft = Offset(size.width - 1.dp.toPx(), 0f),
                    size = Size(1.dp.toPx(), size.height)
                )
            }
            .combinedClickable(
                onClick = { controller.select(tab.id) },
                onLongClick = { controller.close(tab.id) }
            )
            .padding(start = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShellIcon(tab.shell)
        if (showTitle) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = tab.title,
                color = if (selected) Color.White else KeyFg,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (showClose) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "关闭标签页",
                tint = if (selected) Color.White else KeyFg,
                modifier = Modifier
                    .size(14.dp)
                    .clickable { controller.close(tab.id) }
            )
        }
    }
}

/** 真图标：PowerShell 斜蓝 `>_` / CMD 控制台窗口。 */
@Composable
private fun ShellIcon(shell: ShellKind) {
    Image(
        painter = painterResource(
            id = if (shell == ShellKind.POWERSHELL) R.drawable.ic_term_ps else R.drawable.ic_term_cmd
        ),
        contentDescription = null,
        modifier = Modifier.size(20.dp)
    )
}

@Composable
fun TerminalShellPickerDialog(
    onDismiss: () -> Unit,
    onPick: (ShellKind) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择终端") },
        text = {
            Column {
                ShellPickerRow("PowerShell", ShellKind.POWERSHELL) { onPick(ShellKind.POWERSHELL) }
                ShellPickerRow("CMD", ShellKind.CMD) { onPick(ShellKind.CMD) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun ShellPickerRow(label: String, shell: ShellKind, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShellIcon(shell)
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 15.sp)
    }
}

// ================= 内置英文键盘（60% 配列 / 61 键） =================

private enum class KbKind { CHAR, BACKSPACE, TAB, ENTER, SPACE, SHIFT, CAPS, CTRL, ALT, ESC, SUPER, FN, NONE }

private data class KbKey(
    val label: String,
    val width: Float,
    val kind: KbKind = KbKind.CHAR,
    /** 上档字符（双字符键的上面那个小字）。 */
    val shiftLabel: String? = null,
)

// 每行合计 15 个标准键宽；底行按 Ctrl | Super | Alt | Space | Alt | Fn | Ctrl，空格加长补偿
private val KbRow1 = listOf(
    KbKey("Esc", 1f, KbKind.ESC),
    KbKey("`", 1f, shiftLabel = "~"),
    KbKey("1", 1f, shiftLabel = "!"),
    KbKey("2", 1f, shiftLabel = "@"),
    KbKey("3", 1f, shiftLabel = "#"),
    KbKey("4", 1f, shiftLabel = "$"),
    KbKey("5", 1f, shiftLabel = "%"),
    KbKey("6", 1f, shiftLabel = "^"),
    KbKey("7", 1f, shiftLabel = "&"),
    KbKey("8", 1f, shiftLabel = "*"),
    KbKey("9", 1f, shiftLabel = "("),
    KbKey("0", 1f, shiftLabel = ")"),
    KbKey("-", 1f, shiftLabel = "_"),
    KbKey("=", 1f, shiftLabel = "+"),
    KbKey("⌫", 1f, KbKind.BACKSPACE),
)
private val KbRow2 = listOf(KbKey("Tab", 1.5f, KbKind.TAB)) +
    "qwertyuiop".map { KbKey(it.toString(), 1f) } +
    listOf(
        KbKey("[", 1f, shiftLabel = "{"),
        KbKey("]", 1f, shiftLabel = "}"),
        KbKey("\\", 1.5f, shiftLabel = "|"),
    )
private val KbRow3 = listOf(KbKey("Caps", 1.75f, KbKind.CAPS)) +
    "asdfghjkl".map { KbKey(it.toString(), 1f) } +
    listOf(
        KbKey(";", 1f, shiftLabel = ":"),
        KbKey("'", 1f, shiftLabel = "\""),
        KbKey("Enter", 2.25f, KbKind.ENTER),
    )
private val KbRow4 = listOf(KbKey("Shift", 2.25f, KbKind.SHIFT)) +
    "zxcvbnm".map { KbKey(it.toString(), 1f) } +
    listOf(
        KbKey(",", 1f, shiftLabel = "<"),
        KbKey(".", 1f, shiftLabel = ">"),
        KbKey("/", 1f, shiftLabel = "?"),
        KbKey("Shift", 2.75f, KbKind.SHIFT),
    )
private val KbRow5 = listOf(
    KbKey("Ctrl", 1.25f, KbKind.CTRL),
    KbKey("Super", 1.25f, KbKind.SUPER),
    KbKey("Alt", 1.25f, KbKind.ALT),
    KbKey("", 7.5f, KbKind.SPACE),
    KbKey("Alt", 1.25f, KbKind.ALT),
    KbKey("Fn", 1.25f, KbKind.FN),
    KbKey("Ctrl", 1.25f, KbKind.CTRL),
)
private val KbRows = listOf(KbRow1, KbRow2, KbRow3, KbRow4, KbRow5)

/** Fn 层：Fn + 数字/符号 发 F1..F12（xterm 序列）。 */
private val KbFnKeys = mapOf(
    "1" to "\u001bOP", "2" to "\u001bOQ", "3" to "\u001bOR", "4" to "\u001bOS",
    "5" to "\u001b[15~", "6" to "\u001b[17~", "7" to "\u001b[18~", "8" to "\u001b[19~",
    "9" to "\u001b[20~", "0" to "\u001b[21~", "-" to "\u001b[23~", "=" to "\u001b[24~",
)

/**
 * 内置英文键盘：仿 Windows 10 软键盘的五排布局。
 *
 * 尺寸全部用「键盘宽度的百分比」：每行 15 个标准键宽，键高 1.45 个键宽，
 * 缝隙 0.07 个键宽 —— 不依赖 dp，换任何手机比例都一样，手感接近硬键盘。
 */
@Composable
private fun BuiltInKeyboard(
    modifier: Modifier = Modifier,
    onText: (String) -> Unit,
    onKey: (Int) -> Unit,
    onCopy: () -> Boolean,
    onCut: () -> Boolean,
    onPaste: (String) -> Unit,
) {
    var shift by remember { mutableStateOf(false) }
    var caps by remember { mutableStateOf(false) }
    var ctrl by remember { mutableStateOf(false) }
    var alt by remember { mutableStateOf(false) }
    var fn by remember { mutableStateOf(false) }
    // 按键震动：开关和强度都从设置里读，具体振动逻辑在 KeyHaptics 里
    val vibOn by AppSettings.keyVibration.collectAsStateWithLifecycle()
    val vibStrength by AppSettings.keyVibrationStrength.collectAsStateWithLifecycle()
    val vibContext = LocalContext.current
    fun buzz() {
        if (vibOn) KeyHaptics.vibrate(vibContext, vibStrength)
    }
    // 刚按下的键（行/列），用来在键上方弹一个预览气泡
    var pressedRow by remember { mutableIntStateOf(-1) }
    var pressedCol by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()

    // 剪贴板：Insert / Shift+Insert / Ctrl+V 粘贴；Ctrl+C / Ctrl+X 先发控制码
    // （等做选区后再改成「有选区就复制/剪切」）
    val clipboard = LocalClipboardManager.current
    fun paste() {
        val t = clipboard.getText()?.text
        if (!t.isNullOrEmpty()) onPaste(t)
    }

    fun tap(k: KbKey) {
        when (k.kind) {
            KbKind.SHIFT -> shift = !shift
            KbKind.CAPS -> caps = !caps
            KbKind.CTRL -> ctrl = !ctrl
            KbKind.ALT -> alt = !alt
            KbKind.FN -> fn = !fn
            KbKind.BACKSPACE -> onKey(0x7f)
            KbKind.TAB -> onKey(0x09)
            KbKind.ENTER -> onKey(0x0d)
            KbKind.ESC -> onKey(0x1b)
            KbKind.SPACE -> onText(" ")
            KbKind.SUPER, KbKind.NONE -> Unit
            KbKind.CHAR -> {
                val fnSeq = if (fn) KbFnKeys[k.label] else null
                val ch = if (k.label.length == 1) k.label[0].lowercaseChar() else ' '
                when {
                    fnSeq != null -> onText(fnSeq)
                    ctrl && ch == 'v' -> {
                        paste()
                        ctrl = false
                    }
                    ctrl && ch == 'c' -> {
                        // 有选区就复制；没有选区才把 Ctrl+C 当「中断」发给 shell
                        if (!onCopy()) onKey(0x03)
                        ctrl = false
                    }
                    ctrl && ch == 'x' -> {
                        // 终端里删不掉已输出的内容，剪切=复制并清选区
                        if (!onCut()) onKey(0x18)
                        ctrl = false
                    }
                    ctrl && k.label.length == 1 && k.label[0].isLetter() -> {
                        onKey(k.label[0].uppercaseChar().code - 'A'.code + 1)
                        ctrl = false
                    }
                    k.label.length == 1 && k.label[0].isLetter() -> {
                        val upper = shift.xor(caps)
                        onText(if (upper) k.label.uppercase() else k.label.lowercase())
                    }
                    shift && k.shiftLabel != null -> onText(k.shiftLabel)
                    else -> onText(k.label)
                }
                if (shift) shift = false
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(TabBarBg)
    ) {
        val unit = maxWidth / 15f
        val gap = unit * 0.07f
        val pad = unit * 0.10f
        // 键高按宽度的比例来（不拉伸），保持硬键盘的手感
        val keyH = unit * 1.45f
        // 字再放大一点
        val fontSize = with(LocalDensity.current) { (unit * 0.46f).toSp() }
        val smallFont = with(LocalDensity.current) { (unit * 0.34f).toSp() }
        val contentW = maxWidth - pad * 2

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            for ((rowIdx, row) in KbRows.withIndex()) {
                val rowW = contentW - gap * (row.size - 1)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(keyH),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    for ((colIdx, k) in row.withIndex()) {
                        // key(...) 让每个按键有自己的 pressed 状态（循环里直接 remember 会串）
                        key(rowIdx, colIdx) {
                            var pressed by remember { mutableStateOf(false) }
                            val active = (k.kind == KbKind.SHIFT && shift) ||
                                (k.kind == KbKind.CAPS && caps) ||
                                (k.kind == KbKind.CTRL && ctrl) ||
                                (k.kind == KbKind.ALT && alt) ||
                                (k.kind == KbKind.FN && fn)
                            Box(
                                modifier = Modifier
                                    .width(rowW * (k.width / 15f))
                                    .fillMaxHeight()
                                    // 按下时轻微缩小 + 提亮，手感接近硬键盘
                                    .graphicsLayer {
                                        val s = if (pressed) 0.94f else 1f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .background(
                                        when {
                                            pressed -> Color(0xFF5E5E5E)
                                            active -> KeyFg
                                            k.kind == KbKind.SUPER -> Color(0xFF2A2A2A)
                                            else -> KeyBg
                                        },
                                        RoundedCornerShape(unit * 0.12f)
                                    )
                                    .pointerInput(k) {
                                        val longPressMs = viewConfiguration.longPressTimeoutMillis
                                        detectTapGestures(
                                            onPress = {
                                                buzz()
                                                pressed = true
                                                pressedRow = rowIdx
                                                pressedCol = colIdx
                                                scope.launch {
                                                    delay(320)
                                                    if (pressedRow == rowIdx && pressedCol == colIdx) {
                                                        pressedRow = -1
                                                        pressedCol = -1
                                                    }
                                                }
                                                if (k.kind == KbKind.BACKSPACE) {
                                                    // 点一下删一个；按住 400ms 后连发
                                                    onKey(0x7f)
                                                    coroutineScope {
                                                        val job = launch {
                                                            delay(longPressMs)
                                                            while (isActive) {
                                                                onKey(0x7f)
                                                                delay(45)
                                                            }
                                                        }
                                                        try {
                                                            awaitRelease()
                                                        } finally {
                                                            job.cancel()
                                                        }
                                                    }
                                                } else {
                                                    tap(k)
                                                    awaitRelease()
                                                }
                                                pressed = false
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                            // 字母键一律大写显示；实际输入大小写仍由 Shift/Caps 决定
                            val shown = if (k.kind == KbKind.CHAR && k.label.length == 1 &&
                                k.label[0].isLetter()
                            ) {
                                k.label.uppercase()
                            } else {
                                k.label
                            }
                            // 窄键上的长标签（比如 Super）自动缩一号，避免折行
                            val labelSize = if (shown.length >= 4 && k.width <= 1.5f) {
                                fontSize * 0.68f
                            } else {
                                fontSize
                            }
                            // 激活的修饰键用反色（浅底深字），不是蓝色
                            val labelColor = when {
                                active -> Color(0xFF1C1C1C)
                                k.kind == KbKind.SUPER -> Color(0xFF555555)
                                else -> KeyFg
                            }
                            if (k.shiftLabel != null) {
                                // 双字符键：上档小字 + 下档大字，和 Windows 软键盘一致
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = k.shiftLabel,
                                        color = labelColor,
                                        fontSize = smallFont,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = shown,
                                        color = labelColor,
                                        fontSize = labelSize,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            } else if (shown.isNotEmpty()) {
                                Text(
                                    text = shown,
                                    color = labelColor,
                                    fontSize = labelSize,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            // F / J 的定位横线：短一点、暗一点、再往下挪一点
                            if (k.kind == KbKind.CHAR &&
                                (k.label.equals("f", true) || k.label.equals("j", true))
                            ) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = keyH * 0.13f)
                                        .width(unit * 0.36f)
                                        .height(unit * 0.06f)
                                        .background(
                                            Color(0xFF585858),
                                            RoundedCornerShape(unit * 0.03f)
                                        )
                                )
                            }

                            // 按下时在键正上方弹一个预览气泡，看清楚点了什么
                            if (pressedRow == rowIdx && pressedCol == colIdx && shown.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = -(keyH + 8.dp))
                                        .background(Color(0xFF4A4A4A), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = shown,
                                        color = Color.White,
                                        fontSize = fontSize * 1.25f,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}
// ================= 按键行 =================

@Composable
private fun ExtraKeysRow(
    shiftOn: Boolean,
    onShift: () -> Unit,
    ctrlOn: Boolean,
    onCtrl: () -> Unit,
    onEsc: () -> Unit,
    onInput: () -> Unit,
    onBuiltIn: () -> Unit,
    onHome: () -> Unit,
    onEnd: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onEnter: () -> Unit,
    onInsert: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TabBarBg)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // 左边两排、右边一个跨两行的 Enter。
        // 外层行用 IntrinsicSize.Min 取两排的自然高度，否则 Enter 的 fillMaxHeight 会撑满整页。
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Column(
                modifier = Modifier.weight(6f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    TermKey("ESC", Modifier.weight(1f), onEsc)
                    TermKey("Input", Modifier.weight(1f), onInput)
                    TermKey("B-Input", Modifier.weight(1f), onBuiltIn)
                    TermKey("HOME", Modifier.weight(1f), onHome)
                    TermKey("↑", Modifier.weight(1f), onUp)
                    TermKey("END", Modifier.weight(1f), onEnd)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    TermKey("SHIFT", Modifier.weight(1f), onShift, active = shiftOn)
                    TermKey("CTRL", Modifier.weight(1f), onCtrl, active = ctrlOn)
                    TermKey("INSERT", Modifier.weight(1f), onInsert)
                    TermKey("←", Modifier.weight(1f), onLeft)
                    TermKey("↓", Modifier.weight(1f), onDown)
                    TermKey("→", Modifier.weight(1f), onRight)
                }
            }
            // PGUP/PGDN 合并成这一个 Enter，纵向占满两行
            TermKey("Enter", Modifier.weight(1f).fillMaxHeight(), onEnter)
        }
    }
}

@Composable
private fun TermKey(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    Box(
        modifier = modifier
            .heightIn(min = 34.dp)
            .background(if (active) Color(0xFF37527A) else KeyBg, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = KeyFg,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

/** Compose 的 LocalView.context 可能是 ContextWrapper，往上找到真正的 Activity。 */
private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
