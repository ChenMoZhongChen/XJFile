package com.cmzc.xj_file.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 「帮助」页：使用教程 + Windows 开启 OpenSSH Server 的步骤。
 *
 * 两条约定：
 * 1. 这里写的操作必须和 App 里真实的按钮文字对得上（截图验证过再改）；
 * 2. 命令块用 SelectionContainer 包住，用户长按就能选中复制，不用照着敲。
 */
@Composable
fun HelpPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        HelpParagraph(
            "第一次用先看「快速上手」；连不上 Windows 就跳到对应的那一节。" +
                "下面灰底里的命令都可以长按选中后复制，不用手敲。"
        )

        HelpSectionDivider()

        // ================= 快速上手 =================
        HelpSectionTitle("快速上手")
        HelpBullet("左右两栏各自独立浏览。点一下某一栏，它就成了「焦点栏」，底栏的复制 / 移动 / 删除都作用在焦点栏上。")
        HelpBullet("单击：打开文件或进入文件夹。长按：弹出菜单（复制 / 移动 / 删除 / 重命名 / 压缩 / 属性 / 分享 / 打开方式）。")
        HelpBullet("多选：长按进入选择模式后逐个点选；也可以直接在条目上向左滑动选中。选择模式下底栏变成「全选 / 复制 / 删除 / 移动 / 取消选中」。")
        HelpBullet("底栏：← 后退、→ 前进、+ 新建文件或文件夹、⇄ 交换左右两栏、↑ 返回上一级。")
        HelpBullet("排序：右上角的三个点菜单 →「排列方式」，可以设字段、升降序、文件夹优先，勾选后还能对所有目录生效。")
        HelpBullet("连接管理：左上角的菜单按钮打开抽屉，点已保存的连接直接进入；长按连接可以 修改 / 重命名 / 删除；抽屉最下方是「添加连接」。")
        HelpBullet("文件夹大小：设置 → 实验性内容 →「统计文件夹大小」打开后，文件栏会显示「8.17 MiB · 389项」（项 = 里面的文件 + 子文件夹总数）。")

        HelpSectionDivider()

        // ================= OpenSSH =================
        HelpSectionTitle("连接 Windows（SFTP）")
        HelpParagraph(
            "SFTP 走的是 Windows 自带的 OpenSSH 服务器，装好一次以后就不用再动。" +
                "下面的命令都在「以管理员身份运行」的 PowerShell 里执行。"
        )

        HelpSubTitle("第 1 步 · 安装 OpenSSH 服务器")
        HelpParagraph("图形界面：设置 → 系统 → 可选功能 → 添加可选功能 → 勾选「OpenSSH 服务器」→ 安装。")
        HelpParagraph("或者一条命令安装：")
        HelpCode("Add-WindowsCapability -Online -Name OpenSSH.Server~~~~0.0.1.0")

        HelpSubTitle("第 2 步 · 启动服务并设为开机自启")
        HelpCode(
            "Start-Service sshd\n" +
                "Set-Service -Name sshd -StartupType Automatic"
        )
        HelpParagraph("看服务状态（应显示 Running）：")
        HelpCode("Get-Service sshd")

        HelpSubTitle("第 3 步 · 放行防火墙")
        HelpParagraph("安装时一般会自动建好规则；如果连接一直超时，就手动补一条：")
        HelpCode(
            "New-NetFirewallRule -DisplayName \"OpenSSH Server (sshd)\" `\n" +
                "  -Enabled True -Direction Inbound `\n" +
                "  -Protocol TCP -Action Allow -LocalPort 22"
        )

        HelpSubTitle("第 4 步 · 查主机地址和用户名")
        HelpCode("ipconfig\nwhoami")
        HelpParagraph(
            "ipconfig 里找「IPv4 地址」（例如 192.168.1.20）；whoami 输出形如 desktop-abc\\zhangsan，" +
                "App 里用户名填斜杠后面的部分就行。"
        )

        HelpSubTitle("第 5 步 · 在 App 里添加连接")
        HelpBullet("左上角的菜单按钮 →「添加连接」→ 上面选 SFTP。")
        HelpBullet("主机填第 4 步的 IP，端口 22，用户名填 whoami 得到的那一段。")
        HelpBullet("密码填 Windows 的登录密码。注意 PIN 码不行，一定要账户密码。")
        HelpBullet("Microsoft 账户登录的机器如果密码一直提示错误，直接用下面的密钥登录。")

        HelpNote(
            "手机和电脑要在同一个局域网里。公司/学校的网络常开「AP 隔离」，" +
                "那种情况下手机和电脑互相看不到，只能换路由器或开热点。"
        )

        HelpSectionDivider()

        // ================= 密钥 =================
        HelpSectionTitle("用密钥登录（比密码稳）")
        HelpParagraph("在电脑上用当前用户生成一对密钥：")
        HelpCode("ssh-keygen -t ed25519")
        HelpParagraph(
            "一路回车即可，默认生成 C:\\Users\\<用户名>\\.ssh\\id_ed25519（私钥）和 id_ed25519.pub（公钥）。"
        )

        HelpSubTitle("把公钥加到授权文件")
        HelpParagraph("普通账户：")
        HelpCode(
            "\$h = \"\$env:USERPROFILE\\.ssh\"\n" +
                "New-Item -ItemType Directory -Force -Path \$h | Out-Null\n" +
                "Add-Content -Path \"\$h\\authorized_keys\" `\n" +
                "  -Value (Get-Content \"\$h\\id_ed25519.pub\")"
        )
        HelpParagraph("管理员账户：Windows 只看下面这个文件，不加这一条密钥登录会一直 Permission denied。")
        HelpCode(
            "\$pub = \"\$env:USERPROFILE\\.ssh\\id_ed25519.pub\"\n" +
                "\$d = \"\$env:ProgramData\\ssh\"\n" +
                "\$k = \"\$d\\administrators_authorized_keys\"\n" +
                "Add-Content -Path \$k -Value (Get-Content \$pub)"
        )
        HelpParagraph("管理员那个文件权限必须收紧，否则 sshd 会拒绝读取：")
        HelpCode(
            "icacls.exe \$k /inheritance:r `\n" +
                "  /grant *S-1-5-32-544:F /grant *S-1-5-18:F"
        )
        HelpParagraph("改完重启服务：")
        HelpCode("Restart-Service sshd")

        HelpSubTitle("在 App 里用私钥")
        HelpParagraph(
            "把私钥文件放进手机（例如 /sdcard/Download/id_ed25519），编辑连接时填「私钥文件路径」，" +
                "生成时设了口令的话再填「私钥口令」。注意私钥不是公钥，别复制错了。"
        )

        HelpSectionDivider()

        // ================= SMB =================
        HelpSectionTitle("连接 Windows（SMB 共享）")
        HelpParagraph("不想装 OpenSSH 的话，用系统自带的文件共享也能传文件。")
        HelpBullet("电脑上：右键文件夹 → 属性 → 共享 → 高级共享 → 勾选「共享此文件夹」。")
        HelpBullet("确认「文件和打印机共享」已开启（设置 → 网络和 Internet → 高级共享设置）。")
        HelpBullet("或者用命令建共享（管理员 PowerShell）：")
        HelpCode(
            "New-SmbShare -Name XJShare -Path D:\\Share `\n" +
                "  -FullAccess \"\$env:USERNAME\""
        )
        HelpBullet("App 里「添加连接」选 SMB，端口 445。共享名留空的话 App 会自动列出这台机器的共享。")
        HelpBullet("密码留空表示匿名（访客）访问，可能被 Windows 的访问策略拒绝，这时改成填账户密码。")

        HelpSectionDivider()

        // ================= 终端 =================
        HelpSectionTitle("终端页")
        HelpParagraph("终端需要一条 SFTP 连接：焦点栏是 SFTP 时，右上角的三个点 →「发送命令」，选 PowerShell 或 CMD。")
        HelpBullet("每个标签一条独立会话，切标签不会断开，关掉标签才断开。")
        HelpBullet("标签栏：点标签切换；长按标签关闭；右侧 + 新建标签页，▾ 选择新标签页的类型。")
        HelpBullet("Input：调出系统输入法；B-Input：展开内置键盘，不用系统输入法也能打字。")
        HelpBullet("两排功能键：ESC / Input / B-Input / HOME / ↑ / END，下面是 SHIFT / CTRL / INSERT / ← / ↓ / →，右边的 Enter 占两行。")
        HelpBullet("选区：SHIFT + 方向键会选中文本（反色高亮）；CTRL+C / CTRL+X 复制或剪切，按 Esc 或点终端可以取消选区。")
        HelpBullet("粘贴：CTRL+V，或者 INSERT 键（剪贴板为空时 INSERT 才真的发 Insert）。")
        HelpBullet("内置键盘的退格键支持长按连发；震动强度在「设置 → 内置键盘」里调。")

        HelpSectionDivider()

        // ================= 常见问题 =================
        HelpSectionTitle("常见问题")
        HelpFaq(
            "连接一直转圈，最后超时",
            "先确认手机和电脑在同一网段；电脑上 Get-Service sshd 是不是 Running；防火墙有没有放行 22 端口；" +
                "路由器有没有开 AP 隔离。SMB 同理，看 445 端口。"
        )
        HelpFaq(
            "提示 Permission denied",
            "用户名或密码不对；用管理员账户登录时必须配 administrators_authorized_keys（见上一节）；" +
                "也可能是 Windows 只允许密码而账户没有密码。"
        )
        HelpFaq(
            "终端打字不回显或提示符位置乱",
            "远端 shell 收到窗口尺寸变化会断开回显，App 已经在连接时把尺寸定死、之后不再改。" +
                "如果还是异常，关掉这个标签页重开一条。"
        )
        HelpFaq(
            "中文显示成乱码",
            "CMD 标签会自动执行 chcp 65001 切到 UTF-8；文件名按 UTF-8 解析。" +
                "如果某台机器的输出还是乱码，试试换 PowerShell 标签。"
        )
        HelpFaq(
            "传大文件时中途断了",
            "去「设置 → 后台运行」允许忽略电池优化，再到手机管家的自启动/后台高耗电里放行本应用，" +
                "否则锁屏太久可能被系统清掉。"
        )

        Spacer(Modifier.height(28.dp))
    }
}

