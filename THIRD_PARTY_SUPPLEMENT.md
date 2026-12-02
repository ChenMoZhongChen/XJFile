# 第三方组件补充说明（漏登记 / 声明与实际不一致）

> 这是对 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和
> `app/src/main/java/com/cmzc/xj_file/app/ui/settings/OpenSourceCatalog.kt` 的**补充**，
> 不替代、不覆盖它们。
>
> 核对时间：2026-12-02。方法：`gradle :app:dependencies --configuration releaseRuntimeClasspath`
> 拉出完整依赖树 → 逐个到 APK 的 dex 里确认类真的打进去了 → 再对回现有声明与源码引用。
>
> **处理状态（2026-12-02 已全部落地并真机验证）**：
> 1. 缺的 4 组已补进 `THIRD_PARTY_NOTICES.md`、`assets/licenses/THIRD_PARTY_NOTICES.txt`、
>    `OpenSourceCatalog.kt` 三处（**只增不减**，没有删任何已有条目）；
> 2. `Accompanist` 按用户要求**保留**——「没用到」不等于「没用」，先留着；
> 3. `SLF4J` 版本不一致已修（把 API 压回 1.7.36，与唯一的 1.7.36 绑定对齐），
>    已重新打包、装机、SMB 实测正常。
> 本文保留原始核对记录，方便以后复核。
>
> **注意**：下面的版权行是按各项目 POM / jar 清单里的信息写的，正式发布前最好再对一眼
> 上游 LICENSE 原文。

---

## 一、结论速览

### 1.1 实际用了、但原声明里没有的 —— ✅ 已全部补上

| 组件 | 版本 | 许可证 | 怎么进来的 | APK 里有 | 处理 |
|---|---|---|---|---|---|
| Guava | 32.1.3-android | Apache-2.0 | `androidx.media3:media3-common:1.3.1` → `com.google.guava:guava` | 有（`com/google/common/`） | ✅ 已补 |
| Guava failureaccess | 1.0.1 | Apache-2.0 | Guava 拆出来的内部工具类 | 有（`com.google.common.util.concurrent.internal`） | ✅ 已并入 Guava 条目 |
| asn-one | 0.6.0 | Apache-2.0 | `com.hierynomus:smbj:0.13.0` → `com.hierynomus:asn-one` | 有（`com/hierynomus/asn1/`） | ✅ 已补 |
| MBassador | 1.3.0 | **MIT** | `com.hierynomus:smbj:0.13.0` → `net.engio:mbassador` | 有 | ✅ 已补 |
| Kotlin 标准库 | 2.0.21 | Apache-2.0 | Kotlin 编译器自带，随 APK 分发 | 有（`kotlin/`） | ✅ 已补（并加了纠正说明） |
| JetBrains Annotations | 23.0.0 | Apache-2.0 | `kotlin-stdlib` 的依赖 | 有（`org/jetbrains/annotations/`） | ✅ 并入 Kotlin 条目 |

> `com.google.guava:listenablefuture:1.0` 在依赖树里被替换成了
> `9999.0-empty-to-avoid-conflict-with-guava`（空包，避免和 Guava 自带的 ListenableFuture 冲突），
> **没有任何代码被打进 APK**，不需要声明。

### 1.2 声明了、但源码里暂时没用到的（**保留，不删**）

| 组件 | 版本 | 实际情况 | 决定 |
|---|---|---|---|
| Accompanist SwipeRefresh | 0.32.0 | 全工程源码 0 处引用；文件栏的下拉刷新是 `FilePanel.kt` 里自己写的 `NestedScrollConnection`，类还在 APK 里躺着 | **保留**。用户明确要求「只增不减」——现在没用不代表以后没用，声明也别删 |

### 1.3 声明本身有偏差的

| 项目 | 现状 | 问题 |
|---|---|---|
| SLF4J | 声明写「SLF4J Android 1.7.36」，只提了绑定，没提 API | 依赖树里 `org.slf4j:slf4j-api` 被抬到 **2.0.9**，而工程只带了 1.7.36 的 `slf4j-android`。2.x 用 `ServiceLoader` 找 provider，1.7 的 `StaticLoggerBinder` 不会被识别 → **SMBJ / asn-one 的日志实际不会输出**（功能不受影响，SMB 实测正常，但排障时看不到库日志）。**✅ 已修复，见 4.1** |

