# 声阅听书 · listen-to-the-book

> 把本地电子书变成可以听、可以读、可以批注的安静书房。

一款轻量化的 Android **听书与读书**应用：导入本地 EPUB / PDF / Word / TXT / Markdown 电子书，自动分章解析，用系统 TTS 语音朗读，并提供纸墨质感阅读、书签标注、笔记与 Google 账号云端同步。

## 界面预览

<img width="2394" height="1286" alt="listen-to-the-book-screenshots" src="https://github.com/user-attachments/assets/f0bcd52a-3504-4d8a-b0ed-8b031cb405e5" />


## 功能特性

| 模块 | 能力 |
|---|---|
| 我的书架 | 顶部「当前选中」书籍卡片，提供 **朗读 / 阅读** 双入口；封面网格展示阅读进度（如 `43%`、`59%`、`已读`），支持搜索、导入电子书、体验内置典籍、删除书籍 |
| 电子书导入 | 系统文件选择器导入 **EPUB / PDF / DOCX / DOC / TXT / MD**，按文件头魔数自动识别格式；提取 EPUB 封面与 NCX/NAV 目录，自动识别章节标题，超长单章自动分节；UTF-8 / UTF-16 / GB18030 智能解码；SHA-256 文件哈希去重 |
| 内置典籍 | 一键加入《道德经（精选诵读本）》《人间词话（经典诵读本）》两部公版精选，免导入即可体验朗读 |
| 语音朗读 | 基于 Android `TextToSpeech`，中文优先、英文内容自动切换 `en-US`；0.5x–2.5x 语速（预设 0.8/1.0/1.25/1.5/2.0x）；长段落按句读智能切片（≤340 字）逐段朗读；上一章 / 下一章、上一段 / 下一段、定时停止（15 / 30 / 60 分钟） |
| 悬浮唱盘 | 阅读页与书架页的 `FloatingVinylOrb`：单击暂停/继续，双击贴边收纳，长按返回当前朗读位置；带进度环与倍速标识 |
| 沉浸阅读 | 三种纸张背景（纸墨白 / 羊皮纸 / 夜间深墨）、跟随系统 / 日间 / 夜间外观；字号 14–28sp、行距 1.3–2.2；自动滚动 / 自动翻页（6–60 秒）与滚动速度调节 |
| 书签与笔记 | 段落级高亮批注（琥珀黄 / 翡翠绿 / 晴空蓝 / 珊瑚粉 4 色），支持「从此处朗读」、添加书签、写想法；章节 / 书签 / 笔记三合一浮层，点击可跳回原文 |
| 笔记本 | 按书籍归档笔记与书签，显示「N 条笔记 · N 个书签」；支持 **个人笔记**（独立随笔）、全文搜索书籍/摘录/笔记，点击条目跳回原位置或直接朗读 |
| 账号与同步 | Google 登录（Credential Manager + Google ID）；Cloud Firestore 实时同步书架元数据、阅读进度（章/段/百分比）、书签与笔记；未登录可以访客身份完整本地使用 |
| 偏好设置 | 外观模式、阅读纸张、阅读方式、默认语速；清理本地缓存、清空全部数据（二次确认）；账号登录/退出与版本信息 |

## 技术栈

- **语言与构建**：Kotlin 2.4.21、Android Gradle Plugin 9.1.1、Gradle Version Catalog（`gradle/libs.versions.toml`）、Java 11 编译目标、KSP
- **UI**：Jetpack Compose（Compose BOM 2024.09.00）、Material 3、NavigationRail / NavigationBar 自适应导航（≥720dp 切侧栏）、Edge-to-Edge、纸张纹理背景、弹性点击动效
- **架构**：MVVM + 单向数据流
  - `MainActivity.kt`：三 Tab 导航、主题与账号状态监听、ViewModel 工厂装配
  - `viewmodel/LibraryViewModel.kt`：书架/书签/笔记/偏好/朗读状态聚合，800ms 防抖进度同步
  - `data/local/`：`ReaderDatabase`（Room 2.7）本地书籍、章节、书签、笔记持久化；`LocalLibraryManager` 文件解析与封面保存；`PreferencesRepository`（DataStore Preferences）阅读偏好
  - `data/parser/`：`EbookParser`（五格式解析 + 章节切分 + 编码探测）、`BundledClassics`（内置典籍）
  - `data/remote/CloudLibraryRepository.kt`：Firestore 实时监听与写入、批量删除、错误分类处理
  - `audio/TtsPlaybackController.kt`：TTS 引擎封装、朗读队列、进度回调、睡眠定时器、单实例控制器抢占
- **依赖**：Firebase Auth + Cloud Firestore（BOM 35.1.0）、AndroidX Credentials + Google ID、Coil 2.7（封面加载）、PDFBox Android 2.0.27.0（PDF 文本提取）、Kotlin Coroutines、Secrets Gradle Plugin、Google Services Plugin
- **版本信息**：`applicationId = com.aistudio.audioreader.vkmqzp`，`minSdk 24` / `targetSdk 36` / `compileSdk 36`，`versionName 1.0`（`versionCode 1`）
- **权限**：`INTERNET`、`ACCESS_NETWORK_STATE`，以及 `android.intent.action.TTS_SERVICE` 查询声明

## 数据模型与安全规则

Firestore 数据按用户隔离在三个私有子集合（`firebase-blueprint.json` 定义结构）：

