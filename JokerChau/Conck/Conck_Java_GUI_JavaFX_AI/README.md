# Conck - JavaFX 通讯录应用

这是一个基于 JavaFX 纯代码构建的桌面通讯录应用，数据通过本地 JSON 文件进行持久化，支持 JSON / vCard 导入导出，并支持通过插件扩展导入导出格式。项目使用 Maven 进行依赖与构建管理。

## ✨ 功能特性
- **纯 Java 构建 UI**：不使用 FXML，界面完全由 Java 代码声明式编写。
- **联系人管理**：支持添加、修改、删除联系人；右键联系人可呼出“修改 / 添加到 / 删除”菜单，双击联系人可打开编辑窗口。
- **联系人信息**：姓名、性别、多值电话号码/地址/邮箱、标签。
- **实时搜索**：输入框内容改变时，自动过滤表格数据，匹配姓名、性别、电话、地址、邮箱和标签。
- **排序功能**：支持按姓名（A-Z）或电话号码进行排序。
- **本地持久化**：所有数据自动保存至本地的 `contacts.json` 文件中。
- **A-Z 侧边栏**：鼠标靠近窗口左边缘时滑出联系人索引；中文按拼音分组排序。
- **JSON / vCard 交换**：导出下拉栏支持 JSON、vCard (.vcf)；导入支持 `.json` 与 `.vcf`。
- **配色设置**：设置弹窗支持浅色、深色、跟随系统、自定义配色，自定义可逐项调整界面颜色。
- **导入导出格式插件**：从 `plugins` 目录加载实现了 `ContactFormat` 的外部 jar。
- **右键动作插件钩子**：外部 jar 可实现 `ContactAction`，在联系人右键菜单中增加动作项（目前只预留接口与加载机制）。
- **主题与 UI 插件**：`ThemePlugin` 可贡献主题配色与额外 CSS（UI 效果）；任意插件可实现 `ConfigurablePlugin` 在设置页提供自己的设置界面。
- **FreeStyle 插件**：示例主题与 UI 插件，提供六种预设、背景图片与透明度、流星/飘雪/绵雨动态效果，以及毛玻璃/液体玻璃控件样式（`plugins/freestyle.jar`，源码在 `freestyle-plugin/`）。
- **本地 Agent 接口**：启动后监听 `127.0.0.1` 的 HTTP JSON 服务，支持查询/添加/修改/加标签/删除联系人；每次请求会先弹出“提示”同意窗口。说明见 [`AGENT_API.md`](AGENT_API.md)。
- **Agent接入 独立插件**：`plugins/agent-access.jar`（源码 `agent-plugin/`）提供“Agent接入”设置页；填入 DeepSeek API Key、自动识别并选择模型后，主界面“刷新”右侧会出现“Agent”聊天窗口。它与 FreeStyle 主题插件相互独立。

## 🛠️ 技术栈
- **JDK**：25
- **UI 框架**：JavaFX 21.0.2 (javafx-controls)
- **JSON 处理**：Gson 2.11.0
- **中文拼音排序**：pinyin4j 2.5.1
- **构建工具**：Maven

## 📂 项目结构
```text
jonck/
├── pom.xml                               # Maven 项目配置
└── src/
    └── main/
        ├── java/
        │   ├── module-info.java          # Java 模块化配置
        │   └── com/main/
        │       ├── App.java              # JavaFX 主入口与 UI 逻辑
        │       ├── Launcher.java         # 仅用于打包 JAR 时的启动类
        │       ├── agent/
        │       │   ├── AgentHost.java               # Agent 操作回调接口
        │       │   └── AgentServer.java             # 本地 HTTP 服务与确认/执行调度
        │       ├── api/
        │       │   ├── ContactFormat.java          # 导入导出格式插件接口
        │       │   ├── ContactAction.java          # 右键动作插件接口
        │       │   ├── ThemePlugin.java            # 主题与 UI 插件接口
        │       │   ├── ThemeVariant.java           # 主题变体（颜色 + 额外 CSS）
        │       │   ├── ConfigurablePlugin.java     # 插件设置界面接口
        │       │   ├── SettingsSectionProvider.java # 设置页贡献钩子
        │       │   ├── MainAction.java             # 主界面按钮钩子
        │       │   └── UiExtensionPlugin.java      # 独立界面扩展插件
        │       ├── format/
        │       │   ├── JsonContactFormat.java      # 内置 JSON 格式插件
        │       │   └── VCardContactFormat.java     # 内置 vCard 格式插件
        │       ├── model/
        │       │   └── Contact.java      # 联系人数据模型 (Record)
        │       ├── plugin/
        │       │   └── PluginManager.java          # 插件发现与加载
        │       ├── repository/
        │       │   ├── ContactRepository.java      # 数据仓储接口
        │       │   └── FileContactRepository.java  # JSON 文件读写实现
        │       ├── service/
        │       │   └── ContactService.java         # 核心业务逻辑
        │       ├── theme/
        │       │   └── Theme.java                  # 主题配色与动态样式生成
        │       └── util/
        │           └── PinyinSort.java             # 拼音分组与排序
        └── resources/
            └── style.css                 # JavaFX CSS 样式表
plugin-example/                            # CSV 格式插件示例源码
freestyle-plugin/                          # FreeStyle 主题/UI 插件源码
agent-plugin/                              # 独立 Agent接入 插件源码
plugins/README.md                          # 插件开发与放置说明
```

