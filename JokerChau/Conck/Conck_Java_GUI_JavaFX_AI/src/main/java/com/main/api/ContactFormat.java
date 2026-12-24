package com.main.api;

import com.main.model.Contact;

import java.util.List;

/**
 * 联系人导入/导出格式插件接口。
 *
 * 在插件 jar 的 META-INF/services/com.main.api.ContactFormat 文件中写入实现类全名，
 * 把 jar 放到程序运行目录下的 plugins 文件夹中即可被自动发现。
 * 实现类必须提供公共无参构造器。
 */
public interface ContactFormat {
    /** 稳定且唯一的格式 id，例如 json、vcard。 */
    String id();

    /** 显示在导出下拉栏和文件选择框里的名字，例如 JSON、vCard (.vcf)。 */
    String displayName();

    /** 文件扩展名，不带点，例如 ["json"]、["vcf"]。 */
    List<String> extensions();

    /** 把联系人列表转换成文件内容。实现可以抛出异常，主程序会弹出导出失败提示。 */
    byte[] exportContacts(List<Contact> contacts) throws Exception;

    /**
     * 从文件内容解析联系人。
     * 如果内容格式不符，可以返回 null 或抛出异常，主程序会提示“文件内容格式不符”。
     */
    List<Contact> importContacts(byte[] content) throws Exception;

    default boolean supportsImport() {
        return true;
    }

    default boolean supportsExport() {
        return true;
    }
}