| 路径 | 实体 | 主要内容 |
|---|---|---|
| `/users/{userId}/books/{bookId}` | `BookSync` | 标题、作者、格式（`EPUB/TXT/MD/PDF/WORD`）、总章数、当前章/段、进度百分比、当前章节名、封面标记、SHA-256 `fileHash`、服务端时间戳 |
| `/users/{userId}/bookmarks/{bookmarkId}` | `Bookmark` | 所属书籍、章节与段落索引、摘录（≤300 字） |
| `/users/{userId}/notes/{noteId}` | `HighlightNote` | 高亮原文（1–2000 字）、批注（≤2000 字）、颜色枚举（`AMBER/SAGE/SKY/ROSE`） |

`firestore.rules` 采用**默认拒绝 + 所有者放行**：仅登录用户可读写自己的数据，严格校验字段白名单、文档 ID 格式、枚举值、字符串长度、数值范围与时间戳不晚于当前时间；禁止篡改 `userId`、`createdAt`、`fileHash`、`format`，更新操作限定为「同步进度」「刷新书目」「编辑摘录/批注」等受控动作。`firestore.test.js` 基于 `@firebase/rules-unit-testing` 覆盖未登录拒绝、跨用户越权、伪造字段、非法颜色枚举、未来时间戳等场景。

## 构建与部署

前置条件：JDK 17+、Android SDK 36、Android Studio 或命令行 Gradle；如需云同步，准备一个 Firebase 项目并开启 **Authentication（Google 登录）** 与 **Cloud Firestore**。

```bash
# 1. 将 Firebase 控制台下载的 google-services.json 放到 app/ 目录（已被 .gitignore 忽略）
# 2. 按需在 .env 中配置密钥（默认使用 .env.example）
./gradlew assembleDebug          # 构建 Debug APK
./gradlew installDebug           # 安装到已连接设备
./gradlew test                   # 本地单元测试
./gradlew connectedAndroidTest   # 设备/模拟器测试
```

**Firestore 规则测试**：`firebase.json` 将模拟器端口设为 `8085`，启动 Firestore 模拟器后执行 `node --test firestore.test.js`。

**发布签名**：`app/build.gradle.kts` 中 release 使用 `my-upload-key.jks`（可通过环境变量 `KEYSTORE_PATH`、`STORE_PASSWORD`、`KEY_PASSWORD` 覆盖，keyAlias 为 `upload`），debug 使用 `debug.keystore`。

**迁移到自有 Firebase 项目**：将 `app/src/main/res/values/firebase_applet_config.xml` 中的 `firestore_database_id` 和 `firebase.json` 中的 `database` 替换为自己的数据库 ID，并放入对应的 `google-services.json`；上架前建议修改 `applicationId`。

## 费用与授权

- **应用本身**：仓库内无内购、广告、订阅或计费代码，也未附带 `LICENSE` 文件；作为个人/学习项目可自由构建使用，若要开源分发请先补充许可证。
- **云端费用**：Firebase Auth 与 Cloud Firestore 提供免费额度，个人轻量使用通常可零成本运行；超出免费配额后按 Google 官方用量计费。未登录时纯本地使用不产生云端费用。
- **朗读与解析**：TTS 使用设备系统引擎，EPUB / PDF / Word 解析全部在本地完成，无第三方语音或解析服务费用。

## 注意事项

- **云端只同步元数据与进度**：为保护版权与节省流量，电子书正文文件不会上传到云端；换设备登录后仍需在本地重新导入原文件，应用通过 `fileHash` 匹配已有进度与笔记。
- **加密或扫描版 PDF 不支持**：PDFBox 无法读取加密 PDF，纯图片扫描版没有可提取文本；此类文件建议先 OCR 或另存为文本型 PDF / EPUB。
- **TTS 依赖系统语音包**：若设备未安装中文 TTS 引擎，朗读会提示错误；可在系统「文字转语音输出」设置中安装或切换语音包。
- `.env.example` 中的 `GEMINI_API_KEY` 是模板占位且已注释，`metadata.json` 声明的 `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` 属 AI Studio 模板信息；当前代码**未接入** Gemini API，`firebase-ai` 依赖也未启用。
- 「清空全部数据」会同时删除本地书籍、进度、书签、笔记以及（登录状态下的）云端对应数据，操作不可撤销。

## 目录结构

```text
.
├── app/
│   ├── build.gradle.kts                 # 应用配置 / 签名 / 依赖
│   └── src/main/
│       ├── AndroidManifest.xml          # 权限与 Activity
│       ├── java/com/example/
│       │   ├── MainActivity.kt          # 三 Tab 导航、主题、账号监听与装配
│       │   ├── audio/                   # TtsPlaybackController（朗读引擎与定时停止）
│       │   ├── auth/                    # Google 登录 / 退出
│       │   ├── data/
│       │   │   ├── local/               # Room 数据库、本地书架管理、DataStore 偏好
│       │   │   ├── parser/              # 五格式电子书解析与内置典籍
│       │   │   └── remote/              # Firestore 云端仓库
│       │   ├── model/                   # 书籍、书签、笔记、偏好等模型
│       │   ├── ui/
│       │   │   ├── components/          # 悬浮唱盘、纸张纹理背景等
│       │   │   ├── icons/               # 应用图标
│       │   │   ├── screens/             # 书架 / 笔记本 / 阅读器 / 设置 / 各类弹层
│       │   │   └── theme/               # Material 3 主题与配色
│       │   └── viewmodel/               # LibraryViewModel
│       └── res/values/
│           ├── strings.xml              # 中文界面文案
│           └── firebase_applet_config.xml  # Firestore 数据库 ID
├── firebase-blueprint.json              # 云端数据结构定义
├── firestore.rules / firestore.test.js  # 安全规则与单元测试
├── firebase.json                        # 规则与模拟器配置
├── build.gradle.kts / settings.gradle.kts
└── gradle/libs.versions.toml            # 依赖版本目录
```
