package com.main.api;

import javafx.scene.Node;

import java.util.List;

/**
 * 主题与 UI 效果插件接口。
 *
 * 在插件的 META-INF/services/com.main.api.ThemePlugin 中注册实现类全名。
 * 插件启用后，它提供的主题会出现在 设置 → 主题 → 配色 下面；
 * 如果插件还实现了 ConfigurablePlugin，插件设置页的列表里会出现“设置”按钮。
 */
public interface ThemePlugin {
    /** 唯一的主题插件 id。 */
    String id();

    /** 显示名，例如 “霓虹”。 */
    String displayName();

    /** 插件提供的主题变体；至少提供一个。 */
    List<ThemeVariant> themes();

    /**
     * 可选：返回一个会放在主界面内容层后面的背景节点（例如 ImageView、Canvas、Pane）。
     * 返回 null 表示没有背景层。节点会被自动设为 mouseTransparent。
     */
    default Node createBackgroundLayer() {
        return null;
    }

    /**
     * 可选：返回一个会叠在主界面最上层的装饰节点（例如雨滴前景 Canvas）。
     * 返回 null 表示没有前景层。节点会被自动设为 mouseTransparent。
     */
    default Node createForegroundLayer() {
        return null;
    }

    /** 当主程序切换到该插件的某个主题变体时调用。 */
    default void onVariantSelected(ThemeVariant variant) {}

    /** 当主程序离开该主题插件（切换到浅色/深色/自定义等）时调用。 */
    default void onDeactivated() {}

    /** 可选：返回要追加到主界面“刷新”按钮右侧的插件操作按钮。 */
    default List<MainAction> mainActions() {
        return List.of();
    }
}
