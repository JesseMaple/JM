package com.main;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.main.api.ContactAction;
import com.main.api.ContactFormat;
import com.main.api.ConfigurablePlugin;
import com.main.api.MainAction;
import com.main.api.SettingsSection;
import com.main.api.SettingsSectionProvider;
import com.main.api.ThemePlugin;
import com.main.api.ThemeVariant;
import com.main.agent.AgentHost;
import com.main.agent.AgentServer;
import com.main.model.Contact;
import com.main.plugin.PluginInfo;
import com.main.plugin.PluginManager;
import com.main.repository.FileContactRepository;
import com.main.service.ContactService;
import com.main.theme.Theme;
import com.main.util.PinyinSort;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.HPos;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.Group;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class App extends Application {

    private final ContactService service = new ContactService(new FileContactRepository("contacts.json"));
    private final ObservableList<Contact> tableData = FXCollections.observableArrayList();
    private final Label countLabel = new Label("0 位联系人");
    private TableView<Contact> table;
    private TextField searchField;
    private Stage primaryStage;
    private String stylesheetUrl;
    private VBox sidebarItems;
    private VBox sidebar;
    private ParallelTransition sidebarTransition;
    private boolean sidebarShown = false;
    private ContextMenu contactMenu;
    private PluginManager pluginManager;
    private static final double SIDEBAR_WIDTH = 220;
    private Theme.Mode themeMode = Theme.Mode.LIGHT;
    private Map<Theme.Part, String> customColors = new EnumMap<>(Theme.Part.class);
    private Map<Theme.Part, String> currentColors = new EnumMap<>(Theme.Part.class);
    private String activeThemeKey;
    private StackPane mainRoot;
    private ThemePlugin activeThemePlugin;
    private Node pluginBackgroundLayer;
    private Node pluginForegroundLayer;
    private AgentServer agentServer;
    private HBox mainActionRow;
    private Button refreshBtn;
    private final List<Node> pluginActionButtons = new ArrayList<>();
    private String themeStylesheetUrl;
    private Path themeStylesheetPath;
    private Timeline systemThemeTimer;
    private Boolean lastSystemDark;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        stage.setTitle("Conck · 通讯录");
        pluginManager = new PluginManager();
        loadThemeSettings();
        applyCurrentTheme(false);

        searchField = new TextField();
        searchField.setPromptText("搜索姓名、性别、电话、地址、邮箱或标签…");
        searchField.getStyleClass().add("search-field");
        searchField.textProperty().addListener((obs, old, val) -> refreshTable(val));

        Button addBtn = new Button("添加");
        Button importBtn = new Button("导入");
        Button exportBtn = new Button("导出");
        Button deleteBtn = new Button("删除");
        Button sortByNameBtn = new Button("按姓名排序");
        Button sortByNumberBtn = new Button("按号码排序");
        refreshBtn = new Button("刷新");

        addBtn.getStyleClass().add("btn-primary");
        importBtn.getStyleClass().add("btn-secondary");
        exportBtn.getStyleClass().add("btn-secondary");
        deleteBtn.getStyleClass().add("btn-danger");
        sortByNameBtn.getStyleClass().add("btn-ghost");
        sortByNumberBtn.getStyleClass().add("btn-ghost");
        refreshBtn.getStyleClass().add("btn-ghost");
        countLabel.getStyleClass().add("count-label");

        Label title = new Label("Conck");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("个人通讯录");
        subtitle.getStyleClass().add("app-subtitle");
        Region brandDot = new Region();
        brandDot.getStyleClass().add("brand-dot");
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        Button settingsBtn = new Button("设置");
        settingsBtn.getStyleClass().add("btn-ghost");
        settingsBtn.setOnAction(e -> showSettingsDialog());
        HBox brandLine = new HBox(10, brandDot, title, subtitle, headerSpacer, settingsBtn);
        brandLine.setAlignment(Pos.CENTER_LEFT);

        HBox searchRow = new HBox(10, searchField, addBtn, importBtn, exportBtn, deleteBtn);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actionRow = new HBox(10, sortByNameBtn, sortByNumberBtn, refreshBtn, spacer, countLabel);
        actionRow.setAlignment(Pos.CENTER_LEFT);
        mainActionRow = actionRow;
        updatePluginMainActions();

        VBox header = new VBox(12, brandLine, searchRow, actionRow);
        header.getStyleClass().add("header-bar");

        table = new TableView<>(tableData);
        table.getStyleClass().add("contact-table");
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.setFixedCellSize(96);
        table.setPlaceholder(new Label("暂无联系人，点“添加”开始吧"));

        TableColumn<Contact, Contact> nameCol = new TableColumn<>("联系人");
        nameCol.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(data.getValue()));
        nameCol.setCellFactory(col -> new ContactCell());
        nameCol.prefWidthProperty().bind(table.widthProperty().multiply(0.4));

        TableColumn<Contact, Contact> infoCol = new TableColumn<>("信息");
        infoCol.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(data.getValue()));
        infoCol.setCellFactory(col -> new InfoCell());
        infoCol.prefWidthProperty().bind(table.widthProperty().multiply(0.6));

        table.getColumns().addAll(nameCol, infoCol);

        table.setRowFactory(tv -> {
            TableRow<Contact> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY
                        && event.getClickCount() == 2
                        && !row.isEmpty()
                        && row.getItem() != null) {
                    showEditDialog(row.getItem());
                }
            });
            row.setOnContextMenuRequested(event -> {
                if (row.isEmpty() || row.getItem() == null) return;
                table.getSelectionModel().select(row.getIndex());
                showContactContextMenu(row.getItem(), event.getScreenX(), event.getScreenY());
                event.consume();
            });
            return row;
        });

        VBox tableCard = new VBox(table);
        tableCard.getStyleClass().add("table-card");
        VBox.setVgrow(table, Priority.ALWAYS);

        addBtn.setOnAction(e -> showAddDialog());
        importBtn.setOnAction(e -> importContactsFile());
        exportBtn.setOnAction(e -> showExportMenu(exportBtn));
        deleteBtn.setOnAction(e -> {
            Contact selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) confirmDelete(selected);
        });
        sortByNameBtn.setOnAction(e -> tableData.setAll(service.rearrangeByName()));
        sortByNumberBtn.setOnAction(e -> tableData.setAll(service.rearrangeByNumber()));
        refreshBtn.setOnAction(e -> refreshTable(searchField.getText()));

        // 左侧悬浮侧边栏：A-Z 按拼音分组的联系人索引
        sidebarItems = new VBox(1);
        sidebarItems.getStyleClass().add("sidebar-items");
        ScrollPane sidebarScroll = new ScrollPane(sidebarItems);
        sidebarScroll.getStyleClass().add("sidebar-scroll");
        sidebarScroll.setFitToWidth(true);
        sidebarScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sidebarScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        Label sidebarTitle = new Label("联系人");
        sidebarTitle.getStyleClass().add("sidebar-title");
        sidebar = new VBox(8, sidebarTitle, sidebarScroll);
        sidebar.getStyleClass().add("sidebar-card");
        sidebar.setPrefWidth(SIDEBAR_WIDTH);
        sidebar.setMinWidth(SIDEBAR_WIDTH);
        sidebar.setMaxWidth(SIDEBAR_WIDTH);
        sidebar.setVisible(false);
        sidebar.setOpacity(0);
        sidebar.setTranslateX(-(SIDEBAR_WIDTH + 30));
        sidebar.setMouseTransparent(true);
        VBox.setVgrow(sidebarScroll, Priority.ALWAYS);

        tableData.addListener((ListChangeListener<Contact>) change -> updateCount());
        refreshTable("");

        BorderPane contentRoot = new BorderPane();
        contentRoot.getStyleClass().add("app-root");
        contentRoot.setTop(header);
        contentRoot.setCenter(tableCard);
        BorderPane.setMargin(tableCard, new Insets(0, 24, 24, 24));

        StackPane root = new StackPane(contentRoot, sidebar);
        root.getStyleClass().add("app-root");
        StackPane.setAlignment(sidebar, Pos.CENTER_LEFT);
        StackPane.setMargin(sidebar, new Insets(70, 0, 24, 14));

        // 左边缘的细长提示条，提示可以呼出侧边栏
        Region edgeHandle = new Region();
        edgeHandle.getStyleClass().add("sidebar-handle");
        edgeHandle.setMouseTransparent(true);
        root.getChildren().add(edgeHandle);
        StackPane.setAlignment(edgeHandle, Pos.CENTER_LEFT);
        mainRoot = root;

        Scene scene = new Scene(root, 920, 600);
        sidebar.prefHeightProperty().bind(scene.heightProperty().subtract(110));
        sidebar.maxHeightProperty().bind(scene.heightProperty().subtract(110));
        var css = App.class.getResource("/style.css");
        if (css != null) {
            stylesheetUrl = css.toExternalForm();
            scene.getStylesheets().add(stylesheetUrl);
        }
        if (themeStylesheetUrl != null) {
            scene.getStylesheets().add(themeStylesheetUrl);
        }
        // 插件层必须在 style.css 和主题样式之后挂载：层的 sceneProperty 监听器会把插件样式
        // 追加到场景样式表末尾，这样启动时插件预设配色才不会被透明主题覆盖。
        attachPluginLayers();

        scene.addEventFilter(MouseEvent.MOUSE_MOVED, event -> {
            double x = event.getSceneX();
            if (x <= 28) {
                showSidebar();
            } else if (sidebarShown) {
                double right = sidebar.localToScene(sidebar.getBoundsInLocal()).getMaxX();
                if (x > right + 18) {
                    hideSidebar();
                }
            }
            checkContactMenuHover(event.getScreenX(), event.getScreenY());
        });
        scene.setOnMouseExited(event -> {
            if (sidebarShown) hideSidebar();
        });

        stage.setMinWidth(780);
        stage.setMinHeight(500);
        stage.setScene(scene);
        stage.show();
        stage.centerOnScreen();
        startAgentServer();
        if (!pluginManager.errors().isEmpty()) {
            Platform.runLater(() -> {
                Alert warning = new Alert(Alert.AlertType.WARNING,
                        "部分插件加载失败：\n" + String.join("\n", pluginManager.errors()));
                styleDialog(warning);
                warning.showAndWait();
            });
        }
    }

    /* ===================== 本地 Agent 接口 ===================== */

    private void startAgentServer() {
        try {
            AgentServer server = new AgentServer(new AgentHost() {
                @Override
                public boolean confirmAgentOperations(List<String> operationNames) {
                    return confirmAgentOperationsDialog(operationNames);
                }

                @Override
                public JsonElement executeAgentOperation(String op, JsonObject arguments) throws Exception {
                    return executeAgentOperationInternal(op, arguments);
                }
            });
            server.start(Path.of(System.getProperty("user.dir", "."), "agent-api.json"));
            agentServer = server;
        } catch (Exception ex) {
            System.err.println("Agent API failed to start: " + ex.getMessage());
        }
    }

    @Override
    public void stop() {
        if (agentServer != null) agentServer.stop();
    }

    private boolean confirmAgentOperationsDialog(List<String> operationNames) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        styleDialog(alert);
        alert.setTitle("提示");
        alert.setHeaderText(null);
        alert.setContentText("Agent准备执行" + String.join("、", operationNames) + "的操作，是否同意");
        ButtonType allow = new ButtonType("同意", ButtonBar.ButtonData.OK_DONE);
        ButtonType deny = new ButtonType("拒绝", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(deny, allow);
        alert.getDialogPane().lookupButton(allow).getStyleClass().add("btn-primary");
        alert.getDialogPane().lookupButton(deny).getStyleClass().add("btn-ghost");
        return alert.showAndWait().map(result -> result == allow).orElse(false);
    }

    private JsonElement executeAgentOperationInternal(String op, JsonObject arguments) throws Exception {
        JsonObject args = arguments == null ? new JsonObject() : arguments;
        return switch (op) {
            case "list_contacts" -> contactsToJson(service.getContacts());
            case "search_contacts" -> {
                String query = requireAgentString(args, "query");
                yield contactsToJson(service.search(query));
            }
            case "get_contact" -> {
                String name = requireAgentString(args, "name");
                yield contactsToJson(findAgentContacts(name));
            }
            case "add_contact" -> {
                JsonObject contactObj = requireAgentObject(args, "contact");
                Contact contact = agentContactFromJson(contactObj, null);
                if (!service.add(contact)) {
                    throw new IllegalArgumentException("添加失败：联系人已存在或姓名为空");
                }
                refreshTable(searchField.getText());
                yield contactToJson(contact);
            }
            case "update_contact" -> {
                String name = requireAgentString(args, "name");
                Contact old = findUniqueAgentContact(name);
                JsonObject fields = requireAgentObject(args, "contact");
                Contact updated = agentContactFromJson(fields, old);
                if (!service.update(old, updated)) {
                    throw new IllegalArgumentException("修改失败");
                }
                refreshTable(searchField.getText());
                yield contactToJson(updated);
            }
            case "add_tags" -> {
                String name = requireAgentString(args, "name");
                Contact old = findUniqueAgentContact(name);
                List<String> extra = requireAgentStringList(args, "tags");
                if (extra.isEmpty()) throw new IllegalArgumentException("tags 不能为空");
                LinkedHashSet<String> tags = new LinkedHashSet<>(old.tags());
                tags.addAll(extra);
                Contact updated = new Contact(old.name(), old.gender(), old.numbers(),
                        old.addresses(), old.emails(), new ArrayList<>(tags));
                if (!service.update(old, updated)) throw new IllegalArgumentException("添加标签失败");
                refreshTable(searchField.getText());
                yield contactToJson(updated);
            }
            case "delete_contact" -> {
                String name = requireAgentString(args, "name");
                Contact old = findUniqueAgentContact(name);
                if (!service.remove(old)) throw new IllegalArgumentException("删除失败：联系人不存在");
                refreshTable(searchField.getText());
                yield contactToJson(old);
            }
            default -> throw new IllegalArgumentException("未知操作：" + op);
        };
    }

    private List<Contact> findAgentContacts(String name) {
        List<Contact> matches = new ArrayList<>();
        for (Contact contact : service.getContacts()) {
            if (contact.name().equals(name.trim())) matches.add(contact);
        }
        return matches;
    }

    private Contact findUniqueAgentContact(String name) {
        List<Contact> matches = findAgentContacts(name);
        if (matches.isEmpty()) throw new IllegalArgumentException("未找到姓名为“" + name + "”的联系人");
        if (matches.size() > 1) {
            throw new IllegalArgumentException("存在多个同名联系人“" + name + "”，无法确定操作对象");
        }
        return matches.get(0);
    }

    private Contact agentContactFromJson(JsonObject obj, Contact base) {
        String name = base == null
                ? requireAgentString(obj, "name")
                : optionalAgentString(obj, "name", base.name());
        if (name.isBlank()) throw new IllegalArgumentException("contact.name 不能为空");
        String gender = optionalAgentString(obj, "gender", base == null ? "" : base.gender());
        List<String> numbers = obj.has("numbers")
                ? agentStringList(obj.get("numbers"), "numbers")
                : (base == null ? List.of() : base.numbers());
        List<String> addresses = obj.has("addresses")
                ? agentStringList(obj.get("addresses"), "addresses")
                : (base == null ? List.of() : base.addresses());
        List<String> emails = obj.has("emails")
                ? agentStringList(obj.get("emails"), "emails")
                : (base == null ? List.of() : base.emails());
        List<String> tags = obj.has("tags")
                ? agentStringList(obj.get("tags"), "tags")
                : (base == null ? List.of() : base.tags());
        return new Contact(name, gender, numbers, addresses, emails, tags);
    }

    private static String requireAgentString(JsonObject obj, String field) {
        if (!obj.has(field) || obj.get(field).isJsonNull()) {
            throw new IllegalArgumentException("缺少字符串参数：" + field);
        }
        if (!obj.get(field).isJsonPrimitive() || !obj.get(field).getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("参数必须是字符串：" + field);
        }
        String value = obj.get(field).getAsString().trim();
        if (value.isEmpty()) throw new IllegalArgumentException("参数不能为空：" + field);
        return value;
    }

    private static String optionalAgentString(JsonObject obj, String field, String fallback) {
        if (!obj.has(field) || obj.get(field).isJsonNull()) return fallback;
        if (!obj.get(field).isJsonPrimitive() || !obj.get(field).getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("参数必须是字符串：" + field);
        }
        return obj.get(field).getAsString().trim();
    }

    private static JsonObject requireAgentObject(JsonObject obj, String field) {
        if (!obj.has(field) || !obj.get(field).isJsonObject()) {
            throw new IllegalArgumentException("缺少对象参数：" + field);
        }
        return obj.getAsJsonObject(field);
    }

    private static List<String> requireAgentStringList(JsonObject obj, String field) {
        if (!obj.has(field) || obj.get(field).isJsonNull()) {
            throw new IllegalArgumentException("缺少数组参数：" + field);
        }
        return agentStringList(obj.get(field), field);
    }

    private static List<String> agentStringList(JsonElement element, String field) {
        if (element == null || element.isJsonNull()) return List.of();
        if (!element.isJsonArray()) throw new IllegalArgumentException("参数必须是字符串数组：" + field);
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (JsonElement item : element.getAsJsonArray()) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("数组元素必须是字符串：" + field);
            }
            String value = item.getAsString().trim();
            if (!value.isEmpty()) values.add(value);
        }
        return new ArrayList<>(values);
    }

    private static JsonArray contactsToJson(List<Contact> contacts) {
        JsonArray array = new JsonArray();
        for (Contact contact : contacts) array.add(contactToJson(contact));
        return array;
    }

    private static JsonObject contactToJson(Contact contact) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", contact.name());
        obj.addProperty("gender", contact.gender());
        obj.add("numbers", stringArray(contact.numbers()));
        obj.add("addresses", stringArray(contact.addresses()));
        obj.add("emails", stringArray(contact.emails()));
        obj.add("tags", stringArray(contact.tags()));
        return obj;
    }

    private static JsonArray stringArray(List<String> values) {
        JsonArray array = new JsonArray();
        for (String value : values) array.add(value);
        return array;
    }

    /* ===================== 自定义表格单元格 ===================== */

    private final class ContactCell extends TableCell<Contact, Contact> {
        @Override
        protected void updateItem(Contact contact, boolean empty) {
            super.updateItem(contact, empty);
            if (empty || contact == null) {
                setGraphic(null);
                return;
            }

            Label nameLabel = new Label(contact.name().isBlank() ? "未命名" : contact.name());
            nameLabel.getStyleClass().add("contact-name");
            Label genderLabel = new Label(contact.gender().isBlank() ? "未填写" : contact.gender());
            genderLabel.getStyleClass().add("contact-gender");

            HBox top = new HBox(8, nameLabel, genderLabel);
            top.setAlignment(Pos.CENTER_LEFT);

            VBox box = new VBox(5, top);
            box.setAlignment(Pos.CENTER_LEFT);

            if (!contact.tags().isEmpty()) {
                Button tagBtn = new Button(contact.tags().get(0));
                tagBtn.getStyleClass().add("tag-button");
                tagBtn.setFocusTraversable(false);
                tagBtn.setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2) {
                        showTagsDialog(contact);
                    }
                    event.consume();
                });
                tagBtn.setOnContextMenuRequested(event -> {
                    showContactContextMenu(contact, event.getScreenX(), event.getScreenY());
                    event.consume();
                });
                box.getChildren().add(tagBtn);
            }

            setText(null);
            setGraphic(box);
        }
    }

    private final class InfoCell extends TableCell<Contact, Contact> {
        @Override
        protected void updateItem(Contact contact, boolean empty) {
            super.updateItem(contact, empty);
            if (empty || contact == null) {
                setGraphic(null);
                return;
            }

            VBox box = new VBox(3,
                    infoLine("电话", joinValues(contact.numbers())),
                    infoLine("地址", joinValues(contact.addresses())),
                    infoLine("邮箱", joinValues(contact.emails())));
            box.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(box);
        }
    }

    private HBox infoLine(String key, String value) {
        Label keyLabel = new Label(key);
        keyLabel.getStyleClass().add("info-key");
        keyLabel.setMinWidth(32);

        Label valueLabel = new Label();
        valueLabel.getStyleClass().add("info-value");
        valueLabel.setMinWidth(0);
        valueLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(valueLabel, Priority.ALWAYS);

        String fullText = value == null || value.isEmpty() ? "—" : value;
        applyEllipsis(valueLabel, fullText);
        valueLabel.widthProperty().addListener((obs, oldWidth, newWidth) -> applyEllipsis(valueLabel, fullText));

        HBox line = new HBox(8, keyLabel, valueLabel);
        line.setAlignment(Pos.CENTER_LEFT);
        line.setMaxWidth(Double.MAX_VALUE);
        return line;
    }

    private static String joinValues(List<String> values) {
        return values == null || values.isEmpty() ? "" : String.join("、", values);
    }

    /** 单行放不下时，用中文省略号……替换后面的内容。 */
    private static void applyEllipsis(Label label, String fullText) {
        double available = label.getWidth();
        if (available <= 0) {
            label.setText(fullText);
            return;
        }
        Text full = new Text(fullText);
        full.setFont(label.getFont());
        if (full.getLayoutBounds().getWidth() <= available) {
            label.setText(fullText);
            return;
        }
        String ellipsis = "……";
        Text ell = new Text(ellipsis);
        ell.setFont(label.getFont());
        if (ell.getLayoutBounds().getWidth() > available) {
            label.setText(ellipsis);
            return;
        }
        int lo = 0;
        int hi = fullText.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            Text candidate = new Text(fullText.substring(0, mid) + ellipsis);
            candidate.setFont(label.getFont());
            if (candidate.getLayoutBounds().getWidth() <= available) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        label.setText(fullText.substring(0, lo) + ellipsis);
    }

    /* ===================== 导出下拉栏 / JSON 导出 ===================== */

    private Popup exportPopup;

    private void showExportMenu(Button anchor) {
        if (exportPopup != null && exportPopup.isShowing()) {
            exportPopup.hide();
            return;
        }

        Popup popup = new Popup();
        popup.setAutoHide(true);
        popup.setAutoFix(true);
        popup.setHideOnEscape(true);

        Label title = new Label("导出格式");
        title.getStyleClass().add("export-title");

        VBox items = new VBox(2);
        items.getStyleClass().add("export-items");
        List<ContactFormat> formats = pluginManager.exportFormats();
        if (formats.isEmpty()) {
            Label empty = new Label("暂无导出格式");
            empty.getStyleClass().add("tag-empty");
            items.getChildren().add(empty);
        } else {
            for (ContactFormat format : formats) {
                Button item = new Button(format.displayName());
                item.getStyleClass().add("export-item");
                item.setMaxWidth(Double.MAX_VALUE);
                item.setAlignment(Pos.CENTER_LEFT);
                item.setOnAction(e -> {
                    popup.hide();
                    exportWithFormat(format);
                });
                items.getChildren().add(item);
            }
        }

        ScrollPane scroll = new ScrollPane(items);
        scroll.getStyleClass().add("export-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        scroll.setPrefViewportWidth(190);
        scroll.setPrefViewportHeight(120);

        VBox box = new VBox(6, title, scroll);
        box.getStyleClass().add("export-menu");
        popup.getContent().add(box);

        Bounds bounds = anchor.localToScreen(anchor.getBoundsInLocal());
        popup.show(anchor, bounds.getMinX(), bounds.getMaxY() + 6);
        if (stylesheetUrl != null && popup.getScene() != null) {
            popup.getScene().getStylesheets().add(stylesheetUrl);
            if (themeStylesheetUrl != null) {
                popup.getScene().getStylesheets().add(themeStylesheetUrl);
            }
        }
        exportPopup = popup;
        popup.setOnHidden(e -> {
            if (exportPopup == popup) exportPopup = null;
        });
    }

    private void exportWithFormat(ContactFormat format) {
        String ext = primaryExtension(format);
        FileChooser chooser = new FileChooser();
        chooser.setTitle("导出联系人");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(format.displayName() + " (*." + ext + ")", "*." + ext));
        chooser.setInitialFileName("contacts-export." + ext);
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) return;
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith("." + ext)) {
            file = new File(file.getParentFile(), file.getName() + "." + ext);
        }
        try {
            byte[] data = format.exportContacts(service.getContacts());
            if (data == null) throw new IOException("插件没有返回导出内容");
            Files.write(file.toPath(), data);
            Alert info = new Alert(Alert.AlertType.INFORMATION, "已导出到：\n" + file.getAbsolutePath());
            styleDialog(info);
            info.showAndWait();
        } catch (Exception ex) {
            Alert error = new Alert(Alert.AlertType.ERROR,
                    "导出失败：" + format.displayName() + "\n" + shortMessage(ex));
            styleDialog(error);
            error.showAndWait();
        }
    }

    private static String primaryExtension(ContactFormat format) {
        for (String ext : format.extensions()) {
            if (ext == null) continue;
            String normalized = ext.startsWith(".") ? ext.substring(1) : ext;
            if (!normalized.isBlank()) return normalized.toLowerCase(Locale.ROOT);
        }
        return "dat";
    }

    private static String shortMessage(Throwable t) {
        return t.getMessage() == null || t.getMessage().isBlank()
                ? t.getClass().getSimpleName() : t.getMessage();
    }

    private void exportJson() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("导出联系人");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON 文件 (*.json)", "*.json"));
        chooser.setInitialFileName("contacts-export.json");
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) return;
        if (!file.getName().toLowerCase().endsWith(".json")) {
            file = new File(file.getParentFile(), file.getName() + ".json");
        }
        try (Writer writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            gson.toJson(service.getContacts(), writer);
            Alert info = new Alert(Alert.AlertType.INFORMATION, "已导出到：\n" + file.getAbsolutePath());
            styleDialog(info);
            info.showAndWait();
        } catch (IOException ex) {
            Alert error = new Alert(Alert.AlertType.ERROR, "导出失败：" + ex.getMessage());
            styleDialog(error);
            error.showAndWait();
        }
    }

    /* ===================== vCard 导出 ===================== */

    private void exportVCard() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("导出联系人");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("vCard 文件 (*.vcf)", "*.vcf"));
        chooser.setInitialFileName("contacts-export.vcf");
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) return;
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".vcf")) {
            file = new File(file.getParentFile(), file.getName() + ".vcf");
        }
        StringBuilder vcf = new StringBuilder();
        for (Contact contact : service.getContacts()) {
            appendVCard(vcf, contact);
        }
        try (Writer writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write(vcf.toString());
            Alert info = new Alert(Alert.AlertType.INFORMATION, "已导出到：\n" + file.getAbsolutePath());
            styleDialog(info);
            info.showAndWait();
        } catch (IOException ex) {
            Alert error = new Alert(Alert.AlertType.ERROR, "导出失败：" + ex.getMessage());
            styleDialog(error);
            error.showAndWait();
        }
    }

    private static void appendVCard(StringBuilder sb, Contact contact) {
        String name = contact.name() == null ? "" : contact.name();
        sb.append("BEGIN:VCARD\r\n");
        sb.append("VERSION:3.0\r\n");
        appendVCardLine(sb, "FN:" + escapeVCard(name));
        appendVCardLine(sb, "N:;" + escapeVCard(name) + ";;;");
        if (!contact.gender().isBlank()) {
            appendVCardLine(sb, "X-GENDER:" + escapeVCard(contact.gender()));
        }
        for (String number : contact.numbers()) {
            if (!number.isBlank()) appendVCardLine(sb, "TEL;TYPE=CELL:" + escapeVCard(number));
        }
        for (String email : contact.emails()) {
            if (!email.isBlank()) appendVCardLine(sb, "EMAIL;TYPE=INTERNET:" + escapeVCard(email));
        }
        for (String address : contact.addresses()) {
            if (!address.isBlank()) {
                appendVCardLine(sb, "ADR;TYPE=HOME:;;" + escapeVCard(address) + ";;;;");
            }
        }
        if (!contact.tags().isEmpty()) {
            List<String> escapedTags = new ArrayList<>();
            for (String tag : contact.tags()) {
                if (!tag.isBlank()) escapedTags.add(escapeVCard(tag));
            }
            if (!escapedTags.isEmpty()) {
                appendVCardLine(sb, "CATEGORIES:" + String.join(",", escapedTags));
            }
        }
        sb.append("END:VCARD\r\n");
    }

    private static String escapeVCard(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case ',': out.append("\\,"); break;
                case ';': out.append("\\;"); break;
                case '\n': out.append("\\n"); break;
                case '\r': break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    /** 按 vCard 规范折行，避免太长的行让某些导入器出问题。 */
    private static void appendVCardLine(StringBuilder sb, String line) {
        final int limit = 75;
        if (line.length() <= limit) {
            sb.append(line).append("\r\n");
            return;
        }
        sb.append(line, 0, limit).append("\r\n");
        int i = limit;
        while (i < line.length()) {
            int end = Math.min(i + limit - 1, line.length());
            sb.append(' ').append(line, i, end).append("\r\n");
            i = end;
        }
    }

    /* ===================== 导入（JSON / vCard） ===================== */

    private void importContactsFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("导入联系人");
        List<ContactFormat> importFormats = pluginManager.importFormats();
        List<String> allPatterns = new ArrayList<>();
        for (ContactFormat format : importFormats) {
            List<String> patterns = new ArrayList<>();
            for (String ext : format.extensions()) {
                String normalized = normalizeExtension(ext);
                if (!normalized.isBlank()) patterns.add("*." + normalized);
            }
            if (patterns.isEmpty()) continue;
            allPatterns.addAll(patterns);
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    format.displayName() + " (" + String.join(", ", patterns) + ")",
                    patterns.toArray(new String[0])));
        }
        if (!allPatterns.isEmpty()) {
            chooser.getExtensionFilters().add(0, new FileChooser.ExtensionFilter(
                    "支持的联系人文件 (" + String.join(", ", allPatterns) + ")",
                    allPatterns.toArray(new String[0])));
        }
        File file = chooser.showOpenDialog(primaryStage);
        if (file == null) return;

        ContactFormat format = findImportFormat(file.getName());
        if (format == null) {
            showImportWarning();
            return;
        }

        byte[] data;
        try {
            data = Files.readAllBytes(file.toPath());
        } catch (IOException ex) {
            Alert error = new Alert(Alert.AlertType.ERROR, "读取文件失败：" + ex.getMessage());
            styleDialog(error);
            error.showAndWait();
            return;
        }

        List<Contact> imported;
        try {
            imported = format.importContacts(data);
        } catch (Exception ex) {
            imported = null;
        }
        if (imported == null) {
            showImportWarning();
            return;
        }

        int added = service.importContacts(imported);
        refreshTable(searchField.getText());
        Alert info = new Alert(Alert.AlertType.INFORMATION,
                added > 0 ? "成功导入 " + added + " 位联系人。" : "没有新增联系人（文件为空或联系人已存在）。");
        styleDialog(info);
        info.showAndWait();
    }

    private ContactFormat findImportFormat(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        for (ContactFormat format : pluginManager.importFormats()) {
            for (String ext : format.extensions()) {
                String normalized = normalizeExtension(ext);
                if (!normalized.isBlank() && lower.endsWith("." + normalized)) return format;
            }
        }
        return null;
    }

    private static String normalizeExtension(String ext) {
        if (ext == null) return "";
        String value = ext.trim().toLowerCase(Locale.ROOT);
        while (value.startsWith(".")) value = value.substring(1);
        return value;
    }

    private void showImportWarning() {
        Alert warning = new Alert(Alert.AlertType.WARNING, "文件内容格式不符，请选择受支持的联系人文件。");
        styleDialog(warning);
        warning.showAndWait();
    }

    /** 校验并解析导入的 JSON；任何结构/类型不符都返回 null。 */
    private List<Contact> parseImportJson(String text) {
        if (text == null || text.isBlank()) return null;
        JsonElement root;
        try {
            root = JsonParser.parseString(text);
        } catch (Exception e) {
            return null;
        }
        if (root == null || !root.isJsonArray()) return null;

        JsonArray array = root.getAsJsonArray();
        List<Contact> result = new ArrayList<>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) return null;
            JsonObject obj = element.getAsJsonObject();

            if (!obj.has("name") || !obj.get("name").isJsonPrimitive()
                    || !obj.get("name").getAsJsonPrimitive().isString()) {
                return null;
            }
            String name = obj.get("name").getAsString().trim();
            if (name.isEmpty()) return null;

            String gender = "";
            if (obj.has("gender") && !obj.get("gender").isJsonNull()) {
                if (!obj.get("gender").isJsonPrimitive()
                        || !obj.get("gender").getAsJsonPrimitive().isString()) {
                    return null;
                }
                gender = obj.get("gender").getAsString().trim();
            }

            List<String> numbers = readStringArray(obj, "numbers");
            List<String> addresses = readStringArray(obj, "addresses");
            List<String> emails = readStringArray(obj, "emails");
            List<String> tags = readStringArray(obj, "tags");
            if (numbers == null || addresses == null || emails == null || tags == null) return null;

            // 兼容旧版 { "name": "...", "number": "..." } 格式
            if (numbers.isEmpty() && obj.has("number") && !obj.get("number").isJsonNull()) {
                if (!obj.get("number").isJsonPrimitive()
                        || !obj.get("number").getAsJsonPrimitive().isString()) {
                    return null;
                }
                String legacy = obj.get("number").getAsString().trim();
                if (!legacy.isEmpty()) numbers.add(legacy);
            }

            result.add(new Contact(name, gender, numbers, addresses, emails, tags));
        }
        return result;
    }

    private static List<String> readStringArray(JsonObject obj, String field) {
        List<String> list = new ArrayList<>();
        if (!obj.has(field) || obj.get(field).isJsonNull()) return list;
        JsonElement el = obj.get(field);
        if (!el.isJsonArray()) return null;
        for (JsonElement item : el.getAsJsonArray()) {
            if (item == null || !item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) return null;
            String value = item.getAsString().trim();
            if (!value.isEmpty()) list.add(value);
        }
        return list;
    }

    /* ===================== vCard 解析 ===================== */

    /** 解析 vCard 文件；没有完整卡片或缺少姓名时返回 null。支持 vCard 2.1 的 QP 中文编码。 */
    private static List<Contact> parseVCard(String text) {
        if (text == null || text.isBlank()) return null;
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        // quoted-printable 软换行（行末 = 表示下一行继续）
        normalized = normalized.replaceAll("=\\n", "");

        List<String> lines = new ArrayList<>();
        for (String raw : normalized.split("\n", -1)) {
            if (raw.isEmpty()) continue;
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && !lines.isEmpty()) {
                int last = lines.size() - 1;
                lines.set(last, lines.get(last) + raw.substring(1));
            } else {
                lines.add(raw);
            }
        }

        List<Contact> result = new ArrayList<>();
        boolean inCard = false;
        boolean sawCard = false;
        String fn = "";
        String nValue = "";
        String gender = "";
        LinkedHashSet<String> numbers = new LinkedHashSet<>();
        LinkedHashSet<String> addresses = new LinkedHashSet<>();
        LinkedHashSet<String> emails = new LinkedHashSet<>();
        LinkedHashSet<String> tags = new LinkedHashSet<>();

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;
            String upper = line.toUpperCase(Locale.ROOT);
            if (upper.equals("BEGIN:VCARD")) {
                if (inCard) return null;
                inCard = true;
                sawCard = true;
                fn = "";
                nValue = "";
                gender = "";
                numbers.clear();
                addresses.clear();
                emails.clear();
                tags.clear();
                continue;
            }
            if (upper.equals("END:VCARD")) {
                if (!inCard) return null;
                String name = !fn.isBlank() ? fn : nameFromN(nValue);
                if (name == null || name.isBlank()) return null;
                result.add(new Contact(name, gender,
                        new ArrayList<>(numbers),
                        new ArrayList<>(addresses),
                        new ArrayList<>(emails),
                        new ArrayList<>(tags)));
                inCard = false;
                continue;
            }
            if (!inCard) continue;

            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String head = line.substring(0, colon);
            String rawValue = line.substring(colon + 1);
            String prop = head.split(";")[0].trim().toUpperCase(Locale.ROOT);
            int dot = prop.lastIndexOf('.');
            if (dot >= 0) prop = prop.substring(dot + 1);
            boolean quotedPrintable = head.toUpperCase(Locale.ROOT).contains("ENCODING=QUOTED-PRINTABLE");
            String value = quotedPrintable ? decodeQuotedPrintable(rawValue) : rawValue;

            switch (prop) {
                case "FN":
                    fn = unescapeVCard(value).trim();
                    break;
                case "N":
                    nValue = value;
                    break;
                case "TEL": {
                    String v = unescapeVCard(value).trim();
                    if (!v.isEmpty()) numbers.add(v);
                    break;
                }
                case "EMAIL": {
                    String v = unescapeVCard(value).trim();
                    if (!v.isEmpty()) emails.add(v);
                    break;
                }
                case "ADR": {
                    String v = parseVCardAddress(value);
                    if (!v.isEmpty()) addresses.add(v);
                    break;
                }
                case "CATEGORIES": {
                    for (String part : splitVCardEscaped(value, ',')) {
                        String t = unescapeVCard(part).trim();
                        if (!t.isEmpty()) tags.add(t);
                    }
                    break;
                }
                case "X-GENDER":
                case "GENDER": {
                    String g = unescapeVCard(value).trim();
                    if (!g.isEmpty()) {
                        if (g.equalsIgnoreCase("M")) g = "男";
                        else if (g.equalsIgnoreCase("F")) g = "女";
                        gender = g;
                    }
                    break;
                }
                default:
                    break;
            }
        }
        if (inCard || !sawCard || result.isEmpty()) return null;
        return result;
    }

    private static String nameFromN(String raw) {
        StringBuilder out = new StringBuilder();
        for (String part : splitVCardEscaped(raw == null ? "" : raw, ';')) {
            String value = unescapeVCard(part).trim();
            if (!value.isEmpty()) out.append(value);
        }
        return out.toString().trim();
    }

    private static String parseVCardAddress(String raw) {
        StringBuilder out = new StringBuilder();
        for (String part : splitVCardEscaped(raw == null ? "" : raw, ';')) {
            String value = unescapeVCard(part).trim();
            if (!value.isEmpty()) {
                if (out.length() > 0) out.append(' ');
                out.append(value);
            }
        }
        return out.toString().trim();
    }

    private static List<String> splitVCardEscaped(String s, char delimiter) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean escaping = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (escaping) {
                current.append('\\').append(c);
                escaping = false;
            } else if (c == '\\') {
                escaping = true;
            } else if (c == delimiter) {
                out.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (escaping) current.append('\\');
        out.add(current.toString());
        return out;
    }

    private static String unescapeVCard(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'n' || next == 'N') out.append('\n');
                else out.append(next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static String decodeQuotedPrintable(String value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '=') {
                if (i + 2 < value.length() && isHex(value.charAt(i + 1)) && isHex(value.charAt(i + 2))) {
                    out.write((hexValue(value.charAt(i + 1)) << 4) | hexValue(value.charAt(i + 2)));
                    i += 2;
                } else if (i == value.length() - 1) {
                    // 行末软换行符，忽略
                } else {
                    out.write('=');
                }
            } else if (c < 0x80) {
                out.write(c);
            } else {
                byte[] bytes = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                out.write(bytes, 0, bytes.length);
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static boolean isHex(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private static int hexValue(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        return c - 'A' + 10;
    }

    /* ===================== 右键菜单 / 删除确认 ===================== */

    private void showContactContextMenu(Contact contact, double screenX, double screenY) {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("contact-menu");

        MenuItem editItem = new MenuItem("修改");
        editItem.setOnAction(e -> showEditDialog(contact));

        MenuItem addToItem = new MenuItem("添加到");
        addToItem.setOnAction(e -> showAddToTagDialog(contact));

        MenuItem deleteItem = new MenuItem("删除");
        deleteItem.getStyleClass().add("danger-menu-item");
        deleteItem.setOnAction(e -> confirmDelete(contact));

        menu.getItems().addAll(editItem, addToItem);
        List<ContactAction> actions = pluginManager.actions();
        if (!actions.isEmpty()) {
            menu.getItems().add(new SeparatorMenuItem());
            for (ContactAction action : actions) {
                MenuItem actionItem = new MenuItem(action.displayName());
                actionItem.setOnAction(e -> executeContactAction(action, contact));
                menu.getItems().add(actionItem);
            }
            menu.getItems().add(new SeparatorMenuItem());
        }
        menu.getItems().add(deleteItem);
        if (contactMenu != null && contactMenu.isShowing()) {
            contactMenu.hide();
        }
        contactMenu = menu;
        menu.setOnHidden(e -> {
            if (contactMenu == menu) contactMenu = null;
        });
        menu.show(table, screenX, screenY);
        if (stylesheetUrl != null && menu.getScene() != null) {
            menu.getScene().getStylesheets().add(stylesheetUrl);
            if (themeStylesheetUrl != null) {
                menu.getScene().getStylesheets().add(themeStylesheetUrl);
            }
        }
        if (menu.getScene() != null) {
            menu.getScene().addEventFilter(MouseEvent.MOUSE_MOVED,
                    e -> checkContactMenuHover(e.getScreenX(), e.getScreenY()));
        }
    }

    private void executeContactAction(ContactAction action, Contact contact) {
        try {
            action.execute(contact);
        } catch (Exception ex) {
            Alert error = new Alert(Alert.AlertType.ERROR,
                    "插件动作执行失败：" + action.displayName() + "\n" + shortMessage(ex));
            styleDialog(error);
            error.showAndWait();
        }
    }

    /** 鼠标离开右键菜单范围超过 10px 后收起菜单。 */
    private void checkContactMenuHover(double screenX, double screenY) {
        if (contactMenu == null || !contactMenu.isShowing()) return;
        double margin = 10;
        double left = contactMenu.getX() - margin;
        double top = contactMenu.getY() - margin;
        double right = contactMenu.getX() + contactMenu.getWidth() + margin;
        double bottom = contactMenu.getY() + contactMenu.getHeight() + margin;
        if (screenX < left || screenX > right || screenY < top || screenY > bottom) {
            contactMenu.hide();
        }
    }

    private void confirmDelete(Contact selected) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        styleDialog(confirm);
        confirm.setTitle("删除联系人");
        confirm.setHeaderText(null);
        confirm.setContentText("确定要删除“" + selected.name() + "”吗？");
        ButtonType deleteType = new ButtonType("删除", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        confirm.getButtonTypes().setAll(cancelType, deleteType);
        confirm.getDialogPane().lookupButton(deleteType).getStyleClass().add("btn-danger");
        confirm.getDialogPane().lookupButton(cancelType).getStyleClass().add("btn-ghost");
        confirm.showAndWait().ifPresent(result -> {
            if (result == deleteType) {
                service.remove(selected);
                refreshTable(searchField.getText());
            }
        });
    }

    /* ===================== 标签弹窗 ===================== */

    private void showAddToTagDialog(Contact contact) {
        Dialog<List<String>> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle("添加到");
        dialog.setHeaderText("给“" + (contact.name().isBlank() ? "未命名" : contact.name()) + "”添加标签");

        TextArea tagArea = new TextArea(String.join("\n", contact.tags()));
        tagArea.setPromptText("每行一个标签；也可以直接输入新标签");
        tagArea.setPrefRowCount(5);
        tagArea.setPrefHeight(120);
        tagArea.setWrapText(false);
        tagArea.getStyleClass().add("form-field");

        LinkedHashSet<String> allTags = new LinkedHashSet<>();
        for (Contact c : service.getContacts()) {
            for (String tag : c.tags()) {
                if (!tag.isBlank()) allTags.add(tag);
            }
        }

        FlowPane tagButtons = new FlowPane(8, 8);
        tagButtons.getStyleClass().add("tag-option-pane");
        if (allTags.isEmpty()) {
            Label none = new Label("暂无已有标签");
            none.getStyleClass().add("tag-empty");
            tagButtons.getChildren().add(none);
        } else {
            for (String tag : allTags) {
                Button button = new Button(tag);
                button.getStyleClass().add("tag-option-button");
                button.setOnAction(e -> appendTagLine(tagArea, tag));
                tagButtons.getChildren().add(button);
            }
        }

        ScrollPane scroll = new ScrollPane(tagButtons);
        scroll.getStyleClass().add("tag-option-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setPrefViewportHeight(140);

        VBox content = new VBox(8,
                fieldLabel("已有标签（点击按钮添加到下面的编辑框）"),
                scroll,
                fieldLabel("标签（每行一个，可自行输入）"),
                tagArea);
        content.getStyleClass().add("dialog-form");
        dialog.getDialogPane().setContent(content);

        ButtonType okType = new ButtonType("确定", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(cancelType, okType);
        Node okButton = dialog.getDialogPane().lookupButton(okType);
        okButton.getStyleClass().add("btn-primary");
        dialog.getDialogPane().lookupButton(cancelType).getStyleClass().add("btn-ghost");
        ((Button) okButton).setDefaultButton(true);

        dialog.setResultConverter(btn -> btn == okType ? parseValues(tagArea.getText()) : null);
        dialog.showAndWait().ifPresent(tags -> {
            Contact updated = new Contact(
                    contact.name(), contact.gender(),
                    contact.numbers(), contact.addresses(), contact.emails(), tags);
            if (service.update(contact, updated)) {
                refreshTable(searchField.getText());
            }
        });
    }

    private static void appendTagLine(TextArea area, String tag) {
        String text = area.getText() == null ? "" : area.getText();
        for (String line : text.split("\\R", -1)) {
            if (line.trim().equals(tag)) return;
        }
        if (!text.isEmpty() && !text.endsWith("\n") && !text.endsWith("\r")) {
            area.appendText("\n");
        }
        area.appendText(tag);
        area.positionCaret(area.getText().length());
        area.requestFocus();
    }

    private void showTagsDialog(Contact contact) {
        Dialog<Void> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle("标签");
        dialog.setHeaderText(null);
        dialog.setResizable(false);

        GridPane grid = new GridPane();
        grid.setPrefSize(420, 320);
        RowConstraints topRow = new RowConstraints();
        topRow.setPercentHeight(20);
        RowConstraints bottomRow = new RowConstraints();
        bottomRow.setPercentHeight(80);
        grid.getRowConstraints().addAll(topRow, bottomRow);

        Label nameLabel = new Label(contact.name().isBlank() ? "未命名" : contact.name());
        nameLabel.getStyleClass().add("tag-dialog-name");
        Label genderLabel = new Label("性别：" + (contact.gender().isBlank() ? "未填写" : contact.gender()));
        genderLabel.getStyleClass().add("tag-dialog-gender");
        VBox topBox = new VBox(4, nameLabel, genderLabel);
        topBox.setAlignment(Pos.CENTER_LEFT);
        topBox.getStyleClass().add("tag-dialog-top");

        Label heading = new Label("全部标签");
        heading.getStyleClass().add("tag-dialog-heading");
        FlowPane chips = new FlowPane(8, 8);
        if (contact.tags().isEmpty()) {
            Label none = new Label("暂无标签");
            none.getStyleClass().add("tag-empty");
            chips.getChildren().add(none);
        } else {
            for (String tag : contact.tags()) {
                Label chip = new Label(tag);
                chip.getStyleClass().add("tag-chip");
                chips.getChildren().add(chip);
            }
        }
        VBox bottomBox = new VBox(10, heading, chips);
        bottomBox.getStyleClass().add("tag-dialog-bottom");

        grid.add(topBox, 0, 0);
        grid.add(bottomBox, 0, 1);
        dialog.getDialogPane().setContent(grid);

        ButtonType closeType = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(closeType);
        dialog.getDialogPane().lookupButton(closeType).getStyleClass().add("btn-primary");
        dialog.showAndWait();
    }

    /* ===================== 设置 / 主题 ===================== */

    private void loadThemeSettings() {
        Preferences prefs = Preferences.userNodeForPackage(App.class);
        try {
            try {
                themeMode = Theme.Mode.valueOf(prefs.get("themeMode", Theme.Mode.LIGHT.name()));
            } catch (Exception e) {
                themeMode = Theme.Mode.LIGHT;
            }
            customColors = Theme.defaultColors(false);
            String raw = prefs.get("themeColors", "");
            for (String pair : raw.split(";")) {
                int eq = pair.indexOf('=');
                if (eq <= 0) continue;
                try {
                    Theme.Part part = Theme.Part.valueOf(pair.substring(0, eq));
                    String color = pair.substring(eq + 1).trim();
                    Color.web(color);
                    customColors.put(part, color);
                } catch (Exception ignored) {
                    // 忽略损坏的颜色配置，使用默认浅色
                }
            }
            activeThemeKey = prefs.get("themePluginKey", "");
            if (activeThemeKey.isBlank()) activeThemeKey = null;
        } catch (Exception e) {
            themeMode = Theme.Mode.LIGHT;
            customColors = Theme.defaultColors(false);
            activeThemeKey = null;
        }
    }

    private void saveThemeSettings() {
        try {
            Preferences prefs = Preferences.userNodeForPackage(App.class);
            prefs.put("themeMode", themeMode.name());
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<Theme.Part, String> entry : customColors.entrySet()) {
                if (sb.length() > 0) sb.append(';');
                sb.append(entry.getKey().name()).append('=').append(entry.getValue());
            }
            prefs.put("themeColors", sb.toString());
            prefs.put("themePluginKey", activeThemeKey == null ? "" : activeThemeKey);
        } catch (Exception ignored) {
            // 偏好设置不可用时只保留本次运行内的主题状态
        }
    }

    private void applyCurrentTheme(boolean persist) {
        boolean systemDark = isSystemDark();
        lastSystemDark = systemDark;
        String css;
        PluginInfo themeInfo = null;
        ThemeVariant themeVariant = null;
        if (themeMode == Theme.Mode.PLUGIN) {
            themeInfo = findActiveThemeInfo();
            if (themeInfo != null) themeVariant = findActiveThemeVariant(themeInfo);
            if (themeInfo == null || themeVariant == null) {
                themeMode = Theme.Mode.LIGHT;
                activeThemeKey = null;
                currentColors = Theme.copyOf(Theme.defaultColors(false));
                css = "";
            } else {
                Map<Theme.Part, String> palette = Theme.defaultColors(themeVariant.dark());
                for (Map.Entry<Theme.Part, String> entry : themeVariant.colors().entrySet()) {
                    palette.put(entry.getKey(), entry.getValue());
                }
                currentColors = Theme.copyOf(palette);
                css = Theme.buildCss(currentColors) + "\n"
                        + (themeVariant.extraCss() == null ? "" : themeVariant.extraCss());
            }
        } else {
            boolean dark = themeMode == Theme.Mode.DARK
                    || (themeMode == Theme.Mode.SYSTEM && systemDark);
            activeThemeKey = null;
            currentColors = Theme.copyOf(
                    themeMode == Theme.Mode.CUSTOM ? customColors : Theme.defaultColors(dark));
            css = themeMode == Theme.Mode.LIGHT ? "" : Theme.buildCss(currentColors);
        }
        replaceThemeStylesheet(css);
        if (themeInfo != null && themeVariant != null) {
            activateThemePluginUi(themeInfo.theme(), themeVariant);
        } else {
            deactivateThemePluginUi();
        }
        updateSystemThemeTimer();
        if (persist) saveThemeSettings();
    }

    private PluginInfo findActiveThemeInfo() {
        if (activeThemeKey == null) return null;
        for (PluginInfo info : pluginManager.externalPlugins()) {
            if (!info.enabled() || info.theme() == null) continue;
            for (ThemeVariant variant : info.theme().themes()) {
                if ((info.id() + ":" + variant.id()).equals(activeThemeKey)) return info;
            }
        }
        return null;
    }

    private ThemeVariant findActiveThemeVariant(PluginInfo info) {
        for (ThemeVariant variant : info.theme().themes()) {
            if ((info.id() + ":" + variant.id()).equals(activeThemeKey)) return variant;
        }
        return null;
    }

    private void applyPluginTheme(PluginInfo info, ThemeVariant variant) {
        themeMode = Theme.Mode.PLUGIN;
        activeThemeKey = info.id() + ":" + variant.id();
        applyCurrentTheme(true);
    }

    private void activateThemePluginUi(ThemePlugin plugin, ThemeVariant variant) {
        if (activeThemePlugin != plugin) {
            deactivateThemePluginUi();
            activeThemePlugin = plugin;
            try {
                Node background = plugin.createBackgroundLayer();
                if (background != null) {
                    background.setMouseTransparent(true);
                    pluginBackgroundLayer = background;
                }
                Node foreground = plugin.createForegroundLayer();
                if (foreground != null) {
                    foreground.setMouseTransparent(true);
                    pluginForegroundLayer = foreground;
                }
            } catch (Exception ex) {
                System.err.println("Theme plugin UI layer failed: " + ex.getMessage());
            }
            attachPluginLayers();
        }
        try {
            plugin.onVariantSelected(variant);
        } catch (Exception ex) {
            System.err.println("Theme plugin activation failed: " + ex.getMessage());
        }
        updatePluginMainActions();
    }

    private void attachPluginLayers() {
        if (mainRoot == null) return;
        if (pluginBackgroundLayer != null && !mainRoot.getChildren().contains(pluginBackgroundLayer)) {
            mainRoot.getChildren().add(0, pluginBackgroundLayer);
        }
        if (pluginForegroundLayer != null && !mainRoot.getChildren().contains(pluginForegroundLayer)) {
            mainRoot.getChildren().add(pluginForegroundLayer);
        }
    }

    private void deactivateThemePluginUi() {
        if (activeThemePlugin != null) {
            try {
                activeThemePlugin.onDeactivated();
            } catch (Exception ex) {
                System.err.println("Theme plugin deactivation failed: " + ex.getMessage());
            }
        }
        if (mainRoot != null) {
            if (pluginBackgroundLayer != null) mainRoot.getChildren().remove(pluginBackgroundLayer);
            if (pluginForegroundLayer != null) mainRoot.getChildren().remove(pluginForegroundLayer);
        }
        activeThemePlugin = null;
        pluginBackgroundLayer = null;
        pluginForegroundLayer = null;
        updatePluginMainActions();
    }

    private void updatePluginMainActions() {
        if (mainActionRow != null) mainActionRow.getChildren().removeAll(pluginActionButtons);
        pluginActionButtons.clear();
        if (mainActionRow == null || refreshBtn == null) return;
        List<MainAction> actions = new ArrayList<>();
        if (activeThemePlugin != null) actions.addAll(activeThemePlugin.mainActions());
        if (pluginManager != null) {
            for (PluginInfo info : pluginManager.allPlugins()) {
                if (info.enabled() && info.ui() != null) actions.addAll(info.ui().mainActions());
            }
        }
        int insertAt = mainActionRow.getChildren().indexOf(refreshBtn) + 1;
        for (MainAction action : actions) {
            Button button = new Button(action.title());
            button.getStyleClass().add("btn-ghost");
            if (action.visible() != null) {
                button.visibleProperty().bind(action.visible());
                button.managedProperty().bind(action.visible());
            }
            button.setOnAction(e -> action.onAction().run());
            if (insertAt >= 0 && insertAt <= mainActionRow.getChildren().size()) {
                mainActionRow.getChildren().add(insertAt++, button);
            } else {
                mainActionRow.getChildren().add(button);
            }
            pluginActionButtons.add(button);
        }
    }

    private void replaceThemeStylesheet(String css) {
        try {
            Path newPath = Files.createTempFile("conck-theme-", ".css");
            Files.writeString(newPath, css, StandardCharsets.UTF_8);
            newPath.toFile().deleteOnExit();
            String newUrl = newPath.toUri().toString();
            String oldUrl = themeStylesheetUrl;
            Path oldPath = themeStylesheetPath;
            themeStylesheetUrl = newUrl;
            themeStylesheetPath = newPath;

            if (oldUrl != null) {
                for (Window window : Window.getWindows()) {
                    Scene s = window.getScene();
                    if (s == null) continue;
                    replaceSheet(s.getStylesheets(), oldUrl, newUrl);
                    if (s.getRoot() != null) {
                        // 主题样式统一放在 Scene 上；之前版本可能把旧主题 URL 也加到过 root 上，
                        // 这里只清理旧 URL，不能再往 root 加新主题，否则会覆盖主题插件自己的 CSS。
                        s.getRoot().getStylesheets().remove(oldUrl);
                    }
                }
                if (oldPath != null) {
                    try {
                        Files.deleteIfExists(oldPath);
                    } catch (IOException ignored) {
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Failed to apply theme: " + e.getMessage());
        }
    }

    private static void replaceSheet(ObservableList<String> sheets, String oldUrl, String newUrl) {
        sheets.remove(oldUrl);
        if (newUrl != null && !sheets.contains(newUrl)) sheets.add(newUrl);
    }

    private void updateSystemThemeTimer() {
        if (themeMode != Theme.Mode.SYSTEM) {
            if (systemThemeTimer != null) systemThemeTimer.stop();
            return;
        }
        if (systemThemeTimer == null) {
            systemThemeTimer = new Timeline(new KeyFrame(Duration.seconds(3), e -> {
                if (themeMode != Theme.Mode.SYSTEM) return;
                boolean dark = isSystemDark();
                if (lastSystemDark == null || lastSystemDark != dark) {
                    applyCurrentTheme(false);
                }
            }));
            systemThemeTimer.setCycleCount(Timeline.INDEFINITE);
        }
        if (systemThemeTimer.getStatus() != javafx.animation.Animation.Status.RUNNING) {
            systemThemeTimer.play();
        }
    }

    /** 读取 Windows 的“应用模式”是深色还是浅色；其他系统暂时按浅色处理。 */
    private static boolean isSystemDark() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) return false;
        try {
            Process process = new ProcessBuilder(
                    "reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme")
                    .redirectErrorStream(true)
                    .start();
            byte[] bytes = process.getInputStream().readAllBytes();
            process.waitFor(2, TimeUnit.SECONDS);
            String output = new String(bytes, StandardCharsets.ISO_8859_1);
            Matcher matcher = Pattern.compile("AppsUseLightTheme\\s+REG_DWORD\\s+0x([0-9a-fA-F]+)")
                    .matcher(output);
            if (matcher.find()) {
                return Integer.parseInt(matcher.group(1), 16) == 0;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private void showSettingsDialog() {
        Dialog<Void> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle("设置");
        dialog.setHeaderText(null);
        dialog.setResizable(false);
        dialog.getDialogPane().setPrefWidth(560);

        GridPane grid = new GridPane();
        grid.setPrefWidth(540);
        grid.setPrefHeight(440);
        grid.setHgap(12);
        grid.getStyleClass().add("settings-grid");
        ColumnConstraints leftCol = new ColumnConstraints();
        leftCol.setPercentWidth(25);
        ColumnConstraints rightCol = new ColumnConstraints();
        rightCol.setPercentWidth(75);
        grid.getColumnConstraints().addAll(leftCol, rightCol);

        VBox side = new VBox(4);
        side.getStyleClass().add("settings-sidebar");
        Button themeNav = settingsNavButton("主题");
        Button pluginNav = settingsNavButton("插件");
        side.getChildren().addAll(themeNav, pluginNav);
        List<Button> navButtons = new ArrayList<>(List.of(themeNav, pluginNav));

        VBox panel = new VBox(14);
        panel.getStyleClass().add("settings-panel");
        buildThemePanel(panel);
        selectSettingsNav(themeNav, navButtons.toArray(new Button[0]));
        themeNav.setOnAction(e -> {
            selectSettingsNav(themeNav, navButtons.toArray(new Button[0]));
            buildThemePanel(panel);
        });
        pluginNav.setOnAction(e -> {
            selectSettingsNav(pluginNav, navButtons.toArray(new Button[0]));
            buildPluginPanel(panel);
        });

        for (PluginInfo info : pluginManager.externalPlugins()) {
            if (!info.enabled()) continue;
            List<SettingsSection> sections = null;
            try {
                if (info.ui() != null) {
                    sections = info.ui().settingsSections();
                } else if (info.theme() != null && info.theme() instanceof SettingsSectionProvider provider) {
                    sections = provider.settingsSections();
                }
            } catch (Exception ex) {
                continue;
            }
            if (sections == null) continue;
            for (SettingsSection section : sections) {
                Button sectionButton = settingsNavButton(section.title());
                side.getChildren().add(sectionButton);
                navButtons.add(sectionButton);
                sectionButton.setOnAction(e -> {
                    selectSettingsNav(sectionButton, navButtons.toArray(new Button[0]));
                    showSettingsSection(panel, section);
                });
            }
        }

        grid.add(side, 0, 0);
        grid.add(panel, 1, 0);
        dialog.getDialogPane().setContent(grid);

        ButtonType closeType = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(closeType);
        dialog.getDialogPane().lookupButton(closeType).getStyleClass().add("btn-primary");
        dialog.showAndWait();
    }

    private void showSettingsSection(VBox panel, SettingsSection section) {
        panel.getChildren().clear();
        try {
            Node content = section.contentFactory().get();
            if (content == null) {
                Label empty = new Label("该插件没有提供此设置页");
                empty.getStyleClass().add("tag-empty");
                panel.getChildren().add(empty);
            } else {
                panel.getChildren().add(content);
            }
        } catch (Exception ex) {
            Label error = new Label("插件设置页加载失败：" + shortMessage(ex));
            error.getStyleClass().add("tag-empty");
            panel.getChildren().add(error);
        }
    }

    private Button settingsNavButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("settings-nav-item");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        return button;
    }

    private void selectSettingsNav(Button selected, Button... all) {
        for (Button button : all) button.getStyleClass().remove("selected");
        if (!selected.getStyleClass().contains("selected")) selected.getStyleClass().add("selected");
    }

    private void buildThemePanel(VBox panel) {
        panel.getChildren().clear();
        Label heading = new Label("配色");
        heading.getStyleClass().add("settings-heading");

        HBox choices = new HBox(8);
        choices.setAlignment(Pos.CENTER_LEFT);
        Map<Theme.Mode, Button> buttons = new EnumMap<>(Theme.Mode.class);
        for (Theme.Mode mode : new Theme.Mode[]{
                Theme.Mode.LIGHT, Theme.Mode.DARK, Theme.Mode.SYSTEM, Theme.Mode.CUSTOM}) {
            Button button = new Button(mode.label());
            button.getStyleClass().add("theme-choice");
            button.setFocusTraversable(false);
            button.setOnAction(e -> {
                if (mode == Theme.Mode.CUSTOM) {
                    showCustomThemeDialog();
                } else {
                    themeMode = mode;
                    applyCurrentTheme(true);
                }
                buildThemePanel(panel);
            });
            buttons.put(mode, button);
            choices.getChildren().add(button);
        }

        Label hint = new Label("浅色 / 深色立即生效；跟随系统会读取 Windows 的应用主题；自定义可以逐项调整界面颜色。");
        hint.getStyleClass().add("settings-hint");
        hint.setWrapText(true);
        panel.getChildren().addAll(heading, choices, hint);
        refreshThemeChoiceButtons(buttons);

        List<PluginInfo> themeInfos = pluginManager.externalPlugins().stream()
                .filter(p -> p.enabled() && p.theme() != null)
                .toList();
        if (!themeInfos.isEmpty()) {
            Label pluginHeading = new Label("主题与UI插件");
            pluginHeading.getStyleClass().add("plugin-section-title");
            FlowPane pluginChoices = new FlowPane(8, 8);
            for (PluginInfo info : themeInfos) {
                for (ThemeVariant variant : info.theme().themes()) {
                    Button button = new Button(info.displayName() + " · " + variant.displayName());
                    button.getStyleClass().add("theme-choice");
                    button.setFocusTraversable(false);
                    String key = info.id() + ":" + variant.id();
                    if (themeMode == Theme.Mode.PLUGIN && key.equals(activeThemeKey)) {
                        button.getStyleClass().add("selected");
                    }
                    button.setOnAction(e -> {
                        applyPluginTheme(info, variant);
                        buildThemePanel(panel);
                    });
                    pluginChoices.getChildren().add(button);
                }
            }
            panel.getChildren().addAll(pluginHeading, pluginChoices);
        }
    }

    private void refreshThemeChoiceButtons(Map<Theme.Mode, Button> buttons) {
        for (Map.Entry<Theme.Mode, Button> entry : buttons.entrySet()) {
            entry.getValue().getStyleClass().remove("selected");
            if (entry.getKey() == themeMode) {
                entry.getValue().getStyleClass().add("selected");
            }
        }
    }

    /* ===================== 插件设置页 ===================== */

    private void buildPluginPanel(VBox panel) {
        panel.getChildren().clear();

        Label heading = new Label("插件");
        heading.getStyleClass().add("settings-heading");

        TextField pathField = new TextField();
        pathField.setPromptText("输入本地插件 .jar 路径，按回车导入");
        pathField.getStyleClass().add("form-field");
        HBox.setHgrow(pathField, Priority.ALWAYS);
        Button importButton = new Button("导入");
        importButton.getStyleClass().add("btn-secondary");
        importButton.setOnAction(e -> choosePluginFile(pathField, panel));
        pathField.setOnAction(e -> installPluginFromPath(pathField.getText(), panel));
        HBox importRow = new HBox(8, pathField, importButton);
        importRow.setAlignment(Pos.CENTER_LEFT);

        Label officialTitle = new Label("官方插件");
        officialTitle.getStyleClass().add("plugin-section-title");
        VBox officialRows = new VBox(2);
        for (PluginInfo info : pluginManager.officialPlugins()) {
            officialRows.getChildren().add(pluginRow(info));
        }

        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Button manageButton = new Button("管理插件");
        manageButton.getStyleClass().add("btn-ghost");
        manageButton.setOnAction(e -> {
            showManagePluginsDialog();
            buildPluginPanel(panel);
        });
        HBox manageRow = new HBox(gap, manageButton);
        manageRow.setAlignment(Pos.CENTER_RIGHT);

        Label unofficialTitle = new Label("非官方插件");
        unofficialTitle.getStyleClass().add("plugin-section-title");
        VBox unofficialRows = new VBox(2);
        List<PluginInfo> external = pluginManager.externalPlugins();
        if (external.isEmpty()) {
            Label empty = new Label("暂无非官方插件");
            empty.getStyleClass().add("tag-empty");
            empty.setPadding(new Insets(4, 0, 4, 0));
            unofficialRows.getChildren().add(empty);
        } else {
            for (PluginInfo info : external) unofficialRows.getChildren().add(pluginRow(info));
        }

        ScrollPane unofficialScroll = new ScrollPane(unofficialRows);
        unofficialScroll.getStyleClass().add("plugin-list-scroll");
        unofficialScroll.setFitToWidth(true);
        unofficialScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        unofficialScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        unofficialScroll.setPrefViewportHeight(110);

        panel.getChildren().addAll(
                heading, importRow,
                officialTitle, officialRows,
                manageRow,
                unofficialTitle, unofficialScroll);
    }

    private HBox pluginRow(PluginInfo info) {
        VBox texts = new VBox(1);
        Label name = new Label(info.displayName());
        name.getStyleClass().add("plugin-name");
        Label meta = new Label("id: " + info.id() + "  ·  " + extensionsText(info));
        meta.getStyleClass().add("plugin-meta");
        texts.getChildren().addAll(name, meta);
        HBox.setHgrow(texts, Priority.ALWAYS);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        StackPane toggle = createToggleSwitch(info.enabled(),
                enabled -> {
                    pluginManager.setEnabled(info, enabled);
                    if (info.isTheme()) applyCurrentTheme(true);
                    if (info.isUi()) updatePluginMainActions();
                });

        HBox row = new HBox(10, texts, spacer);
        ConfigurablePlugin configurable = configurableOf(info);
        if (configurable != null) {
            Button settingsButton = new Button("设置");
            settingsButton.getStyleClass().add("btn-ghost");
            settingsButton.setFocusTraversable(false);
            settingsButton.setOnAction(e -> showPluginSettingsDialog(info, configurable));
            row.getChildren().add(settingsButton);
        }
        row.getChildren().add(toggle);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("plugin-row");
        return row;
    }

    private static String extensionsText(PluginInfo info) {
        if (info.isAction()) return "右键动作";
        if (info.isUi()) return "独立界面扩展 · 设置页 / 主界面按钮";
        if (info.isTheme()) {
            return "主题与UI · " + info.theme().themes().size() + " 个主题";
        }
        List<String> parts = new ArrayList<>();
        for (String ext : info.format().extensions()) {
            String normalized = normalizeExtension(ext);
            if (!normalized.isBlank()) parts.add("." + normalized);
        }
        return String.join(" ", parts);
    }

    private static ConfigurablePlugin configurableOf(PluginInfo info) {
        Object implementation = info.implementation();
        return implementation instanceof ConfigurablePlugin configurable ? configurable : null;
    }

    private void showPluginSettingsDialog(PluginInfo info, ConfigurablePlugin configurable) {
        Dialog<Void> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle(info.displayName() + " · 设置");
        dialog.setHeaderText("插件设置 · " + info.displayName());
        dialog.getDialogPane().setPrefWidth(460);

        Node node;
        try {
            node = configurable.createSettingsPane();
        } catch (Exception ex) {
            node = new Label("插件设置加载失败：" + shortMessage(ex));
        }
        if (node == null) {
            Label empty = new Label("该插件没有提供设置界面");
            empty.getStyleClass().add("tag-empty");
            node = empty;
        }
        ScrollPane scroll = new ScrollPane(node);
        scroll.getStyleClass().add("plugin-settings-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportWidth(400);
        scroll.setPrefViewportHeight(320);
        dialog.getDialogPane().setContent(scroll);

        ButtonType closeType = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(closeType);
        dialog.getDialogPane().lookupButton(closeType).getStyleClass().add("btn-primary");
        dialog.showAndWait();
    }

    private StackPane createToggleSwitch(boolean initial, Consumer<Boolean> onToggle) {
        StackPane sw = new StackPane();
        sw.getStyleClass().add("toggle-switch");
        sw.setMinSize(40, 22);
        sw.setPrefSize(40, 22);
        sw.setMaxSize(40, 22);
        sw.setFocusTraversable(false);

        Region track = new Region();
        track.getStyleClass().add("toggle-track");
        track.setMinSize(40, 22);
        track.setPrefSize(40, 22);
        track.setMaxSize(40, 22);
        Region thumb = new Region();
        thumb.getStyleClass().add("toggle-thumb");
        thumb.setMinSize(16, 16);
        thumb.setPrefSize(16, 16);
        thumb.setMaxSize(16, 16);
        sw.getChildren().addAll(track, thumb);
        if (initial) sw.getStyleClass().add("on");
        alignToggleThumb(sw, thumb, initial);

        sw.setOnMouseClicked(event -> {
            boolean on = !sw.getStyleClass().contains("on");
            sw.getStyleClass().remove("on");
            if (on) sw.getStyleClass().add("on");
            alignToggleThumb(sw, thumb, on);
            if (onToggle != null) onToggle.accept(on);
        });
        return sw;
    }

    private static void alignToggleThumb(StackPane sw, Region thumb, boolean on) {
        StackPane.setAlignment(thumb, on ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        StackPane.setMargin(thumb, new Insets(0, 3, 0, 3));
    }

    private void choosePluginFile(TextField pathField, VBox panel) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("选择插件");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Conck 插件 (*.jar)", "*.jar"));
        File file = chooser.showOpenDialog(primaryStage);
        if (file == null) return;
        pathField.setText(file.getAbsolutePath());
        installPluginFromPath(file.getAbsolutePath(), panel);
    }

    private void installPluginFromPath(String rawPath, VBox panel) {
        String path = rawPath == null ? "" : rawPath.trim();
        if (path.length() >= 2 && path.startsWith("\"") && path.endsWith("\"")) {
            path = path.substring(1, path.length() - 1);
        }
        if (path.isEmpty()) {
            Alert warning = new Alert(Alert.AlertType.WARNING,
                    "请输入插件文件的本地路径，或点击“导入”选择文件。");
            styleDialog(warning);
            warning.showAndWait();
            return;
        }
        try {
            List<PluginInfo> installed = pluginManager.installPlugin(Path.of(path));
            List<String> names = installed.stream().map(PluginInfo::displayName).toList();
            Alert success = new Alert(Alert.AlertType.INFORMATION,
                    "插件导入成功：" + String.join("、", names));
            styleDialog(success);
            success.showAndWait();
            buildPluginPanel(panel);
        } catch (Exception ex) {
            Alert error = new Alert(Alert.AlertType.ERROR, "插件导入失败：" + shortMessage(ex));
            styleDialog(error);
            error.showAndWait();
        }
    }

    private void showManagePluginsDialog() {
        Dialog<Void> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle("管理插件");
        dialog.setHeaderText("非官方插件");
        dialog.getDialogPane().setPrefWidth(480);

        VBox list = new VBox(4);
        list.getStyleClass().add("plugin-manage-list");
        buildManageRows(list);
        ScrollPane scroll = new ScrollPane(list);
        scroll.getStyleClass().add("plugin-manage-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportWidth(420);
        scroll.setPrefViewportHeight(320);
        dialog.getDialogPane().setContent(scroll);

        ButtonType closeType = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(closeType);
        dialog.getDialogPane().lookupButton(closeType).getStyleClass().add("btn-primary");
        dialog.showAndWait();
    }

    private void buildManageRows(VBox list) {
        list.getChildren().clear();
        List<PluginInfo> external = pluginManager.externalPlugins();
        if (external.isEmpty()) {
            Label empty = new Label("暂无非官方插件");
            empty.getStyleClass().add("tag-empty");
            empty.setPadding(new Insets(8));
            list.getChildren().add(empty);
            return;
        }

        for (PluginInfo info : external) {
            VBox texts = new VBox(1);
            Label name = new Label(info.displayName());
            name.getStyleClass().add("plugin-name");
            Label meta = new Label("id: " + info.id() + "  ·  " + extensionsText(info));
            meta.getStyleClass().add("plugin-meta");
            texts.getChildren().addAll(name, meta);
            HBox.setHgrow(texts, Priority.ALWAYS);

            Button enableButton = new Button();
            enableButton.getStyleClass().addAll("plugin-action-button", "plugin-enable-button");
            updatePluginEnableButton(enableButton, info);
            enableButton.setOnAction(e -> {
                boolean next = !pluginManager.isEnabled(info);
                pluginManager.setEnabled(info, next);
                updatePluginEnableButton(enableButton, info);
                if (info.isTheme()) applyCurrentTheme(true);
                if (info.isUi()) updatePluginMainActions();
            });

            Button deleteButton = new Button();
            deleteButton.getStyleClass().addAll("plugin-action-button", "plugin-delete-button");
            deleteButton.setGraphic(pluginTrashIcon());
            deleteButton.setTooltip(new Tooltip("删除插件"));
            deleteButton.setOnAction(e -> {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "确定要删除插件“" + info.displayName() + "”吗？");
                styleDialog(confirm);
                confirm.setTitle("删除插件");
                confirm.setHeaderText(null);
                ButtonType deleteType = new ButtonType("删除", ButtonBar.ButtonData.OK_DONE);
                ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
                confirm.getButtonTypes().setAll(cancelType, deleteType);
                confirm.getDialogPane().lookupButton(deleteType).getStyleClass().add("btn-danger");
                confirm.getDialogPane().lookupButton(cancelType).getStyleClass().add("btn-ghost");
                confirm.showAndWait().ifPresent(result -> {
                    if (result == deleteType) {
                        try {
                            pluginManager.removeExternalPlugin(info);
                            buildManageRows(list);
                            if (info.isTheme()) applyCurrentTheme(true);
                            if (info.isUi()) updatePluginMainActions();
                        } catch (Exception ex) {
                            Alert error = new Alert(Alert.AlertType.ERROR,
                                    "删除插件失败：" + shortMessage(ex));
                            styleDialog(error);
                            error.showAndWait();
                        }
                    }
                });
            });

            HBox row = new HBox(10, texts, enableButton, deleteButton);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("plugin-row");
            list.getChildren().add(row);
        }
    }

    private void updatePluginEnableButton(Button button, PluginInfo info) {
        boolean enabled = pluginManager.isEnabled(info);
        button.setGraphic(enabled ? pluginCircleIcon(false) : pluginCircleIcon(true));
        button.setTooltip(new Tooltip(enabled ? "已启用，点击禁用" : "已禁用，点击启用"));
    }

    private static Node pluginCircleIcon(boolean plus) {
        Circle circle = new Circle(9);
        circle.getStyleClass().add("plugin-icon-circle");
        Line horizontal = new Line(-4, 0, 4, 0);
        horizontal.getStyleClass().add("plugin-icon-line");
        Group group = new Group(circle, horizontal);
        if (plus) {
            Line vertical = new Line(0, -4, 0, 4);
            vertical.getStyleClass().add("plugin-icon-line");
            group.getChildren().add(vertical);
        }
        return group;
    }

    private static Node pluginTrashIcon() {
        SVGPath path = new SVGPath();
        path.setContent("M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM8 9h8v10H8V9zm7.5-5l-1-1h-5l-1 1H5v2h14V4h-3.5z");
        path.getStyleClass().add("plugin-icon-svg");
        path.setScaleX(0.85);
        path.setScaleY(0.85);
        return path;
    }

    private void showCustomThemeDialog() {
        Dialog<Map<Theme.Part, String>> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle("自定义");
        dialog.setHeaderText("自定义配色");
        dialog.getDialogPane().setPrefWidth(460);

        Map<Theme.Part, String> initial = Theme.copyOf(currentColors);
        VBox rows = new VBox(8);
        rows.getStyleClass().add("theme-color-list");
        Map<Theme.Part, ColorPicker> pickers = new EnumMap<>(Theme.Part.class);
        for (Theme.Part part : Theme.Part.values()) {
            Label label = new Label(part.label());
            label.getStyleClass().add("theme-color-label");
            label.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(label, Priority.ALWAYS);
            ColorPicker picker = new ColorPicker(Color.web(initial.get(part)));
            picker.getStyleClass().add("theme-color-picker");
            picker.setPrefWidth(150);
            pickers.put(part, picker);
            HBox row = new HBox(12, label, picker);
            row.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(rows);
        scroll.getStyleClass().add("theme-custom-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportHeight(360);
        dialog.getDialogPane().setContent(scroll);

        ButtonType okType = new ButtonType("应用", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(cancelType, okType);
        Node okButton = dialog.getDialogPane().lookupButton(okType);
        okButton.getStyleClass().add("btn-primary");
        dialog.getDialogPane().lookupButton(cancelType).getStyleClass().add("btn-ghost");
        ((Button) okButton).setDefaultButton(true);

        dialog.setResultConverter(btn -> {
            if (btn != okType) return null;
            Map<Theme.Part, String> colors = new EnumMap<>(Theme.Part.class);
            for (Map.Entry<Theme.Part, ColorPicker> entry : pickers.entrySet()) {
                colors.put(entry.getKey(), toHex(entry.getValue().getValue()));
            }
            return colors;
        });

        dialog.showAndWait().ifPresent(colors -> {
            customColors = Theme.copyOf(colors);
            themeMode = Theme.Mode.CUSTOM;
            applyCurrentTheme(true);
        });
    }

    private static String toHex(Color color) {
        return String.format("#%02x%02x%02x",
                Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255),
                Math.round(color.getBlue() * 255));
    }

    /* ===================== 添加 / 编辑表单 ===================== */

    private void styleDialog(Dialog<?> dialog) {
        dialog.initOwner(primaryStage);
        DialogPane pane = dialog.getDialogPane();
        pane.getStyleClass().add("app-dialog");
        pane.setPrefWidth(440);
        if (stylesheetUrl != null) {
            pane.getStylesheets().add(stylesheetUrl);
        }
        if (themeStylesheetUrl != null) {
            pane.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene != null && themeStylesheetUrl != null
                        && !newScene.getStylesheets().contains(themeStylesheetUrl)) {
                    newScene.getStylesheets().add(themeStylesheetUrl);
                }
            });
            if (pane.getScene() != null) {
                pane.getScene().getStylesheets().add(themeStylesheetUrl);
            }
        }
        if (dialog instanceof Alert) {
            ((Alert) dialog).setHeaderText(null);
        }
    }

    private Label fieldLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("form-label");
        return label;
    }

    private TextField field(String prompt, String value) {
        TextField field = new TextField(value == null ? "" : value);
        field.setPromptText(prompt);
        field.getStyleClass().add("form-field");
        return field;
    }

    private TextArea area(String prompt, List<String> values) {
        TextArea area = new TextArea();
        area.setPromptText(prompt);
        if (values != null) {
            area.setText(String.join("\n", values));
        }
        area.setPrefRowCount(2);
        area.setPrefHeight(54);
        area.setWrapText(false);
        area.getStyleClass().add("form-field");
        return area;
    }

    private GridPane formGrid(TextField nameField, TextField genderField,
                              TextArea numbersArea, TextArea addressesArea,
                              TextArea emailsArea, TextArea tagsArea) {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(8);
        grid.getStyleClass().add("dialog-form");

        ColumnConstraints labelCol = new ColumnConstraints();
        labelCol.setMinWidth(64);
        labelCol.setPrefWidth(64);
        labelCol.setHalignment(HPos.LEFT);
        ColumnConstraints fieldCol = new ColumnConstraints();
        fieldCol.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labelCol, fieldCol);

        int row = 0;
        grid.add(fieldLabel("姓名"), 0, row);
        grid.add(nameField, 1, row++);
        grid.add(fieldLabel("性别"), 0, row);
        grid.add(genderField, 1, row++);
        grid.add(fieldLabel("电话"), 0, row);
        grid.add(numbersArea, 1, row++);
        grid.add(fieldLabel("地址"), 0, row);
        grid.add(addressesArea, 1, row++);
        grid.add(fieldLabel("邮箱"), 0, row);
        grid.add(emailsArea, 1, row++);
        grid.add(fieldLabel("标签"), 0, row);
        grid.add(tagsArea, 1, row++);
        return grid;
    }

    private static List<String> parseValues(String text) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        if (text != null) {
            for (String line : text.split("\\R")) {
                String value = line.trim();
                if (!value.isEmpty()) values.add(value);
            }
        }
        return new ArrayList<>(values);
    }

    private Contact contactFromForm(TextField nameField, TextField genderField,
                                    TextArea numbersArea, TextArea addressesArea,
                                    TextArea emailsArea, TextArea tagsArea) {
        return new Contact(
                nameField.getText().trim(),
                genderField.getText().trim(),
                parseValues(numbersArea.getText()),
                parseValues(addressesArea.getText()),
                parseValues(emailsArea.getText()),
                parseValues(tagsArea.getText()));
    }

    private void refreshTable(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            tableData.setAll(service.getContacts());
        } else {
            tableData.setAll(service.search(keyword));
        }
        updateCount();
        refreshSidebar();
    }

    private void updateCount() {
        countLabel.setText(tableData.size() + " 位联系人");
    }

    /* ===================== 左侧 A-Z 索引侧边栏 ===================== */

    private void refreshSidebar() {
        if (sidebarItems == null) return;
        sidebarItems.getChildren().clear();

        List<Contact> sorted = new ArrayList<>(service.getContacts());
        sorted.sort((a, b) -> {
            char ga = PinyinSort.groupOf(a.name());
            char gb = PinyinSort.groupOf(b.name());
            int byGroup = PinyinSort.compareGroups(ga, gb);
            if (byGroup != 0) return byGroup;
            return PinyinSort.compareNames(a.name(), b.name());
        });

        if (sorted.isEmpty()) {
            Label empty = new Label("暂无联系人");
            empty.getStyleClass().add("sidebar-empty");
            sidebarItems.getChildren().add(empty);
            return;
        }

        char current = 0;
        for (Contact contact : sorted) {
            char group = PinyinSort.groupOf(contact.name());
            if (group != current) {
                current = group;
                Label letter = new Label(String.valueOf(group));
                letter.getStyleClass().add("sidebar-letter");
                sidebarItems.getChildren().add(letter);
            }
            String display = contact.name().isBlank() ? "未命名" : contact.name();
            Button item = new Button(display);
            item.getStyleClass().add("sidebar-item");
            item.setMaxWidth(Double.MAX_VALUE);
            item.setAlignment(Pos.CENTER_LEFT);
            item.setOnAction(e -> {
                int index = tableData.indexOf(contact);
                if (index >= 0) {
                    table.getSelectionModel().select(index);
                    table.scrollTo(index);
                }
                hideSidebar();
            });
            sidebarItems.getChildren().add(item);
        }
    }

    private void showSidebar() {
        if (sidebarShown) return;
        sidebarShown = true;
        sidebar.setVisible(true);
        sidebar.setMouseTransparent(false);
        if (sidebarTransition != null) sidebarTransition.stop();
        TranslateTransition slide = new TranslateTransition(Duration.millis(180), sidebar);
        slide.setToX(0);
        slide.setInterpolator(Interpolator.EASE_OUT);
        FadeTransition fade = new FadeTransition(Duration.millis(180), sidebar);
        fade.setToValue(1);
        sidebarTransition = new ParallelTransition(slide, fade);
        sidebarTransition.play();
    }

    private void hideSidebar() {
        if (!sidebarShown) return;
        sidebarShown = false;
        if (sidebarTransition != null) sidebarTransition.stop();
        TranslateTransition slide = new TranslateTransition(Duration.millis(150), sidebar);
        slide.setToX(-(SIDEBAR_WIDTH + 30));
        slide.setInterpolator(Interpolator.EASE_IN);
        FadeTransition fade = new FadeTransition(Duration.millis(150), sidebar);
        fade.setToValue(0);
        ParallelTransition out = new ParallelTransition(slide, fade);
        out.setOnFinished(e -> {
            if (!sidebarShown) {
                sidebar.setVisible(false);
                sidebar.setMouseTransparent(true);
            }
        });
        sidebarTransition = out;
        out.play();
    }

    private void showAddDialog() {
        Dialog<Contact> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle("添加联系人");
        dialog.setHeaderText("添加一位新联系人");

        TextField nameField = field("姓名", "");
        TextField genderField = field("男 / 女，可留空", "");
        TextArea numbersArea = area("每行一个电话号码", null);
        TextArea addressesArea = area("每行一个地址", null);
        TextArea emailsArea = area("每行一个邮箱", null);
        TextArea tagsArea = area("每行一个标签；第一个标签会显示在卡片上", null);
        dialog.getDialogPane().setContent(formGrid(nameField, genderField, numbersArea, addressesArea, emailsArea, tagsArea));

        ButtonType okType = new ButtonType("添加", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(cancelType, okType);

        Node okButton = dialog.getDialogPane().lookupButton(okType);
        okButton.getStyleClass().add("btn-primary");
        okButton.disableProperty().bind(nameField.textProperty().isEmpty());
        ((Button) okButton).setDefaultButton(true);
        dialog.getDialogPane().lookupButton(cancelType).getStyleClass().add("btn-ghost");

        dialog.setResultConverter(btn -> btn == okType
                ? contactFromForm(nameField, genderField, numbersArea, addressesArea, emailsArea, tagsArea)
                : null);

        dialog.showAndWait().ifPresent(c -> {
            if (!service.add(c)) {
                Alert warning = new Alert(Alert.AlertType.WARNING, "这位联系人已经存在了。");
                styleDialog(warning);
                warning.showAndWait();
            }
            refreshTable(searchField.getText());
        });
    }

    private void showEditDialog(Contact old) {
        Dialog<Contact> dialog = new Dialog<>();
        styleDialog(dialog);
        dialog.setTitle("编辑联系人");
        dialog.setHeaderText("修改联系人信息");

        TextField nameField = field("姓名", old.name());
        TextField genderField = field("男 / 女，可留空", old.gender());
        TextArea numbersArea = area("每行一个电话号码", old.numbers());
        TextArea addressesArea = area("每行一个地址", old.addresses());
        TextArea emailsArea = area("每行一个邮箱", old.emails());
        TextArea tagsArea = area("每行一个标签；第一个标签会显示在卡片上", old.tags());
        dialog.getDialogPane().setContent(formGrid(nameField, genderField, numbersArea, addressesArea, emailsArea, tagsArea));

        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(cancelType, okType);

        Node okButton = dialog.getDialogPane().lookupButton(okType);
        okButton.getStyleClass().add("btn-primary");
        okButton.disableProperty().bind(nameField.textProperty().isEmpty());
        ((Button) okButton).setDefaultButton(true);
        dialog.getDialogPane().lookupButton(cancelType).getStyleClass().add("btn-ghost");

        dialog.setResultConverter(btn -> btn == okType
                ? contactFromForm(nameField, genderField, numbersArea, addressesArea, emailsArea, tagsArea)
                : null);

        dialog.showAndWait().ifPresent(updated -> {
            service.update(old, updated);
            refreshTable(searchField.getText());
        });
    }

    public static void main(String[] args) {
        launch();
    }
}
