package com.cmzc.xj_file.app.core.settings

import android.content.Context
import android.content.SharedPreferences
import com.cmzc.xj_file.app.core.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 外观颜色模式。 */
enum class AppColorMode(val key: String, val title: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色")
}

/**
 * 可以单独设置颜色的模块。
 * key 用于 SharedPreferences，title 显示在设置页。
 */
enum class ColorModule(val key: String, val title: String) {
    FOLDER("folder", "文件夹"),
    BUTTON("button", "按钮")
}

/**
 * App 级设置（动画、下拉刷新、外观）。
 *
 * 为什么是 object + StateFlow 而不是塞进某个 ViewModel：
 * 主界面和设置页是两个 Activity，只有单例才能让两边立刻看到同一份值；
 * 每次写入同时落 SharedPreferences，进程被杀也不丢。
 *
 * 「模块颜色」存的是 ARGB；**null 表示自动**（自动 = 该模块原本的默认色，见 Theme.kt）。
 */
object AppSettings {

    private const val PREFS = "xj_app_settings"
    private const val KEY_ANIMATIONS = "animations"
    private const val KEY_PULL_REFRESH = "pull_refresh"
    private const val KEY_COLOR_MODE = "color_mode"
    private const val KEY_COLOR_PREFIX = "color_"
    private const val KEY_M3_PALETTE = "m3_palette"
    private const val KEY_MEDIA_ISOLATION = "media_isolation"
    private const val KEY_FILE_ICON_COLORS = "file_icon_colors"
    private const val KEY_FOLDER_SIZES = "folder_sizes"
    private const val KEY_TERM_SCROLL_STEP = "term_scroll_step"
    private const val KEY_KEY_VIBRATION = "key_vibration"
    private const val KEY_KEY_VIBRATION_STRENGTH = "key_vibration_strength"
    private const val KEY_LANGUAGE = "language"

    private lateinit var prefs: SharedPreferences

    private val _animations = MutableStateFlow(true)
    val animations: StateFlow<Boolean> = _animations.asStateFlow()

    private val _pullToRefresh = MutableStateFlow(false)
    val pullToRefresh: StateFlow<Boolean> = _pullToRefresh.asStateFlow()

    private val _colorMode = MutableStateFlow(AppColorMode.SYSTEM)
    val colorMode: StateFlow<AppColorMode> = _colorMode.asStateFlow()

    private val _moduleColors = MutableStateFlow<Map<ColorModule, Int?>>(emptyMap())
    val moduleColors: StateFlow<Map<ColorModule, Int?>> = _moduleColors.asStateFlow()

    /** 实验性：调色板的预设色换成 Material 3 语义色。 */
    private val _m3Palette = MutableStateFlow(false)
    val m3Palette: StateFlow<Boolean> = _m3Palette.asStateFlow()

    /**
     * 图片与视频是否严格分离（默认开）。
     *
     * 开：图片只在图片之间左右翻、视频只在视频之间切，两种类型互不串门。
     * 关：查看页底部加一条「相册式」缩略图条，能把同目录所有媒体混在一起挑，
     * 点到一个视频就跳到播放器、点到一个图片就跳到看图页。
     */
    private val _mediaIsolation = MutableStateFlow(true)
    val mediaIsolation: StateFlow<Boolean> = _mediaIsolation.asStateFlow()

    /** 文件列表/压缩包列表的类型图标是否使用颜色；关闭后统一灰白色。 */
    private val _fileIconColors = MutableStateFlow(true)
    val fileIconColors: StateFlow<Boolean> = _fileIconColors.asStateFlow()

    /**
     * 实验性：统计文件夹的递归总大小。
     *
     * 代价是 DFS 遍历整个子目录树（网友算过，这是 I/O 密集的递归聚合），
     * 所以默认关闭、放在「实验性内容」里，且只在当前目录里算。
     */
    private val _folderSizes = MutableStateFlow(false)
    val folderSizes: StateFlow<Boolean> = _folderSizes.asStateFlow()

    /**
     * 终端里手指滑动多少才翻一行（1..5）。
     *
     * 1 = 最灵敏（滑一点点就翻一行），5 = 最迟钝（要滑一大段才翻一行）。
     * 默认 3，对应约「一行的高度换一行」。
     */
    private val _termScrollStep = MutableStateFlow(3)
    val termScrollStep: StateFlow<Int> = _termScrollStep.asStateFlow()

    /** 内置键盘按下是否震动。 */
    private val _keyVibration = MutableStateFlow(true)
    val keyVibration: StateFlow<Boolean> = _keyVibration.asStateFlow()

    /** 震动强度 1..3（1 最轻）。 */
    private val _keyVibrationStrength = MutableStateFlow(2)
    val keyVibrationStrength: StateFlow<Int> = _keyVibrationStrength.asStateFlow()

