package com.main.plugin;

import com.main.api.ContactAction;
import com.main.api.ContactFormat;
import com.main.api.ThemePlugin;
import com.main.api.ThemeVariant;
import com.main.api.UiExtensionPlugin;
import com.main.format.JsonContactFormat;
import com.main.format.VCardContactFormat;
import com.main.theme.Theme;
import javafx.scene.paint.Color;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.prefs.Preferences;

/**
 * 负责注册内置格式、加载外部 ContactFormat / ContactAction 插件，
 * 以及启用/禁用、导入和删除插件。
 */
public class PluginManager {
    private final List<PluginInfo> plugins = new ArrayList<>();
    private final Map<String, PluginInfo> byKey = new LinkedHashMap<>();
    private final List<String> errors = new ArrayList<>();
    private final Preferences prefs = Preferences.userNodeForPackage(PluginManager.class);

    public PluginManager() {
        registerBuiltIn(new JsonContactFormat());
        registerBuiltIn(new VCardContactFormat());
        loadExternalPlugins();
    }

    /** 所有已加载的格式（包含禁用状态），主要供旧代码/测试使用。 */
    public List<ContactFormat> formats() {
        return plugins.stream()
                .filter(p -> p.format() != null)
                .map(PluginInfo::format)
                .toList();
    }

    public List<ContactFormat> exportFormats() {
        return plugins.stream()
                .filter(p -> p.enabled() && p.format() != null && p.format().supportsExport())
                .map(PluginInfo::format)
                .toList();
    }

    public List<ContactFormat> importFormats() {
        return plugins.stream()
                .filter(p -> p.enabled() && p.format() != null && p.format().supportsImport())
                .map(PluginInfo::format)
                .toList();
    }

    /** 当前启用、可以放进右键菜单的动作。 */
    public List<ContactAction> actions() {
        return plugins.stream()
                .filter(p -> p.enabled() && p.action() != null)
                .map(PluginInfo::action)
                .toList();
    }

    /** 当前启用的主题与 UI 效果插件。 */
    public List<ThemePlugin> themePlugins() {
        return plugins.stream()
                .filter(p -> p.enabled() && p.theme() != null)
                .map(PluginInfo::theme)
                .toList();
    }

    /** 当前启用的独立界面扩展插件（例如 Agent接入）。 */
    public List<UiExtensionPlugin> uiPlugins() {
        return plugins.stream()
                .filter(p -> p.enabled() && p.ui() != null)
                .map(PluginInfo::ui)
                .toList();
    }

    public List<PluginInfo> allPlugins() {
        return List.copyOf(plugins);
    }

    public List<PluginInfo> officialPlugins() {
        return plugins.stream().filter(PluginInfo::official).toList();
    }

    public List<PluginInfo> externalPlugins() {
        return plugins.stream().filter(p -> !p.official()).toList();
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }

    public boolean isEnabled(PluginInfo info) {
        return info != null && info.enabled();
    }

    public boolean isEnabled(String formatId) {
        PluginInfo info = findFormat(formatId);
        return info != null && info.enabled();
    }

    public void setEnabled(PluginInfo info, boolean enabled) {
        if (info == null) return;
        info.setEnabled(enabled);
        savePref(info, enabled);
    }

    public void setEnabled(String formatId, boolean enabled) {
        PluginInfo info = findFormat(formatId);
        if (info != null) setEnabled(info, enabled);
    }

    private PluginInfo findFormat(String id) {
        if (id == null) return null;
        return byKey.get(registryKey("format", id));
    }

    private static String registryKey(String kind, String id) {
        return kind + ":" + id.toLowerCase(Locale.ROOT);
    }

    private static String registryKey(PluginInfo info) {
        String kind = info.theme() != null ? "theme"
                : info.action() != null ? "action"
                : info.ui() != null ? "ui" : "format";
        return registryKey(kind, info.id());
    }

    private String prefKey(PluginInfo info) {
        return prefPrefix(info) + info.id().toLowerCase(Locale.ROOT);
    }

    private static String prefPrefix(PluginInfo info) {
        if (info.theme() != null) return "plugin.theme.enabled.";
        if (info.action() != null) return "plugin.action.enabled.";
        if (info.ui() != null) return "plugin.ui.enabled.";
        return "plugin.enabled.";
    }

    private boolean prefsEnabled(String prefix, String id) {
        String key = prefix + id.toLowerCase(Locale.ROOT);
        try {
            return prefs.getBoolean(key, true);
        } catch (Exception ignored) {
            return true;
        }
    }

    private void savePref(PluginInfo info, boolean enabled) {
        try {
            prefs.putBoolean(prefKey(info), enabled);
        } catch (Exception ignored) {
            // 系统偏好设置不可用时仍保持本次运行内的开关状态
        }
    }

    private void registerBuiltIn(ContactFormat format) {
        PluginInfo info = new PluginInfo(format, null, null, null, true, null, null,
                prefsEnabled("plugin.enabled.", format.id()));
        plugins.add(info);
        byKey.put(registryKey(info), info);
    }

