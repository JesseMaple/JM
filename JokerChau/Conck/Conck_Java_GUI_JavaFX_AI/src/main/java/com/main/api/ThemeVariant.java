package com.main.api;

import com.main.theme.Theme;

import java.util.Map;

/**
 * 一个主题变体：一组主题颜色，加上可选的额外 CSS（用来调整圆角、阴影等 UI 效果）。
 *
 * colors 里的键对应 Theme.Part；未提供的颜色会回退到 dark=true/false 对应的默认配色。
 * extraCss 会在生成的主题颜色样式之后追加，可以直接写 JavaFX CSS 规则。
 */
public record ThemeVariant(
        String id,
        String displayName,
        boolean dark,
        Map<Theme.Part, String> colors,
        String extraCss
) {
    public ThemeVariant {
        colors = colors == null ? Map.of() : Map.copyOf(colors);
        extraCss = extraCss == null ? "" : extraCss;
    }
}