---

## 二、需要补的四个组件的介绍

下面每段都可以直接当「开源软件声明」详情页的说明文案用。

### 2.1 Guava

- **版本**：32.1.3-android
- **许可证**：Apache License 2.0（jar 的 `Bundle-License` 与 POM 都指向 Apache-2.0）
- **上游**：https://github.com/google/guava
- **版权**：Copyright (C) The Guava Authors
- **它是怎么进来的**：不是直接依赖，是 `androidx.media3:media3-common:1.3.1` 带进来的。
- **在 XJ File 里干什么**：ExoPlayer 内部的集合、`ListenableFuture`、缓存与并发工具。
  播放器用到的媒体源、解码器调度都间接依赖它；应用代码本身没有 `import com.google.common.*`。
- **一句话介绍（可直接用）**：
  > Google 的 Java 核心工具库，提供不可变集合、缓存、并发工具等。本项目通过 AndroidX Media3（ExoPlayer）间接使用，不直接调用。
- **`failureaccess`**：Guava 拆出来的一个小模块（`com.google.common.util.concurrent.internal`），
  版本 1.0.1，同样是 Apache-2.0，随 Guava 一起打包。

### 2.2 ASN.1（asn-one）

- **版本**：0.6.0
- **许可证**：Apache License 2.0（Maven Central 上的 POM 明确写了 The Apache License, Version 2.0）
- **上游**：https://github.com/hierynomus/asn-one
- **版权**：Copyright (c) Jeroen van Erp (hierynomus)
- **它是怎么进来的**：SMBJ 的传递依赖。
- **在 XJ File 里干什么**：SMB2/3 登录时 SPNEGO / NTLM 的 ASN.1 编解码。
  没有它 SMB 连不上，但应用代码不直接调用。
- **一句话介绍（可直接用）**：
  > 轻量 ASN.1 序列化/解析库。SMBJ 用它完成 SMB 认证阶段的 SPNEGO 协商，本项目通过 SMBJ 间接使用。

### 2.3 MBassador

- **版本**：1.3.0
- **许可证**：**MIT**（jar 清单 `Bundle-License` 和打进 jar 的 POM 都写的是 MIT license，**不是 Apache-2.0**，别写错）
- **上游**：https://github.com/bennidi/mbassador
- **版权**：Copyright (c) Benjamin Diedrichsen (bennidi)
- **它是怎么进来的**：SMBJ 的传递依赖。
- **在 XJ File 里干什么**：SMBJ 内部的事件总线（连接状态、会话变更之类的发布/订阅），保证多线程下的事件分发。
  应用代码不直接调用。
- **一句话介绍（可直接用）**：
  > 轻量级发布/订阅事件总线。SMBJ 用它分发内部事件，本项目通过 SMBJ 间接使用（MIT 许可）。

### 2.4 Kotlin 标准库 / JetBrains Annotations

- **版本**：kotlin-stdlib 2.0.21、org.jetbrains:annotations 23.0.0
- **许可证**：Apache License 2.0
- **上游**：https://kotlinlang.org/ 、https://github.com/JetBrains/java-annotations
- **版权**：Copyright 2010-2024 JetBrains s.r.o.
- **它是什么**：Kotlin 运行时标准库，**确实随 APK 分发**（`kotlin.*` 类在 dex 里），
  另外 `org.jetbrains:annotations` 提供 `@NotNull` / `@Nullable` 之类的注解。
- **要改的那句话**：现在 `THIRD_PARTY_NOTICES.md` 的「构建工具」一节写的是

  > Kotlin、Gradle、Android Gradle Plugin 使用 Apache-2.0，仅用于构建，不随 APK 运行时分发。

  建议改成：

  > Gradle 与 Android Gradle Plugin 仅用于构建，不随 APK 分发；
  > **Kotlin 标准库（kotlin-stdlib 2.0.21）与 JetBrains Annotations 23.0.0 随 APK 运行时分发**，均为 Apache-2.0。

