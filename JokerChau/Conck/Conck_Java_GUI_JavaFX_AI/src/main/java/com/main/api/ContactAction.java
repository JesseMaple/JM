package com.main.api;

import com.main.model.Contact;

/**
 * 右键动作插件接口。
 *
 * 在插件 jar 的 META-INF/services/com.main.api.ContactAction 文件中写入实现类全名，
 * 把 jar 放到 plugins 文件夹中即可被自动发现；实现类必须提供公共无参构造器。
 * 动作会在右键菜单中、内置“添加到”和“删除”之间出现。
 */
public interface ContactAction {
    /** 稳定且唯一的动作 id，例如 "copy-summary"。 */
    String id();

    /** 显示在右键菜单里的文字。 */
    String displayName();

    /**
     * 对当前右键选中的联系人执行动作。
     * 这个方法在 JavaFX UI 线程调用；抛出的异常会被主程序捕获并弹出错误提示。
     */
    void execute(Contact contact) throws Exception;
}