// ============================================================
// 下面都是这一页自用的排版小组件
// ============================================================

@Composable
private fun HelpSectionTitle(text: String) {
    Spacer(Modifier.height(18.dp))
    Text(
        text = text,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(Modifier.height(2.dp))
}

@Composable
private fun HelpSubTitle(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(Modifier.height(2.dp))
}

@Composable
private fun HelpParagraph(text: String) {
    Spacer(Modifier.height(6.dp))
    Text(
        text = text,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** 列表项：手工加圆点，避免为了一行文字引整套列表样式。 */
@Composable
private fun HelpBullet(text: String) {
    Spacer(Modifier.height(5.dp))
    Text(
        text = "· $text",
        fontSize = 13.sp,
        lineHeight = 20.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** 灰底命令块：等宽字体 + 可长按选中复制。 */
@Composable
private fun HelpCode(code: String) {
    Spacer(Modifier.height(6.dp))
    SelectionContainer {
        Text(
            text = code,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HelpNote(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(
        text = "注意：$text",
        fontSize = 12.sp,
        lineHeight = 19.sp,
        color = MaterialTheme.colorScheme.error
    )
}

@Composable
private fun HelpFaq(question: String, answer: String) {
    Spacer(Modifier.height(12.dp))
    Text(
        text = question,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(Modifier.height(2.dp))
    Text(
        text = answer,
        fontSize = 12.sp,
        lineHeight = 19.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun HelpSectionDivider() {
    HorizontalDivider(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}
