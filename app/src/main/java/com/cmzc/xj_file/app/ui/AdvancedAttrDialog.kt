package com.cmzc.xj_file.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cmzc.xj_file.app.vm.MainViewModel
import kotlinx.coroutines.launch

/**
 * 「属性 → 高级」：改所有者 / 组 / 模式 / SELinux 上下文。
 *
 * 只在 SFTP 上可用（走远端的 chown / chmod / chcon）。留空的字段表示不改。
 * 每次只改一个目标（多选时属性页本来也只显示条数）。
 */
@Composable
fun AdvancedAttrDialog(vm: MainViewModel, target: MainViewModel.AdvancedAttrTarget) {
    val scope = rememberCoroutineScope()
    var owner by remember(target.path) { mutableStateOf("") }
    var group by remember(target.path) { mutableStateOf("") }
    var mode by remember(target.path) { mutableStateOf(initialMode(target.permission)) }
    var context by remember(target.path) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) vm.closeAdvancedAttr() },
        title = { Text("高级属性") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = target.name,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = target.path,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "留空表示不修改。这些改动通过 SFTP 主机的 shell（chown / chmod / chcon）执行，" +
                        "Windows 主机没有这些命令，会返回对应错误。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text("所有者 owner") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it },
                    label = { Text("组 group") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = mode,
                    onValueChange = { mode = it },
                    label = { Text("模式 mode（如 644 / 755，也接受 rwxr-xr-x）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = context,
                    onValueChange = { context = it },
                    label = { Text("SELinux 上下文 context（如 u:object_r:httpd_sys_content_t:s0）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                message?.let { text ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = text,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (success) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    if (busy) return@TextButton
                    busy = true
                    message = null
                    scope.launch {
                        val r = vm.applyAdvancedAttributes(owner, group, mode, context)
                        busy = false
                        success = r.exitCode == 0
                        message = r.output.ifBlank {
                            if (r.exitCode == 0) "已更新" else "失败（退出码 ${r.exitCode}）"
                        }
                        if (r.exitCode == 0) {
                            // 成功就关掉，回到文件列表看新权限
                            vm.closeAdvancedAttr()
                        }
                    }
                }
            ) { Text(if (busy) "应用中…" else "应用") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { vm.closeAdvancedAttr() }) { Text("取消") }
        }
    )
}

/** 从列表里的 "-rw-rw----(660)" 抠出 "660" 预填；抠不到就留空。 */
private fun initialMode(permission: String?): String {
    val p = permission ?: return ""
    Regex("\\((\\d{3,4})\\)").find(p)?.let { return it.groupValues[1] }
    Regex("(\\d{3,4})").find(p)?.let { return it.groupValues[1] }
    return ""
}
