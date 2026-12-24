# Conck 导入/导出格式插件

Conck 会在运行时扫描 `plugins` 目录里的 `.jar` 文件，用 Java `ServiceLoader` 自动发现实现了
`com.main.api.ContactFormat` 的格式。内置的 JSON 和 vCard 也是按这套接口实现的。

## 放置位置

- 在 IDEA / Maven 里运行：项目根目录下的 `plugins/*.jar`；
- 打包后的 `Conck.exe`：把它放在 `Conck.exe` 同级的 `plugins` 文件夹，即 `dist\Conck\plugins\*.jar`；
- 也可以用 JVM 参数指定：`-Dconck.plugins.dir=某个目录`。

没有 `plugins` 目录时程序会正常启动，只是没有外部插件。

## 插件接口

源码在 `src/main/java/com/main/api/ContactFormat.java`，插件只需实现这个接口：

```java
public interface ContactFormat {
    String id();                       // 唯一 id，例如 "csv"
    String displayName();              // 导出下拉栏 / 文件选择器里的名字
    List<String> extensions();         // 不带点的扩展名，例如 ["csv"]

    byte[] exportContacts(List<Contact> contacts) throws Exception;
    List<Contact> importContacts(byte[] content) throws Exception;

    default boolean supportsImport() { return true; }
    default boolean supportsExport() { return true; }
}
```

`Contact` 在 `com.main.model.Contact`，是一个包含
`name / gender / numbers / addresses / emails / tags` 的 record。

## 打包插件

1. 你的格式类必须有一个公共无参构造器，并实现 `com.main.api.ContactFormat`；
2. 在 jar 里加入服务声明文件：

```text
META-INF/services/com.main.api.ContactFormat
```

文件内容是实现类的全限定名，例如：

```text
com.example.csv.CsvContactFormat
```

3. 把生成的 jar 放进 `plugins` 目录，重启 Conck。

一个可直接参考并编译的 CSV 示例在 `plugin-example/`。

## 右键动作钩子（ContactAction）

插件也可以只提供一个右键动作，类放在任意包下，实现
`com.main.api.ContactAction`：

```java
public interface ContactAction {
    String id();                    // 唯一动作 id，例如 "copy-summary"
    String displayName();           // 显示在右键菜单里的文字
    void execute(Contact contact) throws Exception;
}
```

在 jar 里加入另一个服务声明文件：

```text
META-INF/services/com.main.api.ContactAction
```

文件内容是实现类的全限定名。加载后，如果动作处于启用状态，右键联系人时会在
内置的“添加到”和“删除”之间出现该动作的菜单项（两侧有分隔线）；点击后主程序会把
当前右键选中的 `Contact` 传给 `execute`。动作抛出的异常会弹出错误提示，不影响主程序。

同一个 jar 可以同时提供 `ContactFormat` 和 `ContactAction`，只要分别写两个服务文件；
它们会在插件设置和管理窗口里各自成为一行，可以分别启用/禁用或删除。
目前还没有内置的右键动作插件示例，只预留了接口和菜单接入点。

## 主题与 UI 插件（ThemePlugin）

实现 `com.main.api.ThemePlugin`，并在 `META-INF/services/com.main.api.ThemePlugin`
中登记实现类，可以贡献一个或多个主题变体：

```java
public interface ThemePlugin {
    String id();                    // 唯一主题插件 id
    String displayName();           // 显示名
    List<ThemeVariant> themes();    // 至少提供一个主题
}
```

`ThemeVariant` 是 `com.main.api` 里的 record：

```java
new ThemeVariant(
    "ocean",                    // 变体 id
    "海洋",                     // 变体显示名
    true,                       // 深色底？用于补全没指定的颜色
    Map.of(Theme.Part.WINDOW_BG, "#001122",
           Theme.Part.PRIMARY_BG, "#00bcd4"),
    ".btn-primary { -fx-background-radius: 20px; }") // 可选：额外 JavaFX CSS
```

- 颜色键是 `com.main.theme.Theme.Part`，没指定的部分会自动用对应的浅色/深色默认配色补全；
- `extraCss` 会追加在动态配色之后，可以改圆角、阴影、渐变等 UI 效果；
- 启用后的主题按钮会出现在 设置 → 主题 → 配色 下方“主题与UI插件”区域；
- 插件在插件设置页有自己的开关，启用/禁用/删除后会刷新主题列表。

`ThemePlugin` 还提供可选的 UI 层钩子（默认都不做任何事）：

```java
default Node createBackgroundLayer() { return null; }   // 主界面内容层后面的背景节点
default Node createForegroundLayer() { return null; }   // 主界面最上层的装饰节点
default void onVariantSelected(ThemeVariant variant) {} // 进入该主题时调用
default void onDeactivated() {}                          // 切换到其他主题时调用
```

返回的节点会被主程序设为 mouseTransparent；插件可以在 `onVariantSelected` 中启动
AnimationTimer、挂自己的动态样式表，在 `onDeactivated` 中停止动画并清理样式表。
`freestyle-plugin/` 是一个使用这些钩子的完整示例。

主题插件还可以实现 `com.main.api.SettingsSectionProvider`，
返回 `SettingsSection(id, title, Node 工厂)`，主程序会把它们作为设置窗口左侧栏的新页面
（例如 FreeStyle 的“Agent接入”）。`ThemePlugin.mainActions()` 可以返回 `MainAction`，
主程序会在“刷新”按钮右侧插入按钮，并可把 `visible` 绑定到插件的 `BooleanProperty`。
独立的 `UiExtensionPlugin` 则可以不带主题，直接贡献设置页和主界面按钮：
`agent-plugin/`（`plugins/agent-access.jar`）的 Agent接入/聊天窗口就使用了这套钩子。
FreeStyle 本身只是一个主题与 UI 插件。

## 插件设置界面（ConfigurablePlugin）

任何插件实现对象（`ContactFormat`、`ContactAction` 或 `ThemePlugin`）都可以额外实现
`com.main.api.ConfigurablePlugin`：

```java
public interface ConfigurablePlugin {
    javafx.scene.Node createSettingsPane();
}
```

设置 → 插件里该插件行会出现“设置”按钮，点击后主程序调用 `createSettingsPane()`，
把返回的 JavaFX 节点放进设置弹窗。每次打开都应返回新节点；控件事件可以直接生效。
返回 `null` 时显示“该插件没有提供设置界面”。

## 注意事项

- 插件代码运行在主程序同一进程里，拥有读取本地文件/网络等权限，只安装你信任的 jar；
- 插件 id 不能和内置的 `json`、`vcard` 重复；
- 插件如果依赖第三方库，请把依赖打进插件 jar，或者只依赖 JDK 和 Conck 公开的 API；
- 导入解析失败时返回 `null` 或抛异常，Conck 会弹出“文件内容格式不符”的警告；
- 插件加载失败会在启动后弹出提示，不影响其他格式使用。
