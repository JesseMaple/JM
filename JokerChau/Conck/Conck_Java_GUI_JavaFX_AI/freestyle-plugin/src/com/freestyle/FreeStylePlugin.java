package com.freestyle;

import com.main.api.ConfigurablePlugin;
import com.main.api.ThemePlugin;
import com.main.api.ThemeVariant;
import com.main.theme.Theme;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.prefs.Preferences;

/**
 * FreeStyle：透明控件 + 预设配色 + 背景图片 + 流星/飘雪/绵雨效果 + 毛玻璃/液体玻璃。
 * 这是一个真正的外部主题与 UI 插件，同时实现了 ThemePlugin 和 ConfigurablePlugin。
 */
public class FreeStylePlugin implements ThemePlugin, ConfigurablePlugin {

    private record Preset(String id, String name, String mainColor, String bgLight, String bgDark) {}

    private enum Effect {
        NONE("无"), METEOR("流星"), SNOW("飘雪"), RAIN("绵雨");
        final String label;
        Effect(String label) { this.label = label; }
    }

    private enum Glass {
        NONE("无"), FROSTED("毛玻璃"), LIQUID("液体玻璃");
        final String label;
        Glass(String label) { this.label = label; }
    }

    private static final Preset[] PRESETS = {
            new Preset("bright_yellow", "明黄", "#FFC400", "#FFF8D6", "#FFE27A"),
            new Preset("sky_blue", "天蓝", "#2196F3", "#E3F4FF", "#BFE6FF"),
            new Preset("crimson", "绯红", "#E0243A", "#FFE9EC", "#FFC4CE"),
            new Preset("peach", "桃夭", "#FF7C9C", "#FFF0F3", "#FFD1DA"),
            new Preset("celadon", "天青", "#2BB8B0", "#E8FAFA", "#BDEBEF"),
            new Preset("fresh_orange", "鲜橙", "#FF8C1A", "#FFF3E0", "#FFD59C")
    };

    private static final ThemeVariant FREESTYLE_VARIANT = createVariant();

    private static ThemeVariant createVariant() {
        Map<Theme.Part, String> c = new EnumMap<>(Theme.Part.class);
        for (Theme.Part part : Theme.Part.values()) c.put(part, "#000000");
        c.put(Theme.Part.WINDOW_BG, "transparent");
        c.put(Theme.Part.CARD_BG, "transparent");
        c.put(Theme.Part.TABLE_HEADER_BG, "transparent");
        c.put(Theme.Part.ROW_BG, "transparent");
        c.put(Theme.Part.ROW_HOVER_BG, "transparent");
        c.put(Theme.Part.ROW_SELECTED_BG, "transparent");
        c.put(Theme.Part.INPUT_BG, "transparent");
        c.put(Theme.Part.PRIMARY_BG, "transparent");
        c.put(Theme.Part.SECONDARY_BG, "transparent");
        c.put(Theme.Part.DANGER_BG, "transparent");
        c.put(Theme.Part.TAG_BG, "transparent");
        String extra = ".app-root { -fx-background-color: transparent; }\n"
                + ".dialog-pane { -fx-background-color: rgba(255,255,255,0.90); }\n";
        return new ThemeVariant("freestyle", "FreeStyle", false, c, extra);
    }

    private Preset preset = PRESETS[0];
    private Effect effect = Effect.NONE;
    private Glass glass = Glass.NONE;
    private double imageOpacity = 0.7;
    private String imagePath;
    private Image backgroundImage;
    private Color mainColor = Color.web(PRESETS[0].mainColor());

    private boolean active;
    private StackPane backgroundLayer;
    private Region backgroundRegion;
    private ImageView backgroundImageView;
    private Canvas backgroundCanvas;
    private StackPane foregroundLayer;
    private Canvas foregroundCanvas;

    private AnimationTimer animationTimer;
    private boolean timerRunning;
    private long lastFrameNanos;
    private double spawnAccumulator;
    private double nextMeteorDelay = 0.1;
    private double dropletAccumulator;
    private double nextDropletDelay = 0.6;
    private final Random random = new Random();
    private final List<Meteor> meteors = new ArrayList<>();
    private final List<SnowFlake> snowFlakes = new ArrayList<>();
    private final List<RainLine> rainLines = new ArrayList<>();
    private final List<Droplet> droplets = new ArrayList<>();

    private String stylesheetUrl;
    private boolean windowListenerInstalled;

    public FreeStylePlugin() {
        loadSettings();
    }

    @Override
    public String id() {
        return "freestyle";
    }

    @Override
    public String displayName() {
        return "FreeStyle";
    }

    @Override
    public List<ThemeVariant> themes() {
        return List.of(FREESTYLE_VARIANT);
    }

