# Conck - JavaFX 通讯录应用

这是一个基于 JavaFX 纯代码构建的桌面通讯录应用，数据通过本地 JSON 文件进行持久化，支持 JSON / vCard 导入导出。项目使用 Maven 进行依赖与构建管理。

## ✨ 功能特性
- **纯 Java 构建 UI**：不使用 FXML，界面完全由 Java 代码声明式编写。
- **联系人管理**：支持添加、修改、删除联系人；右键联系人可呼出“修改 / 删除”菜单，双击联系人可打开编辑窗口。
- **联系人信息**：姓名、性别、多值电话号码/地址/邮箱、标签。
- **实时搜索**：输入框内容改变时，自动过滤表格数据，匹配姓名、性别、电话、地址、邮箱和标签。
- **排序功能**：支持按姓名（A-Z）或电话号码进行排序。
- **本地持久化**：所有数据自动保存至本地的 `contacts.json` 文件中。
- **A-Z 侧边栏**：鼠标靠近窗口左边缘时滑出联系人索引；中文按拼音分组排序。
- **JSON / vCard 交换**：导出下拉栏支持 JSON、vCard (.vcf)；导入支持 `.json` 与 `.vcf`。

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
        │       ├── model/
        │       │   └── Contact.java      # 联系人数据模型 (Record)
        │       ├── repository/
        │       │   ├── ContactRepository.java      # 数据仓储接口
        │       │   └── FileContactRepository.java  # JSON 文件读写实现
        │       ├── service/
        │       │   └── ContactService.java         # 核心业务逻辑
        │       └── util/
        │           └── PinyinSort.java             # 拼音分组与排序
        └── resources/
            └── style.css                 # JavaFX CSS 样式表
```

## 🚀 如何运行

在 IDE 左侧的 **Maven** 面板中，展开 `jonck` -> `Plugins` -> `javafx`，双击 **`javafx:run`** 即可启动程序；也可以直接运行 `com.main.Launcher`。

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
