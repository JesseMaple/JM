package com.main.api;

import java.util.List;

/**
 * 独立的界面扩展插件接口：不带主题，但可以向主界面添加按钮、向设置窗口左边栏添加设置页。
 * 在 META-INF/services/com.main.api.UiExtensionPlugin 中注册实现类。
 */
public interface UiExtensionPlugin {
    /** 唯一插件 id，例如 agent-access。 */
    String id();

    /** 插件列表和菜单中显示的名字。 */
    String displayName();

    /** 主界面按钮（MainAction 的 visible 可以绑定到动态状态）。 */
    List<MainAction> mainActions();

    /** 设置窗口左侧栏的页面（例如 Agent接入）。 */
    List<SettingsSection> settingsSections();
}
