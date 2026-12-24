package com.main.theme;

import javafx.scene.paint.Color;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** JavaFX 界面主题：浅色、深色，以及可自定义的配色。 */
public final class Theme {
    private Theme() {}

    public enum Mode {
        LIGHT("浅色"), DARK("深色"), SYSTEM("跟随系统"), CUSTOM("自定义"), PLUGIN("插件主题");
        private final String label;
        Mode(String label) { this.label = label; }
        public String label() { return label; }
    }

    /** 所有可以在“自定义”弹窗里调整颜色的界面部分，按照弹窗中的显示顺序排列。 */
    public enum Part {
        WINDOW_BG("窗口背景", "#f5f9ff", "#0f172a"),
        BRAND_DOT("品牌圆点", "#0ea5e9", "#38bdf8"),
        TITLE_TEXT("标题文字", "#0f172a", "#f1f5f9"),
        SECONDARY_TEXT("次要文字", "#64748b", "#94a3b8"),
        CARD_BG("卡片背景", "#ffffff", "#1e293b"),
        CARD_BORDER("卡片边框", "#e2e8f0", "#334155"),
        TABLE_HEADER_BG("表头背景", "#f1f5f9", "#273449"),
        TABLE_HEADER_TEXT("表头文字", "#64748b", "#94a3b8"),
        ROW_BG("表格行背景", "#ffffff", "#1e293b"),
        ROW_HOVER_BG("表格行悬停背景", "#f8fbff", "#26364d"),
        ROW_SELECTED_BG("选中行背景", "#e0f2fe", "#1e3a5f"),
        CONTACT_NAME_TEXT("联系人姓名文字", "#0f172a", "#f1f5f9"),
        INFO_TEXT("信息内容文字", "#334155", "#cbd5e1"),
        INFO_LABEL_TEXT("信息标签文字", "#64748b", "#94a3b8"),
        INPUT_BG("输入框背景", "#ffffff", "#111c2e"),
        INPUT_TEXT("输入框文字", "#1e293b", "#e2e8f0"),
        INPUT_BORDER("输入框边框", "#dbe4ee", "#334155"),
        PRIMARY_BG("主按钮背景", "#0ea5e9", "#0284c7"),
        PRIMARY_TEXT("主按钮文字", "#ffffff", "#ffffff"),
        SECONDARY_BG("次要按钮背景", "#e0f2fe", "#16324a"),
        SECONDARY_BUTTON_TEXT("次要按钮文字", "#0369a1", "#7dd3fc"),
        DANGER_BG("删除按钮背景", "#fee2e2", "#3b1c24"),
        DANGER_TEXT("删除按钮文字", "#b91c1c", "#fca5a5"),
        TAG_BG("标签按钮背景", "#eef2ff", "#312e81"),
        TAG_TEXT("标签按钮文字", "#4f46e5", "#c7d2fe"),
        SIDEBAR_LETTER("侧边栏字母", "#2563eb", "#60a5fa"),
        SIDEBAR_ITEM_TEXT("侧边栏联系人文字", "#334155", "#cbd5e1"),
        SIDEBAR_HANDLE("左边缘提示条", "#93c5fd", "#3b82f6");

        private final String label;
        private final String light;
        private final String dark;

        Part(String label, String light, String dark) {
            this.label = label;
            this.light = light;
            this.dark = dark;
        }

        public String label() { return label; }
        public String light() { return light; }
        public String dark() { return dark; }
    }

    public static Map<Part, String> defaultColors(boolean dark) {
        Map<Part, String> colors = new EnumMap<>(Part.class);
        for (Part part : Part.values()) {
            colors.put(part, dark ? part.dark() : part.light());
        }
        return colors;
    }

    public static Map<Part, String> copyOf(Map<Part, String> source) {
        Map<Part, String> copy = new EnumMap<>(Part.class);
        for (Part part : Part.values()) {
            String color = source == null ? null : source.get(part);
            copy.put(part, color == null || color.isBlank() ? part.light() : color);
        }
        return copy;
    }

