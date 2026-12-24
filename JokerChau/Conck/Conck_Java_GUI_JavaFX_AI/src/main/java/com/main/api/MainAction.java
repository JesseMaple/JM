package com.main.api;

import javafx.beans.value.ObservableBooleanValue;

/** 由主题/UI 插件追加到主界面的一个操作按钮。 */
public record MainAction(String id, String title, ObservableBooleanValue visible, Runnable onAction) {
    public MainAction {
        if (id == null || id.isBlank() || title == null || title.isBlank() || onAction == null) {
            throw new IllegalArgumentException("MainAction 需要 id、title 和 onAction");
        }
    }

    public boolean isVisible() {
        return visible == null || visible.get();
    }
}
