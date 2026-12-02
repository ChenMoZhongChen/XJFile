package com.cmzc.xj_file.app.core.i18n

/**
 * 界面显示语言。
 *
 * **只用于外显**：它只决定界面上显示哪种文字，不改变 Android 的 Locale，
 * 不影响格式化（时间/大小/数字）、不影响排序、不影响任何连接或文件处理逻辑。
 * 所以这里只管「中文原文 → 目标语言」的查表，没有资源文件、没有 RTL 布局翻转。
 */
enum class AppLanguage(
    /** 存进 SharedPreferences 的稳定 key，不要改。 */
    val key: String,
    /** 语言列表里显示的名字：用它自己的语言写，方便不会中文的人找得到。 */
    val displayName: String,
) {
    ZH_CN("zh-CN", "简体中文"),
    ZH_HK("zh-HK", "繁體中文（香港）"),
    ZH_TW("zh-TW", "繁體中文（台灣）"),
    JA("ja", "日本語"),
    EN("en", "English"),
    ZH_BAIHUA("zh-BH", "中文（白话）"),
    RU("ru", "Русский"),
    DE("de", "Deutsch"),
    AR("ar", "العربية"),
    FA("fa", "فارسی");

    companion object {
        fun fromKey(key: String?): AppLanguage =
            values().firstOrNull { it.key == key } ?: ZH_CN
    }
}
