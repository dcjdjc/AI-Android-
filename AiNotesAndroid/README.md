# AI 笔记 (Android 原生)

基于 **Kotlin + Jetpack Compose + Material 3 + Room** 从零构建的 Android 原生笔记应用。

## 核心特性

- **无篇幅与数量限制**：使用本地 Room (SQLite `TEXT`) 存储，支持创建无限条笔记，单条笔记正文无字数或行数上限。
- **笔记管理**：支持新建、编辑、置顶、分类标签、全文搜索与删除。
- **AI 笔记助手**：
  - **识别手写笔记**：支持拍照或从相册选择手写笔记图片，调用支持视觉识别的大模型自动转录为结构化文字，并可一键替换、追加或存为新笔记。
  - **基于笔记问答**：自动检索相关笔记作为上下文，严格基于笔记内容回答问题并标注来源。
  - **提取要点**：在编辑单篇笔记或全局助手中一键提炼核心结论、关键要点与待办事项。
  - **AI 整理**：将零散或超长笔记自动排版为结构化 Markdown 文档，支持预览后替换正文、追加到末尾或存为新笔记。
- **灵活的模型配置**：支持 OpenAI、DeepSeek、通义千问等任意 OpenAI 兼容格式接口。

## 运行方式

### 方式一：GitHub Actions 云端自动打包 APK（无需本地安装 Android Studio）
1. 将本目录 `C:\Users\cyx11\.gemini\antigravity\scratch\AiNotesAndroid` 上传到你的 GitHub 仓库（分支为 `main` 或 `master`）。
2. 打开 GitHub 仓库顶部的 **Actions** 标签页，等待 `Build Android Debug APK` 运行完成（也可手动点击 **Run workflow** 触发）。
3. 进入该次构建记录底部的 **Artifacts**，下载 `AiNotes-debug-apk` 并解压，即可得到 `app-debug.apk`，传到安卓手机安装即可。

### 方式二：本地 Android Studio 运行
1. 使用 **Android Studio** 打开本目录 `C:\Users\cyx11\.gemini\antigravity\scratch\AiNotesAndroid`。
2. 等待 Gradle Sync 完成（需要 Android SDK API 35 与 JDK 17+）。
3. 连接真机或启动模拟器，点击 **Run** 即可安装运行。

### AI 助手配置
在应用右上角 **设置** 中填入 API Base URL、API Key 与模型名称即可启用 AI 助手。