## 🚀 如何运行

在 IDE 左侧的 **Maven** 面板中，展开 `jonck` -> `Plugins` -> `javafx`，双击 **`javafx:run`** 即可启动程序；也可以直接运行 `com.main.Launcher`。

## 🔌 导入导出格式插件

Conck 启动时会扫描运行目录下的 `plugins` 文件夹，用 `ServiceLoader` 加载实现了
`com.main.api.ContactFormat` 的外部 jar。内置的 JSON 和 vCard 也是按这个接口实现的。

- 普通运行 / IDEA：把插件 jar 放到项目根目录的 `plugins/`；
- 打包后的 exe：放到 `Conck.exe` 同级的 `plugins/`（即 `dist\Conck\plugins\`）；
- 也可用 JVM 参数 `-Dconck.plugins.dir=目录` 指定插件目录。

插件 jar 需要在 `META-INF/services/com.main.api.ContactFormat` 中写明实现类全名。
右键动作插件则在 `META-INF/services/com.main.api.ContactAction` 中注册，实现
`ContactAction` 后会在右键菜单的“添加到”和“删除”之间出现。
完整接口、构建方式和一个可编译的 CSV 示例见：

- `plugins/README.md`
- `plugin-example/README.md`

## 📦 打包成 Windows exe

项目已配置 `maven-shade-plugin`，会把 JavaFX、Gson、pinyin4j 等依赖一起打进一个 fat jar（入口为 `com.main.Launcher`）。

### 1. 构建 fat jar

在 IDEA 的 Maven 面板中依次运行 **clean**、**package**，或使用命令行：

```bash
mvn clean package
```

生成：

```text
target/jonck-1.0-SNAPSHOT.jar
```

### 2. 准备 jpackage 输入目录

只需要把 fat jar 放进一个干净目录（以 PowerShell 为例，`$dir` 改成你的项目目录）：

```powershell
$dir = "D:\ ProgramPieces\github\JM\JokerChau\Conck\Conck_Java_GUI_JavaFX_AI"
$stage = "$dir\target\jpackage-input"
New-Item -ItemType Directory -Force $stage | Out-Null
Copy-Item "$dir\target\jonck-1.0-SNAPSHOT.jar" "$stage\Conck.jar" -Force
```

### 3. 使用 JDK 的 jpackage 生成 exe

需要 JDK 25（`jpackage.exe` 在 JDK 的 `bin` 目录下；下面的路径按本机 JDK 安装位置修改）：

```powershell
& "E:\ProEnvironments\JavaEn\Java25\bin\jpackage.exe" `
  --type app-image `
  --name Conck `
  --input "$dir\target\jpackage-input" `
  --main-jar "Conck.jar" `
  --main-class "com.main.Launcher" `
  --dest "$dir\dist" `
  --java-options "--enable-native-access=ALL-UNNAMED"
```

生成目录：

```text
dist\
└── Conck\
    ├── Conck.exe
    ├── app\        # Conck.jar
    └── runtime\    # 精简 Java 运行时
```

说明：

- `dist\Conck` 是自带的 app-image，不需要目标电脑另装 Java；双击 `Conck.exe` 即可启动；
- **分发时必须复制整个 `dist\Conck` 文件夹**，不能只拿 `Conck.exe`；
- 测试时生成的 `dist\Conck` 约 129 MB；
- `target/` 和 `dist/` 已加入 `.gitignore`，构建产物不需要提交到 GitHub。

## 🎨 样式说明
在 `App.java` 中通过 `scene.getStylesheets().add(...)` 引入了 `style.css`（如果存在）。你可以通过修改 CSS 文件来调整按钮颜色、表格圆角等界面效果，而无需改动 Java 代码。
