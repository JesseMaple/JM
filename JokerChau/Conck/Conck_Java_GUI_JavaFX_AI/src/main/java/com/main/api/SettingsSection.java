package com.main.api;

import javafx.scene.Node;

import java.util.function.Supplier;

/** 由主题/UI 插件贡献到设置窗口左侧栏的一个页面。 */
public record SettingsSection(String id, String title, Supplier<Node> contentFactory) {
    public SettingsSection {
        if (id == null || id.isBlank() || title == null || title.isBlank() || contentFactory == null) {
            throw new IllegalArgumentException("SettingsSection 需要 id、title 和 contentFactory");
        }
    }
}
