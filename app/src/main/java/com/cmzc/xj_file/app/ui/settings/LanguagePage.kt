package com.cmzc.xj_file.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cmzc.xj_file.app.core.i18n.AppLanguage
import com.cmzc.xj_file.app.core.i18n.tr
import com.cmzc.xj_file.app.core.settings.AppSettings

/**
 * 「语言」页：只改界面上显示的文字。
 *
 * 刻意**不**切换 Android 的 Locale：格式化、排序、连接、文件处理都不受影响，
 * 换语言只是换一套翻译表（见 `core/i18n/Translations.kt`）。
 */
@Composable
fun LanguagePage() {
    val current by AppSettings.language.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = tr("只影响界面文字的显示，不影响任何功能、连接或文件处理逻辑。"),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        AppLanguage.values().forEach { language ->
            val selected = current == language
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettings.setLanguage(language) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected,
                    onClick = { AppSettings.setLanguage(language) }
                )
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        // 语言名用它自己的文字写，谁都能一眼找到自己要的那个
                        text = language.displayName,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (language.key != "zh-CN") {
                        Text(
                            text = language.key,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = tr("选择后立即生效，不用重启 App。"),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(24.dp))
    }
}
