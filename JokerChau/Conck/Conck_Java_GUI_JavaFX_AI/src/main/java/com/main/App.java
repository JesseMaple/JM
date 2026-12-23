package com.main;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.main.model.Contact;
import com.main.repository.FileContactRepository;
import com.main.service.ContactService;
import com.main.util.PinyinSort;
import javafx.application.Application;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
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
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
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
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.FileChooser;
import javafx.stage.Popup;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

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
    private static final double SIDEBAR_WIDTH = 220;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        stage.setTitle("Conck · 通讯录");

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
        Button refreshBtn = new Button("刷新");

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
        HBox brandLine = new HBox(10, brandDot, title, subtitle);
        brandLine.setAlignment(Pos.CENTER_LEFT);

        HBox searchRow = new HBox(10, searchField, addBtn, importBtn, exportBtn, deleteBtn);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actionRow = new HBox(10, sortByNameBtn, sortByNumberBtn, refreshBtn, spacer, countLabel);
        actionRow.setAlignment(Pos.CENTER_LEFT);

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
        importBtn.setOnAction(e -> importJson());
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

        Scene scene = new Scene(root, 920, 600);
        sidebar.prefHeightProperty().bind(scene.heightProperty().subtract(110));
        sidebar.maxHeightProperty().bind(scene.heightProperty().subtract(110));
        var css = App.class.getResource("/style.css");
        if (css != null) {
            stylesheetUrl = css.toExternalForm();
            scene.getStylesheets().add(stylesheetUrl);
        }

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
        // 目前只支持 JSON；以后继续在这里加格式按钮即可
        Button jsonItem = new Button("JSON");
        jsonItem.getStyleClass().add("export-item");
        jsonItem.setMaxWidth(Double.MAX_VALUE);
        jsonItem.setAlignment(Pos.CENTER_LEFT);
        jsonItem.setOnAction(e -> {
            popup.hide();
            exportJson();
        });
        items.getChildren().add(jsonItem);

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
        }
        exportPopup = popup;
        popup.setOnHidden(e -> {
            if (exportPopup == popup) exportPopup = null;
        });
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

    /* ===================== JSON 导入 ===================== */

    private void importJson() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("导入联系人");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON 文件 (*.json)", "*.json"));
        File file = chooser.showOpenDialog(primaryStage);
        if (file == null) return;

        if (!file.getName().toLowerCase().endsWith(".json")) {
            showImportWarning();
            return;
        }

        String text;
        try {
            text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            Alert error = new Alert(Alert.AlertType.ERROR, "读取文件失败：" + ex.getMessage());
            styleDialog(error);
            error.showAndWait();
            return;
        }

        List<Contact> imported = parseImportJson(text);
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

    private void showImportWarning() {
        Alert warning = new Alert(Alert.AlertType.WARNING, "文件内容格式不符，请选择有效的联系人 JSON 文件。");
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

    /* ===================== 右键菜单 / 删除确认 ===================== */

    private void showContactContextMenu(Contact contact, double screenX, double screenY) {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("contact-menu");

        MenuItem editItem = new MenuItem("修改");
        editItem.setOnAction(e -> showEditDialog(contact));

        MenuItem deleteItem = new MenuItem("删除");
        deleteItem.getStyleClass().add("danger-menu-item");
        deleteItem.setOnAction(e -> confirmDelete(contact));

        menu.getItems().addAll(editItem, deleteItem);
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
        }
        if (menu.getScene() != null) {
            menu.getScene().addEventFilter(MouseEvent.MOUSE_MOVED,
                    e -> checkContactMenuHover(e.getScreenX(), e.getScreenY()));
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

    /* ===================== 添加 / 编辑表单 ===================== */

    private void styleDialog(Dialog<?> dialog) {
        dialog.initOwner(primaryStage);
        DialogPane pane = dialog.getDialogPane();
        pane.getStyleClass().add("app-dialog");
        pane.setPrefWidth(440);
        if (stylesheetUrl != null) {
            pane.getStylesheets().add(stylesheetUrl);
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