    /**
     * 根据一组颜色生成覆盖 style.css 的样式表。
     * 浅色/深色的滑块或悬停色由对应背景色自动提亮/压暗得到。
     */
    public static String buildCss(Map<Part, String> colors) {
        Map<Part, String> c = copyOf(colors);
        Map<String, String> tokens = new HashMap<>();
        for (Part part : Part.values()) tokens.put(part.name(), c.get(part));

        tokens.put("PRIMARY_BG_HOVER", shade(c.get(Part.PRIMARY_BG), 0.12));
        tokens.put("PRIMARY_BG_PRESSED", shade(c.get(Part.PRIMARY_BG), -0.12));
        tokens.put("SECONDARY_BG_HOVER", shade(c.get(Part.SECONDARY_BG), 0.08));
        tokens.put("DANGER_BG_HOVER", shade(c.get(Part.DANGER_BG), 0.08));
        tokens.put("TAG_BG_HOVER", shade(c.get(Part.TAG_BG), 0.08));

        String css = TEMPLATE;
        for (Map.Entry<String, String> entry : tokens.entrySet()) {
            css = css.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return css;
    }

    private static String shade(String hex, double amount) {
        try {
            Color color = Color.web(hex);
            Color target = amount >= 0 ? Color.WHITE : Color.BLACK;
            Color mixed = color.interpolate(target, Math.min(1, Math.abs(amount)));
            return String.format("#%02x%02x%02x",
                    Math.round(mixed.getRed() * 255),
                    Math.round(mixed.getGreen() * 255),
                    Math.round(mixed.getBlue() * 255));
        } catch (Exception e) {
            return hex;
        }
    }

    private static final String TEMPLATE = """
            /* Conck 动态主题覆盖样式（后加载，覆盖 style.css 的固定配色） */
            .app-root { -fx-background-color: {{WINDOW_BG}}; }
            .brand-dot { -fx-background-color: {{BRAND_DOT}}; }
            .app-title { -fx-text-fill: {{TITLE_TEXT}}; }
            .app-subtitle { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .search-field, .form-field {
                -fx-background-color: {{INPUT_BG}};
                -fx-border-color: {{INPUT_BORDER}};
                -fx-text-fill: {{INPUT_TEXT}};
                -fx-prompt-text-fill: {{SECONDARY_TEXT}};
            }
            .search-field:focused, .form-field:focused { -fx-border-color: {{BRAND_DOT}}; }
            .btn-primary { -fx-background-color: {{PRIMARY_BG}}; -fx-text-fill: {{PRIMARY_TEXT}}; }
            .btn-primary:hover { -fx-background-color: {{PRIMARY_BG_HOVER}}; }
            .btn-primary:pressed { -fx-background-color: {{PRIMARY_BG_PRESSED}}; }
            .btn-secondary { -fx-background-color: {{SECONDARY_BG}}; -fx-text-fill: {{SECONDARY_BUTTON_TEXT}}; }
            .btn-secondary:hover { -fx-background-color: {{SECONDARY_BG_HOVER}}; }
            .btn-danger { -fx-background-color: {{DANGER_BG}}; -fx-text-fill: {{DANGER_TEXT}}; }
            .btn-danger:hover { -fx-background-color: {{DANGER_BG_HOVER}}; }
            .btn-ghost { -fx-text-fill: {{SECONDARY_TEXT}}; -fx-border-color: {{CARD_BORDER}}; }
            .btn-ghost:hover { -fx-background-color: {{ROW_HOVER_BG}}; -fx-border-color: {{CARD_BORDER}}; }
            .count-label { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .table-card { -fx-background-color: {{CARD_BG}}; }
            .contact-table .column-header-background { -fx-background-color: {{TABLE_HEADER_BG}}; }
            .contact-table .column-header .label { -fx-text-fill: {{TABLE_HEADER_TEXT}}; }
            .contact-table .table-row-cell,
            .contact-table .table-row-cell:odd,
            .contact-table .table-row-cell:even {
                -fx-background-color: {{ROW_BG}};
                -fx-border-color: transparent transparent {{CARD_BORDER}} transparent;
            }
            .contact-table .table-row-cell:hover { -fx-background-color: {{ROW_HOVER_BG}}; }
            .contact-table .table-row-cell:selected { -fx-background-color: {{ROW_SELECTED_BG}}; }
            .contact-table .table-row-cell:selected .table-cell { -fx-text-fill: {{CONTACT_NAME_TEXT}}; }
            .contact-table .table-cell { -fx-text-fill: {{INFO_TEXT}}; }
            .contact-table .placeholder .label { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .dialog-pane { -fx-background-color: {{CARD_BG}}; }
            .dialog-pane .header-panel .label { -fx-text-fill: {{TITLE_TEXT}}; }
            .form-label { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .contact-name { -fx-text-fill: {{CONTACT_NAME_TEXT}}; }
            .contact-gender { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .tag-button { -fx-background-color: {{TAG_BG}}; -fx-text-fill: {{TAG_TEXT}}; }
            .tag-button:hover { -fx-background-color: {{TAG_BG_HOVER}}; -fx-text-fill: {{TAG_TEXT}}; }
            .info-key { -fx-text-fill: {{INFO_LABEL_TEXT}}; }
            .info-value { -fx-text-fill: {{INFO_TEXT}}; }
            .tag-dialog-top {
                -fx-background-color: {{ROW_HOVER_BG}};
                -fx-border-color: transparent transparent {{CARD_BORDER}} transparent;
            }
            .tag-dialog-name { -fx-text-fill: {{TITLE_TEXT}}; }
            .tag-dialog-gender, .tag-dialog-heading { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .tag-chip { -fx-background-color: {{TAG_BG}}; -fx-text-fill: {{TAG_TEXT}}; }
            .tag-empty { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .text-area.form-field { -fx-background-color: {{INPUT_BG}}; -fx-border-color: {{INPUT_BORDER}}; }
            .text-area.form-field .content { -fx-background-color: transparent; }
            .sidebar-card { -fx-background-color: {{CARD_BG}}; -fx-border-color: {{CARD_BORDER}}; }
            .sidebar-title { -fx-text-fill: {{TITLE_TEXT}}; }
            .sidebar-letter { -fx-text-fill: {{SIDEBAR_LETTER}}; }
            .sidebar-item { -fx-text-fill: {{SIDEBAR_ITEM_TEXT}}; }
            .sidebar-item:hover { -fx-background-color: {{ROW_HOVER_BG}}; -fx-text-fill: {{TITLE_TEXT}}; }
            .sidebar-empty { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .sidebar-handle { -fx-background-color: {{SIDEBAR_HANDLE}}; }
            .context-menu.contact-menu, .export-menu {
                -fx-background-color: {{CARD_BG}};
                -fx-border-color: {{CARD_BORDER}};
            }
            .context-menu.contact-menu .menu-item:focused { -fx-background-color: {{ROW_HOVER_BG}}; }
            .context-menu.contact-menu .menu-item .label { -fx-text-fill: {{INFO_TEXT}}; }
            .context-menu.contact-menu .menu-item.danger-menu-item .label { -fx-text-fill: {{DANGER_TEXT}}; }
            .context-menu.contact-menu .menu-item.danger-menu-item:focused { -fx-background-color: {{DANGER_BG}}; }
            .export-title { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .export-item { -fx-text-fill: {{INFO_TEXT}}; }
            .export-item:hover { -fx-background-color: {{ROW_HOVER_BG}}; -fx-text-fill: {{SECONDARY_TEXT}}; }
            .tag-option-button { -fx-background-color: {{TAG_BG}}; -fx-text-fill: {{TAG_TEXT}}; }
            .tag-option-button:hover { -fx-background-color: {{TAG_BG_HOVER}}; -fx-text-fill: {{TAG_TEXT}}; }
            .settings-sidebar { -fx-background-color: {{TABLE_HEADER_BG}}; }
            .settings-nav-item { -fx-text-fill: {{INFO_TEXT}}; }
            .settings-nav-item.selected { -fx-background-color: {{CARD_BG}}; -fx-text-fill: {{TITLE_TEXT}}; }
            .settings-heading { -fx-text-fill: {{TITLE_TEXT}}; }
            .settings-hint { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .theme-choice { -fx-background-color: {{INPUT_BG}}; -fx-text-fill: {{INFO_TEXT}}; -fx-border-color: {{CARD_BORDER}}; }
            .theme-choice:hover { -fx-background-color: {{ROW_HOVER_BG}}; -fx-border-color: {{BRAND_DOT}}; }
            .theme-choice.selected { -fx-background-color: {{PRIMARY_BG}}; -fx-text-fill: {{PRIMARY_TEXT}}; -fx-border-color: transparent; }
            .theme-color-label { -fx-text-fill: {{INFO_TEXT}}; }
            .plugin-section-title { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .plugin-row:hover { -fx-background-color: {{ROW_HOVER_BG}}; }
            .plugin-name { -fx-text-fill: {{INFO_TEXT}}; }
            .plugin-meta { -fx-text-fill: {{SECONDARY_TEXT}}; }
            .plugin-action-button:hover { -fx-background-color: {{ROW_HOVER_BG}}; }
            .plugin-icon-circle, .plugin-icon-line { -fx-stroke: {{SECONDARY_TEXT}}; }
            .plugin-icon-svg { -fx-fill: {{SECONDARY_TEXT}}; }
            .plugin-delete-button:hover { -fx-background-color: {{DANGER_BG}}; }
            .plugin-delete-button:hover .plugin-icon-svg { -fx-fill: {{DANGER_TEXT}}; }
            .toggle-track { -fx-background-color: {{CARD_BORDER}}; }
            .toggle-switch.on .toggle-track { -fx-background-color: {{PRIMARY_BG}}; }
            .toggle-thumb { -fx-background-color: {{PRIMARY_TEXT}}; }
            """;
}
