package com.main.plugin;

import com.main.api.ContactAction;
import com.main.api.ContactFormat;
import com.main.api.ThemePlugin;

import java.net.URLClassLoader;
import java.nio.file.Path;

/** 一个已发现插件的元数据：导入导出格式或右键动作。 */
public final class PluginInfo {
    private final ContactFormat format;
    private final ContactAction action;
    private final ThemePlugin theme;
    private final boolean official;
    private final Path sourceJar;
    private final URLClassLoader classLoader;
    private boolean enabled;

    PluginInfo(ContactFormat format, ContactAction action, ThemePlugin theme, boolean official,
               Path sourceJar, URLClassLoader classLoader, boolean enabled) {
        this.format = format;
        this.action = action;
        this.theme = theme;
        this.official = official;
        this.sourceJar = sourceJar;
        this.classLoader = classLoader;
        this.enabled = enabled;
    }

    public String id() {
        if (format != null) return format.id();
        if (action != null) return action.id();
        return theme.id();
    }

    public String displayName() {
        if (format != null) return format.displayName();
        if (action != null) return action.displayName();
        return theme.displayName();
    }

    public ContactFormat format() {
        return format;
    }

    public ContactAction action() {
        return action;
    }

    public ThemePlugin theme() {
        return theme;
    }

    public boolean isAction() {
        return action != null;
    }

    public boolean isTheme() {
        return theme != null;
    }

    /** 该条目实际实现的插件对象（格式 / 动作 / 主题之一）。 */
    public Object implementation() {
        if (format != null) return format;
        if (action != null) return action;
        return theme;
    }

    public boolean official() {
        return official;
    }

    /** 外部插件来源 jar；内置插件为 null。 */
    public Path sourceJar() {
        return sourceJar;
    }

    URLClassLoader classLoader() {
        return classLoader;
    }

    public boolean enabled() {
        return enabled;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
