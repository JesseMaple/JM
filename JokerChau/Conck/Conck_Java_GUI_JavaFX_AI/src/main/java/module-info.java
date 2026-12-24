module com.main {
    requires javafx.controls;
    requires com.google.gson;
    requires pinyin4j;
    requires java.prefs;
    requires jdk.httpserver;
    requires java.net.http;

    exports com.main;
    exports com.main.api;
    exports com.main.model;
    exports com.main.theme;
    uses com.main.api.ContactFormat;
    uses com.main.api.ContactAction;
    uses com.main.api.ThemePlugin;
    uses com.main.api.UiExtensionPlugin;
    opens com.main.model to com.google.gson;
}