---

## 三、怎么补（三步，都不用动现有正文的其它部分）

### 3.1 `THIRD_PARTY_NOTICES.md` 的「运行时组件」表格：追加 4 行

放在 `| SLF4J | MIT | ... |` 之后即可：

```markdown
| Guava | Apache-2.0 | Copyright (C) The Guava Authors |
| ASN.1 (asn-one) | Apache-2.0 | Copyright (c) Jeroen van Erp |
| MBassador | **MIT** | Copyright (c) Benjamin Diedrichsen |
| Kotlin 标准库 / JetBrains Annotations | Apache-2.0 | Copyright 2010-2024 JetBrains s.r.o. |
```

同时把「构建工具」那段按 2.4 的建议拆一下（Kotlin 标准库是运行时）。

### 3.2 `assets/licenses/THIRD_PARTY_NOTICES.txt`：追加 4 段

放在 `SLF4J` 那段之后、`构建工具` 之前：

```text
Guava
Copyright (C) The Guava Authors
License: Apache License 2.0
Used indirectly through AndroidX Media3 (ExoPlayer); also includes the
failureaccess 1.0.1 module.

ASN.1 (asn-one)
Copyright (c) Jeroen van Erp
License: Apache License 2.0
Used indirectly through SMBJ for SPNEGO/NTLM ASN.1 encoding.

MBassador
Copyright (c) Benjamin Diedrichsen
License: MIT License
Used indirectly through SMBJ as its internal event bus.

Kotlin Standard Library / JetBrains Annotations
Copyright 2010-2024 JetBrains s.r.o.
License: Apache License 2.0
Bundled at runtime (kotlin-stdlib 2.0.21, org.jetbrains:annotations 23.0.0).
```

### 3.3 `OpenSourceCatalog.kt`：`runtime` 列表末尾追加 4 个条目

许可证文本直接复用已有的 `apache-2.0.txt` 和 `mit.txt`，**不需要新增 assets 文件**：

```kotlin
        OpenSourceItem(
            id = "guava",
            name = "Guava",
            version = "32.1.3-android",
            licenseLabel = "Apache License 2.0",
            licenseAsset = "apache-2.0.txt",
            description = "Google 的 Java 核心工具库。本项目通过 AndroidX Media3（ExoPlayer）间接使用。",
            url = "https://github.com/google/guava",
            copyright = "Copyright (C) The Guava Authors",
        ),
        OpenSourceItem(
            id = "asn-one",
            name = "ASN.1（asn-one）",
            version = "0.6.0",
            licenseLabel = "Apache License 2.0",
            licenseAsset = "apache-2.0.txt",
            description = "轻量 ASN.1 编解码库；SMBJ 用它完成 SMB 认证的 SPNEGO 协商。",
            url = "https://github.com/hierynomus/asn-one",
            copyright = "Copyright (c) Jeroen van Erp",
        ),
        OpenSourceItem(
            id = "mbassador",
            name = "MBassador",
            version = "1.3.0",
            licenseLabel = "MIT License",
            licenseAsset = "mit.txt",
            description = "轻量发布/订阅事件总线；SMBJ 内部用它分发事件。",
            url = "https://github.com/bennidi/mbassador",
            copyright = "Copyright (c) Benjamin Diedrichsen",
        ),
        OpenSourceItem(
            id = "kotlin-stdlib",
            name = "Kotlin 标准库 / JetBrains Annotations",
            version = "2.0.21 / 23.0.0",
            licenseLabel = "Apache License 2.0",
            licenseAsset = "apache-2.0.txt",
            description = "Kotlin 运行时标准库与空安全注解，随 APK 分发。",
            url = "https://kotlinlang.org/",
            copyright = "Copyright 2010-2024 JetBrains s.r.o.",
        ),
```

> 加完记得：`OpenSourceCatalog` 的条目数、README/DEVELOPMENT 里如果列了清单也要同步；
> 版本号本身（`6.2.0.181250281`）不用动。

---

## 四、另外两处的处理结果

