package com.main.api;

import java.util.List;

/** 可选接口：主题/UI 插件实现后可以向设置窗口左侧栏添加若干页面。 */
public interface SettingsSectionProvider {
    /** 返回要显示在设置窗口左侧栏的页面；每次打开设置时会调用。 */
    List<SettingsSection> settingsSections();
}
