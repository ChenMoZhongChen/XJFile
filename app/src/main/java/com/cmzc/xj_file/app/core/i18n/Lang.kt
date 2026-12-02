package com.cmzc.xj_file.app.core.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cmzc.xj_file.app.core.settings.AppSettings

/**
 * 界面文字翻译。
 *
 * 用法：把要显示的**中文原文**传给 [tr]，它按当前语言查表；查不到就原样返回中文。
 * 这样没翻译到的界面不会空白，也不会出现 key 或占位符。
 *
 * ⚠️ 只用于外显：不要用它处理文件名、路径、错误码、协议字段这类要参与逻辑的字符串。
 */
object Lang {

    /** 非 Composable 场景（比如拼一段日志）用这个。 */
    fun tr(language: AppLanguage, source: String): String =
        if (language == AppLanguage.ZH_CN) source
        else TRANSLATIONS[language]?.get(source) ?: source

    /** 当前语言的纯函数查询，读一次状态，不订阅。 */
    fun now(source: String): String = tr(AppSettings.language.value, source)
}

/**
 * Composable 版：订阅语言状态，选语言后整页立刻重组。
 *
 * 注意：它是一个**返回 String 的普通 @Composable**，不能当普通函数在非 Composable 里调用。
 */
@Composable
fun tr(source: String): String {
    val language by AppSettings.language.collectAsStateWithLifecycle()
    return Lang.tr(language, source)
}