### 4.1 SLF4J 版本对不上 —— ✅ 已修复

- 原状：`slf4j-api` 被 jcifs-ng / smbj 抬到 **2.0.9**，工程却只带了 1.7.36 的
  `org.slf4j:slf4j-android` 绑定。SLF4J 2.x 走 `ServiceLoader` 找
  `SLF4JServiceProvider`，1.7 的 `StaticLoggerBinder` 不会被识别
  （修复前 APK 里两个类同时存在）→ 运行期是 NOP logger，SMBJ/jcifs-ng 的日志全部丢弃。
- 修法（**保持 1.7 这一条线**，改动最小）：在 `app/build.gradle.kts` 的
  `configurations.all { resolutionStrategy { ... } }` 里加了

  ```kotlin
  force("org.slf4j:slf4j-api:1.7.36")
  ```

- **为什么压回 1.7 是安全的**（不是拍脑袋）：把 `jcifs-ng-2.1.10.jar`、
  `smbj-0.13.0.jar`、`asn-one-0.6.0.jar` 解开逐个 `.class` 搜过，三个库都只引用
  `org/slf4j/LoggerFactory`、`org/slf4j/Logger`，**没有任何 `org/slf4j/spi` 或
  `org/slf4j/event`（2.x 专属）引用**。
- 验证：重新打包后依赖树里 `slf4j-api` 全部解析成 `1.7.36`
  （`2.0.9 -> 1.7.36`、`1.7.13 -> 1.7.36`）；拆 APK 检查
  `org/slf4j/spi/SLF4JServiceProvider` **已不在**、`org/slf4j/impl/StaticLoggerBinder` **在**；
  装机后 SMB 匿名连接照常列出 `PCL2 / 局域网盘(归档) / 局域网盘-快传(定期归档)`。

### 4.2 Accompanist SwipeRefresh —— 保留（按用户要求「只增不减」）

- 现状：源码里 0 引用，下拉刷新是 `FilePanel.kt` 自己实现的 `NestedScrollConnection`；
  类仍然打进 APK。
- 处理决定：**不删依赖、不删声明**。现在没用不等于以后没用，留着；
  已在 1.2 记录为「声明了但源码暂时未用到」，避免以后误判成漏登记。
- `jcifs-ng` 更不能删：它确实在用（`SmbShareEnumerator.kt` 用 `jcifs.smb.SmbFile`
  枚举共享，smbj 本身没有列共享的能力）。它是唯一的 LGPL 组件，删掉能免掉 LGPL 义务，
  但会丢「自动列出共享」，需要另做决定。

---

## 五、以后怎么复核

```bat
:: 1. 拉依赖树（保存下来看）
gradlew.bat --no-watch-fs --console=plain :app:dependencies --configuration releaseRuntimeClasspath

:: 2. 确认某个类真的进了 APK（把 dex 从 apk 里解出来再搜）
findstr /M /C:"com/google/common/collect" classes*.dex
findstr /M /C:"net/engio/mbassador"      classes*.dex
findstr /M /C:"com/hierynomus/asn1"      classes*.dex

:: 3. 看某个组件是谁带进来的（依赖树里从目标行往上找缩进更浅的 "---" 那一行）
```

本机 Gradle 缓存在 `K:\XjFile\.gradle-home\caches\modules-2\files-2.1\`，
找 jar / POM 时去那里翻；jar 里的 `META-INF/MANIFEST.MF` 和
`META-INF/maven/**/pom.xml` 是最可靠的一手许可证信息。

---

## 六、一句话总结

- **已补进声明**：Guava（含 failureaccess）、asn-one、MBassador（MIT）、
  Kotlin 标准库 + JetBrains Annotations 这四组，三处文档都同步了（只增不减）。
- **已修**：SLF4J API 与绑定版本对齐到 1.7.36（真正的违规项），已重新打包并装机验证。
- **保留不动**：Accompanist（声明了、源码暂未用，但按「只增不减」留着），
  jcifs-ng（LGPL，确实在用，别动）。
- **版本号没动**：`6.2.0.181250281` / `181250281`。