    private void loadExternalPlugins() {
        for (Path dir : pluginDirectories()) {
            if (!Files.isDirectory(dir)) continue;
            List<Path> jars = new ArrayList<>();
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.jar")) {
                for (Path jar : stream) jars.add(jar);
            } catch (IOException e) {
                errors.add("读取插件目录失败：" + dir + " — " + e.getMessage());
                continue;
            }
            jars.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
            for (Path jar : jars) {
                try {
                    loadExternalJar(jar);
                } catch (Throwable t) {
                    errors.add("加载插件失败：" + jar.getFileName() + " — " + shortMessage(t));
                }
            }
        }
    }

    /**
     * 读取 jar 中通过 ServiceLoader 注册的 ContactFormat、ContactAction 和 ThemePlugin。
     * 任何一项校验失败都不会把该 jar 的部分插件加入状态。
     */
    private List<PluginInfo> loadExternalJar(Path jar) throws Exception {
        URLClassLoader loader = new URLClassLoader(
                new URL[]{jar.toUri().toURL()}, ContactFormat.class.getClassLoader());

        List<ContactFormat> foundFormats = new ArrayList<>();
        Iterator<ContactFormat> formatIterator =
                ServiceLoader.load(ContactFormat.class, loader).iterator();
        while (formatIterator.hasNext()) foundFormats.add(formatIterator.next());

        List<ContactAction> foundActions = new ArrayList<>();
        Iterator<ContactAction> actionIterator =
                ServiceLoader.load(ContactAction.class, loader).iterator();
        while (actionIterator.hasNext()) foundActions.add(actionIterator.next());

        List<ThemePlugin> foundThemes = new ArrayList<>();
        Iterator<ThemePlugin> themeIterator =
                ServiceLoader.load(ThemePlugin.class, loader).iterator();
        while (themeIterator.hasNext()) foundThemes.add(themeIterator.next());

        List<UiExtensionPlugin> foundUis = new ArrayList<>();
        Iterator<UiExtensionPlugin> uiIterator =
                ServiceLoader.load(UiExtensionPlugin.class, loader).iterator();
        while (uiIterator.hasNext()) foundUis.add(uiIterator.next());

        if (foundFormats.isEmpty() && foundActions.isEmpty() && foundThemes.isEmpty() && foundUis.isEmpty()) {
            throw new IllegalArgumentException("jar 里没有提供受支持的插件实现");
        }

        Set<String> localKeys = new HashSet<>();
        List<PluginInfo> pending = new ArrayList<>();
        for (ContactFormat format : foundFormats) {
            validateFormat(format);
            String key = registryKey("format", format.id());
            if (byKey.containsKey(key) || !localKeys.add(key)) {
                throw new IllegalArgumentException("格式 id 重复：" + format.id());
            }
            pending.add(new PluginInfo(format, null, null, null, false, jar, loader,
                    prefsEnabled("plugin.enabled.", format.id())));
        }
        for (ContactAction action : foundActions) {
            validateAction(action);
            String key = registryKey("action", action.id());
            if (byKey.containsKey(key) || !localKeys.add(key)) {
                throw new IllegalArgumentException("动作 id 重复：" + action.id());
            }
            pending.add(new PluginInfo(null, action, null, null, false, jar, loader,
                    prefsEnabled("plugin.action.enabled.", action.id())));
        }
        for (ThemePlugin theme : foundThemes) {
            validateTheme(theme);
            String key = registryKey("theme", theme.id());
            if (byKey.containsKey(key) || !localKeys.add(key)) {
                throw new IllegalArgumentException("主题插件 id 重复：" + theme.id());
            }
            pending.add(new PluginInfo(null, null, theme, null, false, jar, loader,
                    prefsEnabled("plugin.theme.enabled.", theme.id())));
        }
        for (UiExtensionPlugin ui : foundUis) {
            validateUi(ui);
            String key = registryKey("ui", ui.id());
            if (byKey.containsKey(key) || !localKeys.add(key)) {
                throw new IllegalArgumentException("界面扩展插件 id 重复：" + ui.id());
            }
            pending.add(new PluginInfo(null, null, null, ui, false, jar, loader,
                    prefsEnabled("plugin.ui.enabled.", ui.id())));
        }

        for (PluginInfo info : pending) {
            plugins.add(info);
            byKey.put(registryKey(info), info);
        }
        return pending;
    }

    private static void validateFormat(ContactFormat format) {
        if (format == null) throw new IllegalArgumentException("插件返回了 null 格式实例");
        if (format.id() == null || format.id().isBlank()
                || format.displayName() == null || format.displayName().isBlank()
                || format.extensions() == null || format.extensions().isEmpty()) {
            throw new IllegalArgumentException("插件格式缺少 id / displayName / extensions");
        }
    }

    private static void validateAction(ContactAction action) {
        if (action == null) throw new IllegalArgumentException("插件返回了 null 动作实例");
        if (action.id() == null || action.id().isBlank()
                || action.displayName() == null || action.displayName().isBlank()) {
            throw new IllegalArgumentException("插件动作缺少 id / displayName");
        }
    }

    private static void validateTheme(ThemePlugin theme) {
        if (theme == null) throw new IllegalArgumentException("插件返回了 null 主题实例");
        if (theme.id() == null || theme.id().isBlank()
                || theme.displayName() == null || theme.displayName().isBlank()
                || theme.themes() == null || theme.themes().isEmpty()) {
            throw new IllegalArgumentException("主题插件缺少 id / displayName / themes");
        }
        Set<String> variantIds = new HashSet<>();
        for (ThemeVariant variant : theme.themes()) {
            if (variant == null || variant.id() == null || variant.id().isBlank()
                    || variant.displayName() == null || variant.displayName().isBlank()) {
                throw new IllegalArgumentException("主题变体缺少 id / displayName");
            }
            if (!variantIds.add(variant.id().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("主题变体 id 重复：" + variant.id());
            }
            for (Map.Entry<Theme.Part, String> entry : variant.colors().entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    throw new IllegalArgumentException("主题颜色不能为空");
                }
                try {
                    Color.web(entry.getValue());
                } catch (Exception e) {
                    throw new IllegalArgumentException("主题颜色格式不正确：" + entry.getValue());
                }
            }
        }
    }

    private static void validateUi(UiExtensionPlugin ui) {
        if (ui == null) throw new IllegalArgumentException("插件返回了 null 界面扩展实例");
        if (ui.id() == null || ui.id().isBlank()
                || ui.displayName() == null || ui.displayName().isBlank()) {
            throw new IllegalArgumentException("界面扩展插件缺少 id / displayName");
        }
    }

    /** 从用户选择的本地 jar 安装插件：复制到 plugins 目录并立即加载。返回该 jar 提供的全部插件条目。 */
    public List<PluginInfo> installPlugin(Path source) throws Exception {
        if (source == null) throw new IllegalArgumentException("请选择插件文件");
        Path src = source.toAbsolutePath().normalize();
        if (!Files.isRegularFile(src)) throw new IllegalArgumentException("文件不存在：" + src);
        String fileName = src.getFileName().toString();
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".jar")) {
            throw new IllegalArgumentException("只支持导入 .jar 插件文件");
        }
        List<Path> dirs = pluginDirectories();
        Path dir = dirs.isEmpty() ? Path.of(System.getProperty("user.dir", "."), "plugins") : dirs.get(0);
        Files.createDirectories(dir);
        Path target = dir.resolve(fileName);

        if (Files.exists(target) && Files.isSameFile(src, target)) {
            return loadExternalJar(target);
        }

        if (Files.exists(target)) {
            String base = fileName.substring(0, fileName.length() - 4);
            target = dir.resolve(base + "-" + System.currentTimeMillis() + ".jar");
        }
        Files.copy(src, target, StandardCopyOption.REPLACE_EXISTING);
        try {
            return loadExternalJar(target);
        } catch (Throwable t) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
            }
            throw t;
        }
    }

    /** 删除一个外部插件条目（以及它独占的 jar 文件）；内置插件不能删除。 */
    public boolean removeExternalPlugin(PluginInfo info) throws IOException {
        if (info == null || info.official()) return false;
        if (!plugins.contains(info)) return false;
        Path jar = info.sourceJar();
        boolean sharedJar = jar != null && plugins.stream()
                .anyMatch(p -> p != info && jar.equals(p.sourceJar()));
        if (jar != null && !sharedJar) {
            if (info.classLoader() != null) {
                info.classLoader().close();
            }
            Files.deleteIfExists(jar);
        }
        plugins.remove(info);
        byKey.remove(registryKey(info));
        try {
            prefs.remove(prefKey(info));
        } catch (Exception ignored) {
        }
        return true;
    }

    public boolean removeExternalPlugin(String formatId) throws IOException {
        PluginInfo info = findFormat(formatId);
        return info != null && removeExternalPlugin(info);
    }

    private static List<Path> pluginDirectories() {
        List<Path> dirs = new ArrayList<>();
        String override = System.getProperty("conck.plugins.dir");
        if (override != null && !override.isBlank()) {
            dirs.add(Path.of(override));
            return dirs;
        }
        String userDir = System.getProperty("user.dir", ".");
        dirs.add(Path.of(userDir, "plugins"));

        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && !appPath.isBlank()) {
            Path exe = Path.of(appPath);
            if (exe.getParent() != null) {
                dirs.add(exe.getParent().resolve("plugins"));
                dirs.add(exe.getParent().resolve("app").resolve("plugins"));
            }
        }
        try {
            URL location = ContactFormat.class.getProtectionDomain().getCodeSource().getLocation();
            if (location != null) {
                Path source = Path.of(location.toURI());
                if (Files.isRegularFile(source) && source.getParent() != null) {
                    dirs.add(source.getParent().resolve("plugins"));
                }
            }
        } catch (Exception ignored) {
        }

        List<Path> unique = new ArrayList<>();
        Set<Path> seen = new HashSet<>();
        for (Path dir : dirs) {
            Path normalized = dir.toAbsolutePath().normalize();
            if (seen.add(normalized)) unique.add(normalized);
        }
        return unique;
    }

    private static String shortMessage(Throwable t) {
        String message = t.getMessage();
        return message == null || message.isBlank() ? t.getClass().getSimpleName() : message;
    }
}
