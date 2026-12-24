package com.main.api;

import javafx.scene.Node;

/**
 * 可选接口：给任何插件（格式、右键动作、主题）提供自己的设置界面。
 *
 * 实现这个接口后，设置 → 插件 的插件行会出现“设置”按钮；
 * 点击后主程序会调用 createSettingsPane() 并把返回的 JavaFX 节点放进设置弹窗。
 * 每次打开设置都应返回一个新的节点；可以在控件监听器里直接应用自己的设置。
 */
public interface ConfigurablePlugin {
    /** 返回插件的设置界面根节点；返回 null 表示没有可显示的设置。 */
    Node createSettingsPane();
}