    /**
     * 界面显示语言（**只影响外显文字**）。
     *
     * 不改变 Android 的 Locale，所以格式化、排序、连接、文件处理全都不受影响；
     * 只是所有走 [com.cmzc.xj_file.app.core.i18n.tr] 的文字按这张表换语言。
     */
    private val _language = MutableStateFlow(AppLanguage.ZH_CN)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    /** XjFileApp.onCreate 里调用一次。 */
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _animations.value = prefs.getBoolean(KEY_ANIMATIONS, true)
        _pullToRefresh.value = prefs.getBoolean(KEY_PULL_REFRESH, false)
        _colorMode.value = AppColorMode.values().firstOrNull {
            it.key == prefs.getString(KEY_COLOR_MODE, AppColorMode.SYSTEM.key)
        } ?: AppColorMode.SYSTEM
        _moduleColors.value = ColorModule.values().associateWith { module ->
            // 用 0 当「没有设置」的哨兵：ARGB 里 alpha=0 的透明色当覆盖色没有意义
            prefs.getInt(KEY_COLOR_PREFIX + module.key, 0).takeIf { it != 0 }
        }
        _m3Palette.value = prefs.getBoolean(KEY_M3_PALETTE, false)
        _mediaIsolation.value = prefs.getBoolean(KEY_MEDIA_ISOLATION, true)
        _fileIconColors.value = prefs.getBoolean(KEY_FILE_ICON_COLORS, true)
        _folderSizes.value = prefs.getBoolean(KEY_FOLDER_SIZES, false)
        _termScrollStep.value = prefs.getInt(KEY_TERM_SCROLL_STEP, 3).coerceIn(1, 5)
        _keyVibration.value = prefs.getBoolean(KEY_KEY_VIBRATION, true)
        _keyVibrationStrength.value = prefs.getInt(KEY_KEY_VIBRATION_STRENGTH, 2).coerceIn(1, 3)
        _language.value = AppLanguage.fromKey(prefs.getString(KEY_LANGUAGE, AppLanguage.ZH_CN.key))
    }

    fun setAnimations(enabled: Boolean) {
        _animations.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_ANIMATIONS, enabled).apply()
        }
    }

    fun setPullToRefresh(enabled: Boolean) {
        _pullToRefresh.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_PULL_REFRESH, enabled).apply()
        }
    }

    fun setKeyVibration(enabled: Boolean) {
        _keyVibration.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_KEY_VIBRATION, enabled).apply()
        }
    }

    fun setKeyVibrationStrength(strength: Int) {
        val v = strength.coerceIn(1, 3)
        _keyVibrationStrength.value = v
        if (::prefs.isInitialized) {
            prefs.edit().putInt(KEY_KEY_VIBRATION_STRENGTH, v).apply()
        }
    }

    /** 改界面显示语言。只影响外显文字，不碰 Locale、不改任何内部机制。 */
    fun setLanguage(language: AppLanguage) {
        _language.value = language
        if (::prefs.isInitialized) {
            prefs.edit().putString(KEY_LANGUAGE, language.key).apply()
        }
    }

    fun setTermScrollStep(step: Int) {
        val v = step.coerceIn(1, 5)
        _termScrollStep.value = v
        if (::prefs.isInitialized) {
            prefs.edit().putInt(KEY_TERM_SCROLL_STEP, v).apply()
        }
    }

    fun setM3Palette(enabled: Boolean) {
        _m3Palette.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_M3_PALETTE, enabled).apply()
        }
    }

    fun setMediaIsolation(enabled: Boolean) {
        _mediaIsolation.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_MEDIA_ISOLATION, enabled).apply()
        }
    }

    fun setFileIconColors(enabled: Boolean) {
        _fileIconColors.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_FILE_ICON_COLORS, enabled).apply()
        }
    }

    fun setFolderSizes(enabled: Boolean) {
        _folderSizes.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean(KEY_FOLDER_SIZES, enabled).apply()
        }
    }

    fun setColorMode(mode: AppColorMode) {
        _colorMode.value = mode
        if (::prefs.isInitialized) {
            prefs.edit().putString(KEY_COLOR_MODE, mode.key).apply()
        }
    }

    /** argb = null 表示恢复「自动颜色」（背景反转色）。 */
    fun setModuleColor(module: ColorModule, argb: Int?) {
        _moduleColors.value = _moduleColors.value.toMutableMap().apply { put(module, argb) }
        if (::prefs.isInitialized) {
            prefs.edit().apply {
                if (argb == null) remove(KEY_COLOR_PREFIX + module.key)
                else putInt(KEY_COLOR_PREFIX + module.key, argb)
            }.apply()
        }
    }

    fun resetModuleColors() {
        ColorModule.values().forEach { setModuleColor(it, null) }
    }
}
