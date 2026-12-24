package com.agent;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.main.api.MainAction;
import com.main.api.SettingsSection;
import com.main.api.UiExtensionPlugin;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Agent接入：独立的界面扩展插件，向设置窗口贡献“Agent接入”页，并在 API 有效时向主界面贡献 Agent 按钮。
 * 与 FreeStyle 主题插件无关。
 */
public class AgentAccessPlugin implements UiExtensionPlugin {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(15))
            .build();
    private static final String DEEPSEEK_BASE = "https://api.deepseek.com";

    private final BooleanProperty agentAvailable = new SimpleBooleanProperty(false);
    private String apiKey = "";
    private String validatedApiKey = "";
    private String selectedModel = "";
    private final List<String> availableModels = new ArrayList<>();
    private boolean apiValid;
    private int modelRequestToken;
    private AgentChatWindow chatWindow;
    private final MainAction agentAction = new MainAction(
            "agent-access-button", "Agent", agentAvailable, this::openAgentChatWindow);

    public AgentAccessPlugin() {
        loadSettings();
    }

    @Override
    public String id() {
        return "agent-access";
    }

    @Override
    public String displayName() {
        return "Agent接入";
    }

    @Override
    public List<MainAction> mainActions() {
        return List.of(agentAction);
    }

    @Override
    public List<SettingsSection> settingsSections() {
        return List.of(new SettingsSection("agent-access", "Agent接入", this::createAgentSettingsPane));
    }

    private Node createAgentSettingsPane() {
        VBox root = new VBox(10);
        root.setPadding(new Insets(4, 0, 4, 0));

        Label prompt = new Label("请输入你的api（该插件不会获取你的api）");
        prompt.getStyleClass().add("form-label");
        prompt.setWrapText(true);

        PasswordField apiField = new PasswordField();
        apiField.setPromptText("请输入api……");
        apiField.setText(apiKey == null ? "" : apiKey);
        apiField.getStyleClass().add("form-field");
        HBox.setHgrow(apiField, Priority.ALWAYS);

        ComboBox<String> modelBox = new ComboBox<>();
        modelBox.setPromptText("模型");
        modelBox.setPrefWidth(220);
        modelBox.getStyleClass().add("form-field");
        modelBox.getItems().setAll(availableModels);
        if (!selectedModel.isBlank() && availableModels.contains(selectedModel)) {
            modelBox.setValue(selectedModel);
        }
        HBox row = new HBox(8, apiField, modelBox);
        row.setAlignment(Pos.CENTER_LEFT);

        Label status = new Label(apiValid ? "API 已就绪，模型：" + selectedModel : "尚未设置有效的 API");
        status.getStyleClass().add("plugin-meta");
        status.setWrapText(true);
        Label note = new Label("API 只保存在本机，仅用于向 api.deepseek.com 获取模型列表和发起对话。");
        note.getStyleClass().add("plugin-meta");
        note.setWrapText(true);

        PauseTransition debounce = new PauseTransition(Duration.millis(600));
        apiField.textProperty().addListener((obs, oldVal, newVal) -> {
            String key = newVal == null ? "" : newVal.trim();
            apiKey = key;
            if (!key.equals(validatedApiKey)) {
                apiValid = false;
                agentAvailable.set(false);
                modelBox.getItems().clear();
                modelBox.setValue(null);
            }
            status.setText("正在验证 API 并获取模型列表…");
            debounce.stop();
            debounce.setOnFinished(ev -> fetchModelsAsync(apiKey, modelBox, status));
            debounce.playFromStart();
        });
        modelBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) return;
            selectedModel = newVal;
            apiValid = apiKey.equals(validatedApiKey) && !selectedModel.isBlank();
            agentAvailable.set(apiValid);
            saveSettings();
            status.setText(apiValid ? "API 已就绪，模型：" + selectedModel : "尚未设置有效的 API");
            if (chatWindow != null) chatWindow.updateModelDisplay();
        });

        if (!apiKey.isBlank()) {
            PauseTransition initial = new PauseTransition(Duration.millis(150));
            initial.setOnFinished(ev -> fetchModelsAsync(apiKey, modelBox, status));
            initial.play();
        }

        root.getChildren().addAll(prompt, row, status, note);
        return root;
    }

    private void fetchModelsAsync(String key, ComboBox<String> modelBox, Label status) {
        String candidate = key == null ? "" : key.trim();
        if (candidate.isEmpty()) {
            modelRequestToken++;
            validatedApiKey = "";
            apiValid = false;
            agentAvailable.set(false);
            modelBox.getItems().clear();
            modelBox.setValue(null);
            status.setText("尚未设置有效的 API");
            return;
        }
        final int token = ++modelRequestToken;
        status.setText("正在验证 API 并获取模型列表…");
        Thread thread = new Thread(() -> {
            try {
                List<String> models = fetchDeepSeekModels(candidate);
                Platform.runLater(() -> {
                    if (token != modelRequestToken) return;
                    validatedApiKey = candidate;
                    apiKey = candidate;
                    apiValid = true;
                    availableModels.clear();
                    availableModels.addAll(models);
                    modelBox.getItems().setAll(models);
                    String choose = (!selectedModel.isBlank() && models.contains(selectedModel))
                            ? selectedModel : models.get(0);
                    selectedModel = choose;
                    modelBox.setValue(choose);
                    agentAvailable.set(true);
                    status.setText("已识别 " + models.size() + " 个模型，当前模型：" + choose);
                    saveSettings();
                    if (chatWindow != null) chatWindow.updateModelDisplay();
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    if (token != modelRequestToken) return;
                    apiValid = false;
                    agentAvailable.set(false);
                    modelBox.getItems().clear();
                    modelBox.setValue(null);
                    status.setText("获取模型失败：" + friendlyApiError(ex));
                });
            }
        }, "agent-access-deepseek-models");
        thread.setDaemon(true);
        thread.start();
    }

    private static List<String> fetchDeepSeekModels(String key) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(DEEPSEEK_BASE + "/models"))
                .timeout(java.time.Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + key)
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = HTTP.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
        JsonElement root = JsonParser.parseString(response.body());
        if (root == null || !root.isJsonObject()) throw new IOException("模型列表响应无效");
        JsonElement data = root.getAsJsonObject().get("data");
        if (data == null || !data.isJsonArray()) throw new IOException("响应里没有模型列表");
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (JsonElement element : data.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonElement id = element.getAsJsonObject().get("id");
            if (id != null && id.isJsonPrimitive() && id.getAsJsonPrimitive().isString()) {
                String model = id.getAsString().trim();
                if (!model.isEmpty()) ids.add(model);
            }
            if (ids.size() >= 100) break;
        }
        if (ids.isEmpty()) throw new IOException("API 没有返回任何模型");
        return new ArrayList<>(ids);
    }

    private static String friendlyApiError(Throwable t) {
        String message = t.getMessage();
        if (message == null || message.isBlank()) message = t.getClass().getSimpleName();
        if (message.equals("HTTP 401") || message.equals("HTTP 403")) return "API 无效（" + message + "）";
        if (message.equals("HTTP 429")) return "请求过于频繁（HTTP 429）";
        return message;
    }

    String agentApiKey() {
        return apiKey;
    }

    String agentModel() {
        return selectedModel;
    }

    private void openAgentChatWindow() {
        if (apiKey == null || apiKey.isBlank() || selectedModel == null || selectedModel.isBlank()) return;
        if (chatWindow == null) chatWindow = new AgentChatWindow(this, findMainWindow());
        chatWindow.show();
    }

    private static Window findMainWindow() {
        for (Window window : Window.getWindows()) {
            if (!window.isShowing() || window.getScene() == null) continue;
            Node root = window.getScene().getRoot();
            if (root != null && root.getStyleClass().contains("app-root")) return window;
        }
        return null;
    }

    private void loadSettings() {
        try {
            Preferences prefs = Preferences.userNodeForPackage(AgentAccessPlugin.class);
            apiKey = prefs.get("agentApiKey", "").trim();
            selectedModel = prefs.get("agentModel", "").trim();
            availableModels.clear();
            for (String line : prefs.get("agentModels", "").split("\n")) {
                String model = line.trim();
                if (!model.isEmpty() && !availableModels.contains(model)) availableModels.add(model);
            }
            if (!selectedModel.isEmpty() && !availableModels.contains(selectedModel)) {
                availableModels.add(selectedModel);
            }
            validatedApiKey = apiKey;
            apiValid = !apiKey.isEmpty() && !selectedModel.isEmpty();
            agentAvailable.set(apiValid);
        } catch (Exception ignored) {
        }
    }

    private void saveSettings() {
        try {
            Preferences prefs = Preferences.userNodeForPackage(AgentAccessPlugin.class);
            prefs.put("agentApiKey", apiKey == null ? "" : apiKey);
            prefs.put("agentModel", selectedModel == null ? "" : selectedModel);
            prefs.put("agentModels", String.join("\n", availableModels));
        } catch (Exception ignored) {
        }
    }
}