    /* ===================== ThemePlugin 的 UI 钩子 ===================== */

    @Override
    public Node createBackgroundLayer() {
        ensureLayers();
        return backgroundLayer;
    }

    @Override
    public Node createForegroundLayer() {
        ensureLayers();
        return foregroundLayer;
    }

    @Override
    public void onVariantSelected(ThemeVariant variant) {
        active = true;
        ensureLayers();
        installWindowListener();
        applySettingsToLayer();
        resetEffectState();
        refreshStylesheet();
        updateTimer();
    }

    @Override
    public void onDeactivated() {
        active = false;
        removeStylesheetFromAllScenes();
        if (animationTimer != null) animationTimer.stop();
        timerRunning = false;
        lastFrameNanos = 0;
        resetEffectState();
    }

    private void ensureLayers() {
        if (backgroundLayer == null) {
            backgroundRegion = new Region();
            backgroundRegion.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            backgroundImageView = new ImageView();
            backgroundImageView.setPreserveRatio(false);
            backgroundImageView.setSmooth(true);
            backgroundImageView.setOpacity(imageOpacity);
            backgroundCanvas = new Canvas();
            backgroundCanvas.setMouseTransparent(true);
            backgroundLayer = new StackPane(backgroundRegion, backgroundImageView, backgroundCanvas);
            backgroundLayer.setMouseTransparent(true);
            backgroundLayer.setMinSize(0, 0);
            backgroundImageView.fitWidthProperty().bind(backgroundLayer.widthProperty());
            backgroundImageView.fitHeightProperty().bind(backgroundLayer.heightProperty());
            backgroundCanvas.widthProperty().bind(backgroundLayer.widthProperty());
            backgroundCanvas.heightProperty().bind(backgroundLayer.heightProperty());
            backgroundLayer.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene != null) applyStylesheetToScene(newScene);
            });
        }
        if (foregroundLayer == null) {
            foregroundCanvas = new Canvas();
            foregroundCanvas.setMouseTransparent(true);
            foregroundLayer = new StackPane(foregroundCanvas);
            foregroundLayer.setMouseTransparent(true);
            foregroundLayer.setMinSize(0, 0);
            foregroundCanvas.widthProperty().bind(foregroundLayer.widthProperty());
            foregroundCanvas.heightProperty().bind(foregroundLayer.heightProperty());
            foregroundLayer.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene != null) applyStylesheetToScene(newScene);
            });
        }
    }

    private void applySettingsToLayer() {
        if (backgroundLayer == null) return;
        mainColor = Color.web(preset.mainColor());
        backgroundRegion.setStyle("-fx-background-color: linear-gradient(to bottom right, "
                + preset.bgLight() + ", " + preset.bgDark() + ");");
        if (backgroundImage == null && imagePath != null && !imagePath.isBlank()) loadImageFromPath();
        backgroundImageView.setImage(backgroundImage);
        backgroundImageView.setOpacity(imageOpacity);
        backgroundImageView.setVisible(backgroundImage != null);
    }

    private void loadImageFromPath() {
        try {
            File f = new File(imagePath);
            if (!f.isFile()) { imagePath = null; return; }
            Image img = new Image(f.toURI().toString());
            if (img.isError()) { imagePath = null; return; }
            backgroundImage = img;
        } catch (Exception ignored) {
            backgroundImage = null;
        }
    }

    private void installWindowListener() {
        if (windowListenerInstalled) return;
        windowListenerInstalled = true;
        Window.getWindows().addListener((ListChangeListener<Window>) change ->
                Platform.runLater(this::addStylesheetToAllScenes));
    }

    private void addStylesheetToAllScenes() {
        if (!active || stylesheetUrl == null) return;
        for (Window window : Window.getWindows()) {
            Scene scene = window.getScene();
            if (scene != null) applyStylesheetToScene(scene);
        }
    }

    private void applyStylesheetToScene(Scene scene) {
        if (!active || stylesheetUrl == null || scene == null) return;
        if (!scene.getStylesheets().contains(stylesheetUrl)) {
            scene.getStylesheets().add(stylesheetUrl);
        }
    }

    private void removeStylesheetFromAllScenes() {
        if (stylesheetUrl != null) {
            for (Window window : Window.getWindows()) {
                Scene scene = window.getScene();
                if (scene != null) scene.getStylesheets().remove(stylesheetUrl);
            }
        }
        stylesheetUrl = null;
    }

    private void refreshStylesheet() {
        if (!active) return;
        String css = buildDynamicCss();
        try {
            Path path = Files.createTempFile("freestyle-", ".css");
            Files.writeString(path, css, StandardCharsets.UTF_8);
            path.toFile().deleteOnExit();
            String newUrl = path.toUri().toString();
            String oldUrl = stylesheetUrl;
            stylesheetUrl = newUrl;
            for (Window window : Window.getWindows()) {
                Scene scene = window.getScene();
                if (scene == null) continue;
                if (oldUrl != null) scene.getStylesheets().remove(oldUrl);
                if (!scene.getStylesheets().contains(newUrl)) scene.getStylesheets().add(newUrl);
            }
        } catch (IOException ex) {
            System.err.println("FreeStyle: failed to apply stylesheet: " + ex.getMessage());
        }
    }

    private String buildDynamicCss() {
        if (backgroundImage == null) return buildPresetModeCss();
        return buildImageModeCss();
    }

    /** 没有背景图片：控件使用每个预设自己的不透明配色方案。 */
    private String buildPresetModeCss() {
        StringBuilder sb = new StringBuilder();
        sb.append(Theme.buildCss(paletteForPreset(preset))).append('\n');
        sb.append(".app-root { -fx-background-color: transparent; }\n");
        if (effect == Effect.SNOW) appendFrostCss(sb);
        return sb.toString();
    }

    private static void appendFrostCss(StringBuilder sb) {
        sb.append(".table-card, .sidebar-card, .dialog-pane, .btn-primary, .btn-secondary, .btn-danger, .btn-ghost, .theme-choice, .search-field, .form-field, .text-area.form-field, .tag-button, .tag-option-button, .export-menu, .context-menu.contact-menu { -fx-border-color: rgba(255,255,255,0.88); -fx-effect: dropshadow(gaussian, rgba(210,240,255,0.85), 12, 0.2, 0, 0); }\n");
    }

    /** 图片背景模式：控件背景透明、黑色文字/边框，并叠加玻璃样式。 */
    private String buildImageModeCss() {
        StringBuilder sb = new StringBuilder();
        String main = preset.mainColor();
        sb.append(".app-root { -fx-background-color: transparent; }\n");
        sb.append(".brand-dot { -fx-background-color: ").append(main).append("; }\n");
        sb.append(".sidebar-handle { -fx-background-color: ").append(main).append("; }\n");
        sb.append(".dialog-pane { -fx-background-color: rgba(255,255,255,0.90); }\n");
        sb.append(".btn-primary, .btn-secondary, .btn-danger, .btn-ghost, .theme-choice, .tag-button, .tag-option-button { -fx-border-color: #000000; }\n");
        sb.append(".table-card, .sidebar-card { -fx-border-color: #000000; -fx-border-radius: 14px; }\n");
        sb.append(".search-field, .form-field, .text-area.form-field { -fx-border-color: #000000; -fx-text-fill: #000000; }\n");
        sb.append(".btn-primary:hover, .btn-primary:pressed, .btn-secondary:hover, .btn-danger:hover, .btn-ghost:hover { -fx-background-color: transparent; }\n");
        sb.append(".tag-button:hover, .tag-option-button:hover, .export-item:hover, .contact-table .table-row-cell:hover, .contact-table .table-row-cell:selected, .context-menu.contact-menu .menu-item:focused, .sidebar-item:hover { -fx-background-color: transparent; }\n");
        sb.append(".theme-choice:hover, .theme-choice.selected { -fx-background-color: transparent; -fx-text-fill: #000000; -fx-border-color: #000000; }\n");
        sb.append(".contact-table .column-header-background { -fx-background-color: transparent; }\n");

        if (glass == Glass.FROSTED) {
            sb.append(".table-card, .sidebar-card, .dialog-pane, .export-menu, .context-menu.contact-menu, .tag-dialog-top { -fx-background-color: rgba(255,255,255,0.58); -fx-border-color: rgba(0,0,0,0.35); -fx-effect: dropshadow(gaussian, rgba(15,23,42,0.20), 18, 0.22, 0, 6); }\n");
            sb.append(".btn-primary, .btn-secondary, .btn-danger, .btn-ghost, .theme-choice, .tag-button, .tag-option-button, .search-field, .form-field, .text-area.form-field, .plugin-row { -fx-background-color: rgba(255,255,255,0.50); -fx-border-color: rgba(0,0,0,0.38); -fx-effect: dropshadow(gaussian, rgba(255,255,255,0.75), 9, 0.25, 0, 0); }\n");
            sb.append(".theme-choice.selected { -fx-background-color: rgba(255,255,255,0.72); }\n");
            sb.append(".btn-primary:hover, .btn-secondary:hover, .btn-danger:hover, .btn-ghost:hover { -fx-background-color: rgba(255,255,255,0.64); }\n");
        } else if (glass == Glass.LIQUID) {
            String liquid = "linear-gradient(to bottom right, rgba(255,255,255,0.82), rgba(255,255,255,0.30) 45%, rgba(255,255,255,0.62))";
            sb.append(".table-card, .sidebar-card, .dialog-pane, .export-menu, .context-menu.contact-menu, .tag-dialog-top { -fx-background-color: ").append(liquid).append("; -fx-border-color: rgba(255,255,255,0.90) rgba(0,0,0,0.20) rgba(0,0,0,0.35) rgba(255,255,255,0.90); -fx-border-width: 1.5px; -fx-border-radius: 18px; -fx-background-radius: 18px; -fx-effect: dropshadow(gaussian, rgba(15,23,42,0.26), 22, 0.22, 0, 8); }\n");
            sb.append(".btn-primary, .btn-secondary, .btn-danger, .btn-ghost, .theme-choice, .tag-button, .tag-option-button, .search-field, .form-field, .text-area.form-field, .plugin-row { -fx-background-color: ").append(liquid).append("; -fx-border-color: rgba(255,255,255,0.90) rgba(0,0,0,0.22) rgba(0,0,0,0.38) rgba(255,255,255,0.90); -fx-border-width: 1.3px; -fx-border-radius: 12px; -fx-background-radius: 12px; -fx-effect: dropshadow(gaussian, rgba(15,23,42,0.20), 12, 0.18, 0, 4); }\n");
            sb.append(".theme-choice.selected { -fx-background-color: linear-gradient(to bottom, rgba(255,255,255,0.96), rgba(255,255,255,0.52)); }\n");
            sb.append(".btn-primary:hover, .btn-secondary:hover, .btn-danger:hover, .btn-ghost:hover { -fx-background-color: rgba(255,255,255,0.78); }\n");
        }

        if (effect == Effect.SNOW) {
            appendFrostCss(sb);
        }
        return sb.toString();
    }

    private static Map<Theme.Part, String> paletteForPreset(Preset preset) {
        Map<Theme.Part, String> c = Theme.defaultColors(false);
        Color main = Color.web(preset.mainColor());
        String darkText = mix(main, Color.BLACK, 0.80);
        String secondaryText = mix(main, Color.BLACK, 0.58);
        String border = mix(main, Color.BLACK, 0.35);
        String cardBg = mix(main, Color.WHITE, 0.92);
        String headerBg = mix(main, Color.WHITE, 0.82);
        String hoverBg = mix(main, Color.WHITE, 0.86);
        String selectedBg = mix(main, Color.WHITE, 0.72);
        String inputBg = mix(main, Color.WHITE, 0.95);
        String primaryText = luminance(main) > 0.55 ? "#111111" : "#ffffff";

        c.put(Theme.Part.WINDOW_BG, "transparent");
        c.put(Theme.Part.BRAND_DOT, preset.mainColor());
        c.put(Theme.Part.TITLE_TEXT, darkText);
        c.put(Theme.Part.SECONDARY_TEXT, secondaryText);
        c.put(Theme.Part.CARD_BG, cardBg);
        c.put(Theme.Part.CARD_BORDER, border);
        c.put(Theme.Part.TABLE_HEADER_BG, headerBg);
        c.put(Theme.Part.TABLE_HEADER_TEXT, secondaryText);
        c.put(Theme.Part.ROW_BG, cardBg);
        c.put(Theme.Part.ROW_HOVER_BG, hoverBg);
        c.put(Theme.Part.ROW_SELECTED_BG, selectedBg);
        c.put(Theme.Part.CONTACT_NAME_TEXT, darkText);
        c.put(Theme.Part.INFO_TEXT, darkText);
        c.put(Theme.Part.INFO_LABEL_TEXT, secondaryText);
        c.put(Theme.Part.INPUT_BG, inputBg);
        c.put(Theme.Part.INPUT_TEXT, darkText);
        c.put(Theme.Part.INPUT_BORDER, border);
        c.put(Theme.Part.PRIMARY_BG, preset.mainColor());
        c.put(Theme.Part.PRIMARY_TEXT, primaryText);
        c.put(Theme.Part.SECONDARY_BG, mix(main, Color.WHITE, 0.76));
        c.put(Theme.Part.SECONDARY_BUTTON_TEXT, darkText);
        c.put(Theme.Part.DANGER_BG, "#FDE2E2");
        c.put(Theme.Part.DANGER_TEXT, "#B91C1C");
        c.put(Theme.Part.TAG_BG, mix(main, Color.WHITE, 0.78));
        c.put(Theme.Part.TAG_TEXT, darkText);
        c.put(Theme.Part.SIDEBAR_LETTER, mix(main, Color.BLACK, 0.25));
        c.put(Theme.Part.SIDEBAR_ITEM_TEXT, darkText);
        c.put(Theme.Part.SIDEBAR_HANDLE, preset.mainColor());
        return c;
    }

    private static String mix(Color a, Color b, double bWeight) {
        Color mixed = a.interpolate(b, Math.max(0, Math.min(1, bWeight)));
        return String.format("#%02x%02x%02x",
                Math.round(mixed.getRed() * 255),
                Math.round(mixed.getGreen() * 255),
                Math.round(mixed.getBlue() * 255));
    }

    private static double luminance(Color c) {
        return 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
    }

    /* ===================== ConfigurablePlugin ===================== */

    @Override
    public Node createSettingsPane() {
        VBox root = new VBox(12);
        root.setPadding(new Insets(4, 0, 4, 0));

        root.getChildren().add(sectionLabel("预设配色"));
        Map<String, Button> presetButtons = new LinkedHashMap<>();
        FlowPane presetChoices = new FlowPane(8, 8);
        for (Preset p : PRESETS) {
            Button b = choiceButton(p.name());
            b.setOnAction(e -> {
                preset = p;
                mainColor = Color.web(p.mainColor());
                saveSettings();
                applySettingsToLayer();
                refreshStylesheet();
                resetEffectState();
                updateTimer();
                selectButton(presetButtons, p.id());
            });
            presetButtons.put(p.id(), b);
            presetChoices.getChildren().add(b);
        }
        selectButton(presetButtons, preset.id());
        root.getChildren().add(presetChoices);

        root.getChildren().add(sectionLabel("背景图片"));
        Label fileLabel = new Label(imagePath == null || imagePath.isBlank() ? "未选择背景图片" : new File(imagePath).getName());
        fileLabel.getStyleClass().add("plugin-meta");
        Button upload = new Button("选择背景图片");
        upload.getStyleClass().add("btn-secondary");
        upload.setOnAction(e -> {
            Window owner = upload.getScene() == null ? null : upload.getScene().getWindow();
            if (chooseImage(owner)) {
                fileLabel.setText(new File(imagePath).getName());
                saveSettings();
                applySettingsToLayer();
                refreshStylesheet();
            }
        });
        Button clear = new Button("清除");
        clear.getStyleClass().add("btn-ghost");
        clear.setOnAction(e -> {
            backgroundImage = null;
            imagePath = null;
            saveSettings();
            applySettingsToLayer();
            refreshStylesheet();
            fileLabel.setText("未选择背景图片");
        });
        HBox imageRow = new HBox(8, upload, clear, fileLabel);
        imageRow.setAlignment(Pos.CENTER_LEFT);
        root.getChildren().add(imageRow);

        root.getChildren().add(sectionLabel("图片透明度"));
        Label opacityLabel = new Label("透明度：" + Math.round(imageOpacity * 100) + "%");
        opacityLabel.getStyleClass().add("plugin-meta");
        Slider opacitySlider = new Slider(0, 100, imageOpacity * 100);
        opacitySlider.setBlockIncrement(1);
        opacitySlider.setPrefWidth(260);
        opacitySlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            imageOpacity = newVal.doubleValue() / 100.0;
            opacityLabel.setText("透明度：" + Math.round(newVal.doubleValue()) + "%");
            applySettingsToLayer();
        });
        opacitySlider.setOnMouseReleased(e -> saveSettings());
        HBox opacityRow = new HBox(10, opacitySlider, opacityLabel);
        opacityRow.setAlignment(Pos.CENTER_LEFT);
        root.getChildren().add(opacityRow);

        root.getChildren().add(sectionLabel("动态效果"));
        Map<Effect, Button> effectButtons = new LinkedHashMap<>();
        FlowPane effectChoices = new FlowPane(8, 8);
        for (Effect ef : Effect.values()) {
            Button b = choiceButton(ef.label);
            b.setOnAction(e -> {
                effect = ef;
                saveSettings();
                resetEffectState();
                refreshStylesheet();
                updateTimer();
                selectButton(effectButtons, ef);
            });
            effectButtons.put(ef, b);
            effectChoices.getChildren().add(b);
        }
        selectButton(effectButtons, effect);
        root.getChildren().add(effectChoices);

        root.getChildren().add(sectionLabel("控件样式"));
        Map<Glass, Button> glassButtons = new LinkedHashMap<>();
        FlowPane glassChoices = new FlowPane(8, 8);
        for (Glass gl : Glass.values()) {
            Button b = choiceButton(gl.label);
            b.setOnAction(e -> {
                glass = gl;
                saveSettings();
                refreshStylesheet();
                selectButton(glassButtons, gl);
            });
            glassButtons.put(gl, b);
            glassChoices.getChildren().add(b);
        }
        selectButton(glassButtons, glass);
        root.getChildren().add(glassChoices);

        Label modeHint = new Label("没有背景图片时控件使用预设配色；设置背景图片后控件变为透明，"
                + "并可选择毛玻璃 / 液体玻璃。");
        modeHint.getStyleClass().add("plugin-meta");
        modeHint.setWrapText(true);
        root.getChildren().add(modeHint);

        return root;
    }

    private static Label sectionLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("plugin-section-title");
        return label;
    }

    private static Button choiceButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("theme-choice");
        button.setFocusTraversable(false);
        return button;
    }

    private static <T> void selectButton(Map<T, Button> buttons, T selected) {
        for (Map.Entry<T, Button> entry : buttons.entrySet()) {
            entry.getValue().getStyleClass().remove("selected");
            if (entry.getKey().equals(selected)) entry.getValue().getStyleClass().add("selected");
        }
    }

    private boolean chooseImage(Window owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("选择背景图片");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "图片文件 (*.png, *.jpg, *.jpeg, *.gif, *.bmp)",
                "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
        File file = chooser.showOpenDialog(owner);
        if (file == null) return false;
        try {
            Image image = new Image(file.toURI().toString());
            if (image.isError()) throw new IllegalArgumentException("无法读取图片");
            backgroundImage = image;
            imagePath = file.getAbsolutePath();
            return true;
        } catch (Exception ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "图片加载失败：" + ex.getMessage());
            if (owner != null) alert.initOwner(owner);
            alert.showAndWait();
            return false;
        }
    }

    /* ===================== 动态效果 ===================== */

    private void updateTimer() {
        if (backgroundCanvas == null) return;
        boolean shouldRun = active && effect != Effect.NONE;
        if (animationTimer == null) {
            animationTimer = new AnimationTimer() {
                @Override
                public void handle(long now) {
                    frame(now);
                }
            };
        }
        if (shouldRun) {
            if (!timerRunning) {
                lastFrameNanos = 0;
                animationTimer.start();
                timerRunning = true;
            }
        } else if (timerRunning) {
            animationTimer.stop();
            timerRunning = false;
            lastFrameNanos = 0;
            clearCanvases();
        }
    }

    private void resetEffectState() {
        meteors.clear();
        snowFlakes.clear();
        rainLines.clear();
        droplets.clear();
        lastFrameNanos = 0;
        spawnAccumulator = 0;
        nextMeteorDelay = 0.15;
        dropletAccumulator = 0;
        nextDropletDelay = 0.4;
        clearCanvases();
    }

    private void clearCanvases() {
        if (backgroundCanvas != null) {
            backgroundCanvas.getGraphicsContext2D().clearRect(0, 0,
                    backgroundCanvas.getWidth(), backgroundCanvas.getHeight());
        }
        if (foregroundCanvas != null) {
            foregroundCanvas.getGraphicsContext2D().clearRect(0, 0,
                    foregroundCanvas.getWidth(), foregroundCanvas.getHeight());
        }
    }

    private void frame(long now) {
        if (!active || effect == Effect.NONE) return;
        if (lastFrameNanos == 0) {
            lastFrameNanos = now;
            return;
        }
        double dt = (now - lastFrameNanos) / 1_000_000_000.0;
        lastFrameNanos = now;
        if (dt <= 0) return;
        dt = Math.min(dt, 0.05);

        double w = backgroundCanvas.getWidth();
        double h = backgroundCanvas.getHeight();
        GraphicsContext bg = backgroundCanvas.getGraphicsContext2D();
        GraphicsContext fg = foregroundCanvas.getGraphicsContext2D();
        bg.clearRect(0, 0, w, h);
        fg.clearRect(0, 0, foregroundCanvas.getWidth(), foregroundCanvas.getHeight());
        if (w <= 1 || h <= 1) return;

        switch (effect) {
            case METEOR -> drawMeteors(bg, w, h, dt);
            case SNOW -> drawSnow(bg, w, h, dt);
            case RAIN -> drawRain(bg, fg, w, h, dt);
            default -> { }
        }
    }

    private void drawMeteors(GraphicsContext gc, double w, double h, double dt) {
        spawnAccumulator += dt;
        while (spawnAccumulator >= nextMeteorDelay) {
            spawnAccumulator -= nextMeteorDelay;
            meteors.add(newMeteor(w, h));
            nextMeteorDelay = 0.35 + random.nextDouble() * 0.85;
        }
        Iterator<Meteor> it = meteors.iterator();
        while (it.hasNext()) {
            Meteor m = it.next();
            m.x += m.vx * dt;
            m.y += m.vy * dt;
            if (m.x < -220 || m.y > h + 120) {
                it.remove();
                continue;
            }
            double speed = Math.hypot(m.vx, m.vy);
            double dx = m.vx / speed;
            double dy = m.vy / speed;
            // 同色光带拖尾：靠近圆头处较宽、较不透明，向尾尖逐渐变细并淡出。
            double tailLength = m.r * 28;
            double tailX = m.x - dx * tailLength;
            double tailY = m.y - dy * tailLength;
            double px = -dy;
            double py = dx;
            int samples = 28;
            double[] xs = new double[(samples + 1) * 2];
            double[] ys = new double[(samples + 1) * 2];
            for (int i = 0; i <= samples; i++) {
                double t = i / (double) samples;
                double cx = tailX + (m.x - tailX) * t;
                double cy = tailY + (m.y - tailY) * t;
                double halfWidth = m.r * Math.pow(t, 0.82) * 0.92;
                xs[i] = cx + px * halfWidth;
                ys[i] = cy + py * halfWidth;
                xs[(samples + 1) * 2 - 1 - i] = cx - px * halfWidth;
                ys[(samples + 1) * 2 - 1 - i] = cy - py * halfWidth;
            }
            Color tailEnd = Color.color(mainColor.getRed(), mainColor.getGreen(), mainColor.getBlue(), 0.0);
            Color headEnd = Color.color(mainColor.getRed(), mainColor.getGreen(), mainColor.getBlue(), 0.86);
            LinearGradient tailGradient = new LinearGradient(
                    tailX, tailY, m.x, m.y, false, CycleMethod.NO_CYCLE,
                    new Stop(0, tailEnd), new Stop(0.45,
                    Color.color(mainColor.getRed(), mainColor.getGreen(), mainColor.getBlue(), 0.28)),
                    new Stop(1, headEnd));
            gc.setFill(tailGradient);
            gc.fillPolygon(xs, ys, xs.length);

            // 圆头：实心同色、无描边，也不加白色高光。
            gc.setFill(mainColor);
            gc.fillOval(m.x - m.r, m.y - m.r, m.r * 2, m.r * 2);
        }
    }

    private Meteor newMeteor(double w, double h) {
        double speed = 240 + random.nextDouble() * 230;
        Meteor m = new Meteor();
        m.vx = -speed * 0.78;
        m.vy = speed * 0.62;
        if (random.nextDouble() < 0.65) {
            m.x = w * (0.55 + 0.55 * random.nextDouble());
            m.y = -random.nextDouble() * 30;
        } else {
            m.x = w + 20 + random.nextDouble() * 60;
            m.y = h * (0.03 + 0.34 * random.nextDouble());
        }
        m.r = 3.5 + random.nextDouble() * 3.5;
        return m;
    }

    private void drawSnow(GraphicsContext gc, double w, double h, double dt) {
        if (snowFlakes.isEmpty()) {
            for (int i = 0; i < 85; i++) snowFlakes.add(newSnow(w, h, true));
        }
        for (SnowFlake flake : snowFlakes) {
            flake.phase += flake.swaySpeed * dt;
            flake.y += flake.vy * dt;
            flake.x += Math.sin(flake.phase) * 14 * dt;
            if (flake.y > h + 5) {
                flake.y = -5;
                flake.x = random.nextDouble() * w;
            }
            if (flake.x < -5) flake.x = w + 5;
            if (flake.x > w + 5) flake.x = -5;
            gc.setFill(Color.rgb(255, 255, 255, flake.alpha));
            gc.fillOval(flake.x - flake.r, flake.y - flake.r, flake.r * 2, flake.r * 2);
        }
    }

    private SnowFlake newSnow(double w, double h, boolean anywhere) {
        SnowFlake flake = new SnowFlake();
        flake.x = random.nextDouble() * w;
        flake.y = anywhere ? random.nextDouble() * h : -5;
        flake.r = 1 + random.nextDouble() * 2.4;
        flake.vy = 22 + random.nextDouble() * 42;
        flake.swaySpeed = 0.7 + random.nextDouble() * 1.8;
        flake.phase = random.nextDouble() * Math.PI * 2;
        flake.alpha = 0.45 + random.nextDouble() * 0.45;
        return flake;
    }

    private void drawRain(GraphicsContext bg, GraphicsContext fg, double w, double h, double dt) {
        if (rainLines.isEmpty()) {
            for (int i = 0; i < 150; i++) rainLines.add(newRain(w, h, true));
        }
        Color rainColor = mainColor.interpolate(Color.WHITE, 0.72);
        for (RainLine rain : rainLines) {
            rain.y += rain.speed * dt;
            rain.x += rain.drift * dt;
            if (rain.y > h + rain.len) {
                rain.y = -rain.len - random.nextDouble() * 40;
                rain.x = random.nextDouble() * (w + 100) - 50;
            }
            bg.setStroke(Color.color(rainColor.getRed(), rainColor.getGreen(), rainColor.getBlue(), 0.48));
            bg.setLineWidth(rain.width);
            bg.strokeLine(rain.x, rain.y, rain.x + rain.drift * 0.16, rain.y + rain.len);
        }

        dropletAccumulator += dt;
        while (dropletAccumulator >= nextDropletDelay) {
            dropletAccumulator -= nextDropletDelay;
            if (droplets.size() < 14) {
                Droplet drop = new Droplet();
                drop.x = random.nextDouble() * w;
                drop.y = random.nextDouble() * h * 0.55 - 30;
                drop.speed = 24 + random.nextDouble() * 38;
                drop.r = 1.2 + random.nextDouble() * 2.2;
                drop.phase = random.nextDouble() * Math.PI * 2;
                droplets.add(drop);
            }
            nextDropletDelay = 0.35 + random.nextDouble() * 1.1;
        }
        Iterator<Droplet> iterator = droplets.iterator();
        while (iterator.hasNext()) {
            Droplet drop = iterator.next();
            drop.age += dt;
            drop.y += drop.speed * dt;
            drop.x += Math.sin(drop.age * 2.5 + drop.phase) * 12 * dt;
            if (drop.y > h + 12) {
                iterator.remove();
                continue;
            }
            fg.setStroke(Color.rgb(255, 255, 255, 0.24));
            fg.setLineWidth(drop.r * 0.8);
            fg.strokeLine(drop.x, drop.y - drop.r * 4, drop.x, drop.y - drop.r);
            fg.setFill(Color.rgb(255, 255, 255, 0.48));
            fg.fillOval(drop.x - drop.r, drop.y - drop.r * 1.5,
                    drop.r * 2, drop.r * 3.1);
            fg.setFill(Color.rgb(255, 255, 255, 0.90));
            fg.fillOval(drop.x - drop.r * 0.35, drop.y - drop.r * 0.8,
                    drop.r * 0.7, drop.r * 0.9);
        }
    }

    private RainLine newRain(double w, double h, boolean anywhere) {
        RainLine rain = new RainLine();
        rain.x = random.nextDouble() * (w + 100) - 50;
        rain.y = anywhere ? random.nextDouble() * h : -random.nextDouble() * 80;
        rain.len = 10 + random.nextDouble() * 18;
        rain.speed = 380 + random.nextDouble() * 360;
        rain.width = 1.0 + random.nextDouble() * 0.8;
        rain.drift = -18 - random.nextDouble() * 20;
        return rain;
    }

    private static final class Meteor {
        double x, y, vx, vy, r;
    }

    private static final class SnowFlake {
        double x, y, r, vy, swaySpeed, phase, alpha;
    }

    private static final class RainLine {
        double x, y, len, speed, width, drift;
    }

    private static final class Droplet {
        double x, y, speed, r, phase, age;
    }

    /* ===================== 设置读写与持久化 ===================== */

    private void loadSettings() {
        try {
            Preferences prefs = Preferences.userNodeForPackage(FreeStylePlugin.class);
            String presetId = prefs.get("preset", PRESETS[0].id());
            preset = findPreset(presetId);
            try {
                effect = Effect.valueOf(prefs.get("effect", Effect.NONE.name()));
            } catch (Exception ignored) {
                effect = Effect.NONE;
            }
            try {
                glass = Glass.valueOf(prefs.get("glass", Glass.NONE.name()));
            } catch (Exception ignored) {
                glass = Glass.NONE;
            }
            try {
                imageOpacity = Double.parseDouble(prefs.get("imageOpacity", "0.7"));
            } catch (Exception ignored) {
                imageOpacity = 0.7;
            }
            imageOpacity = Math.max(0, Math.min(1, imageOpacity));
            String path = prefs.get("imagePath", "");
            imagePath = path.isBlank() ? null : path;
            mainColor = Color.web(preset.mainColor());
        } catch (Exception ignored) {
        }
    }

    private Preset findPreset(String id) {
        for (Preset p : PRESETS) if (p.id().equals(id)) return p;
        return PRESETS[0];
    }

    private void saveSettings() {
        try {
            Preferences prefs = Preferences.userNodeForPackage(FreeStylePlugin.class);
            prefs.put("preset", preset.id());
            prefs.put("effect", effect.name());
            prefs.put("glass", glass.name());
            prefs.put("imageOpacity", Double.toString(imageOpacity));
            prefs.put("imagePath", imagePath == null ? "" : imagePath);
        } catch (Exception ignored) {
        }
    }
}
