package com.agent;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** FreeStyle 的“Agent”聊天窗口：DeepSeek OpenAI 兼容对话 + 工具调用 + Conck 本地确认接口。 */
final class AgentChatWindow {
    private static final Gson GSON = new Gson();
    private static final String DEEPSEEK_BASE = "https://api.deepseek.com";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(20))
            .build();
    private static final int MAX_TOOL_ROUNDS = 8;

    private static final String SYSTEM_PROMPT =
            "你是 Conck 通讯录的内置 Agent 助手，运行在 FreeStyle 插件里。"
                    + "你可以通过提供的工具查询和维护联系人。"
                    + "当用户的信息不完整或存在歧义时，请先用自然语言向用户提问，不要凭空猜测。"
                    + "需要读取或修改联系人时必须调用相应工具；系统会在执行前弹窗让用户确认，你无法绕过确认。"
                    + "不要编造工具执行结果，要依据工具返回内容如实回复。使用中文。";

    private static final JsonArray TOOLS = buildTools();

    private final AgentAccessPlugin plugin;
    private final Window owner;
    private final JsonArray messages = new JsonArray();
    private Stage stage;
    private ScrollPane scrollPane;
    private VBox messageBox;
    private TextArea inputArea;
    private Button sendButton;
    private Label statusLabel;
    private Label modelLabel;
    private boolean sending;

    AgentChatWindow(AgentAccessPlugin plugin, Window owner) {
        this.plugin = plugin;
        this.owner = owner;
        JsonObject system = new JsonObject();
        system.addProperty("role", "system");
        system.addProperty("content", SYSTEM_PROMPT);
        messages.add(system);
    }

    void show() {
        if (stage == null) createStage();
        updateModelDisplay();
        stage.show();
        stage.toFront();
        stage.requestFocus();
        inputArea.requestFocus();
    }

    void updateModelDisplay() {
        if (modelLabel != null) modelLabel.setText("模型：" + plugin.agentModel());
    }

    private void createStage() {
        stage = new Stage();
        if (owner != null) stage.initOwner(owner);
        stage.initModality(Modality.NONE);
        stage.setTitle("Conck Agent");
        stage.setMinWidth(560);
        stage.setMinHeight(500);

        BorderPane root = new BorderPane();
        root.getStyleClass().add("agent-chat-root");

        Label title = new Label("Conck Agent");
        title.getStyleClass().add("agent-title");
        modelLabel = new Label();
        modelLabel.getStyleClass().add("agent-model");
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox header = new HBox(10, title, headerSpacer, modelLabel);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("agent-header");
        root.setTop(header);

        messageBox = new VBox(12);
        messageBox.getStyleClass().add("agent-messages");
        scrollPane = new ScrollPane(messageBox);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.getStyleClass().add("agent-scroll");
        root.setCenter(scrollPane);

        inputArea = new TextArea();
        inputArea.setPromptText("给 Agent 发送消息…");
        inputArea.setPrefRowCount(2);
        inputArea.setWrapText(true);
        inputArea.getStyleClass().add("agent-textarea");
        inputArea.setOnKeyPressed(event -> {
            if (event.isControlDown() && event.getCode() == KeyCode.ENTER) {
                event.consume();
                sendCurrentInput();
            }
        });
        HBox.setHgrow(inputArea, Priority.ALWAYS);
        sendButton = new Button("发送");
        sendButton.getStyleClass().add("agent-send-button");
        sendButton.setOnAction(e -> sendCurrentInput());
        HBox inputRow = new HBox(10, inputArea, sendButton);
        inputRow.setAlignment(Pos.BOTTOM_RIGHT);

        statusLabel = new Label("");
        statusLabel.getStyleClass().add("agent-status");
        Label inputHint = new Label("Ctrl+Enter 发送");
        inputHint.getStyleClass().add("agent-status");
        Region bottomSpacer = new Region();
        HBox.setHgrow(bottomSpacer, Priority.ALWAYS);
        HBox statusRow = new HBox(8, statusLabel, bottomSpacer, inputHint);
        VBox bottom = new VBox(6, statusRow, inputRow);
        bottom.getStyleClass().add("agent-input-area");
        root.setBottom(bottom);

        Scene scene = new Scene(root, 760, 680);
        try {
            Path css = Files.createTempFile("freestyle-agent-chat-", ".css");
            Files.writeString(css, CHAT_CSS, StandardCharsets.UTF_8);
            css.toFile().deleteOnExit();
            scene.getStylesheets().add(css.toUri().toString());
        } catch (IOException ex) {
            System.err.println("Agent chat: failed to create stylesheet: " + ex.getMessage());
        }
        stage.setScene(scene);

        addAssistantMessage("你好，我是 Conck Agent。告诉我你想怎么处理联系人，我会在操作前向你确认。");
    }

    private void sendCurrentInput() {
        if (sending) return;
        String text = inputArea.getText();
        if (text == null || text.isBlank()) return;
        if (plugin.agentApiKey().isBlank() || plugin.agentModel().isBlank()) {
            addNoticeMessage("请先在 设置 → Agent接入 里输入有效 API 并选择模型。");
            return;
        }
        text = text.trim();
        inputArea.clear();
        addUserMessage(text);
        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        user.addProperty("content", text);
        messages.add(user);
        setSending(true);
        setStatus("Agent 正在处理…");
        Thread thread = new Thread(() -> runConversation(), "freestyle-agent-chat");
        thread.setDaemon(true);
        thread.start();
    }

    private void runConversation() {
        try {
            boolean finished = false;
            for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
                JsonObject assistant = requestChatCompletion();
                messages.add(assistant.deepCopy());
                String content = contentOf(assistant);
                if (!content.isBlank()) {
                    String display = content;
                    Platform.runLater(() -> addAssistantMessage(display));
                }
                JsonArray toolCalls = assistant.has("tool_calls") && assistant.get("tool_calls").isJsonArray()
                        ? assistant.getAsJsonArray("tool_calls") : null;
                if (toolCalls == null || toolCalls.isEmpty()) {
                    finished = true;
                    break;
                }

                List<String> callIds = new ArrayList<>();
                JsonArray operations = new JsonArray();
                for (int i = 0; i < toolCalls.size(); i++) {
                    JsonElement callElement = toolCalls.get(i);
                    if (!callElement.isJsonObject()) continue;
                    JsonObject call = callElement.getAsJsonObject();
                    String id = call.has("id") ? call.get("id").getAsString() : ("call_" + i);
                    if (!call.has("function") || !call.get("function").isJsonObject()) continue;
                    JsonObject function = call.getAsJsonObject("function");
                    if (!function.has("name") || !function.get("name").isJsonPrimitive()) continue;
                    String name = function.get("name").getAsString();
                    String argsText = function.has("arguments") && function.get("arguments").isJsonPrimitive()
                            ? function.get("arguments").getAsString() : "{}";
                    JsonObject args = new JsonObject();
                    try {
                        JsonElement parsed = JsonParser.parseString(argsText);
                        if (parsed != null && parsed.isJsonObject()) args = parsed.getAsJsonObject();
                    } catch (Exception ignored) {
                    }
                    JsonObject operation = new JsonObject();
                    operation.addProperty("op", name);
                    operation.add("arguments", args);
                    operations.add(operation);
                    callIds.add(id);
                }
                if (operations.isEmpty()) {
                    finished = true;
                    break;
                }

                Platform.runLater(() -> setStatus("等待你确认操作…"));
                JsonObject agentResponse;
                String agentError = null;
                try {
                    agentResponse = callLocalAgent(operations);
                } catch (Exception ex) {
                    agentResponse = new JsonObject();
                    agentError = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                }
                boolean approved = agentResponse.has("approved")
                        && agentResponse.get("approved").isJsonPrimitive()
                        && agentResponse.get("approved").getAsBoolean();
                JsonArray results = agentResponse.has("results") && agentResponse.get("results").isJsonArray()
                        ? agentResponse.getAsJsonArray("results") : null;
                String deniedOrFailed = agentError != null ? agentError
                        : (approved ? "没有返回对应的操作结果" : "用户拒绝了操作");

                for (int i = 0; i < callIds.size(); i++) {
                    JsonObject resultContent = new JsonObject();
                    if (approved && results != null && i < results.size() && results.get(i).isJsonObject()) {
                        resultContent = results.get(i).getAsJsonObject().deepCopy();
                    } else {
                        resultContent.addProperty("ok", false);
                        resultContent.addProperty("error", deniedOrFailed);
                    }
                    JsonObject toolMessage = new JsonObject();
                    toolMessage.addProperty("role", "tool");
                    toolMessage.addProperty("tool_call_id", callIds.get(i));
                    toolMessage.addProperty("content", GSON.toJson(resultContent));
                    messages.add(toolMessage);
                }
                Platform.runLater(() -> setStatus("正在根据操作结果继续…"));
            }
            if (!finished) {
                Platform.runLater(() -> addNoticeMessage("操作轮次过多，已停止。"));
            }
        } catch (Exception ex) {
            String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            Platform.runLater(() -> addNoticeMessage("请求失败：" + message));
        } finally {
            Platform.runLater(() -> {
                setSending(false);
                setStatus("");
            });
        }
    }

    private JsonObject requestChatCompletion() throws Exception {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", plugin.agentModel());
        requestBody.addProperty("stream", false);
        requestBody.add("messages", messages.deepCopy());
        requestBody.add("tools", TOOLS.deepCopy());
        HttpRequest request = HttpRequest.newBuilder(URI.create(DEEPSEEK_BASE + "/chat/completions"))
                .timeout(java.time.Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + plugin.agentApiKey())
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(requestBody), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = HTTP.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("DeepSeek API HTTP " + response.statusCode() + ": " + truncate(response.body()));
        }
        JsonElement root = JsonParser.parseString(response.body());
        if (root == null || !root.isJsonObject()) throw new IOException("API 响应无效");
        JsonElement choices = root.getAsJsonObject().get("choices");
        if (choices == null || !choices.isJsonArray() || choices.getAsJsonArray().isEmpty()) {
            throw new IOException("API 没有返回 choices");
        }
        JsonObject choice = choices.getAsJsonArray().get(0).getAsJsonObject();
        if (!choice.has("message") || !choice.get("message").isJsonObject()) {
            throw new IOException("API 没有返回 message");
        }
        return choice.getAsJsonObject("message").deepCopy();
    }

    private JsonObject callLocalAgent(JsonArray operations) throws Exception {
        Path discovery = Path.of(System.getProperty("user.dir", "."), "agent-api.json");
        if (!Files.isRegularFile(discovery)) {
            throw new IOException("找不到本地 Agent 接口配置文件 agent-api.json");
        }
        JsonObject api = JsonParser.parseString(Files.readString(discovery, StandardCharsets.UTF_8)).getAsJsonObject();
        String url = api.get("url").getAsString();
        String token = api.get("token").getAsString();
        JsonObject body = new JsonObject();
        body.add("operations", operations.deepCopy());
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(java.time.Duration.ofSeconds(210))
                .header("X-Agent-Token", token)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = HTTP.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("本地 Agent 接口 HTTP " + response.statusCode() + ": " + truncate(response.body()));
        }
        JsonElement root = JsonParser.parseString(response.body());
        if (root == null || !root.isJsonObject()) throw new IOException("本地 Agent 接口响应无效");
        return root.getAsJsonObject();
    }

    private static String contentOf(JsonObject message) {
        JsonElement content = message.get("content");
        if (content == null || content.isJsonNull() || !content.isJsonPrimitive()) return "";
        return content.getAsString();
    }

    private void setSending(boolean value) {
        sending = value;
        if (sendButton != null) sendButton.setDisable(value);
        if (inputArea != null) inputArea.setDisable(value);
    }

    private void setStatus(String text) {
        if (statusLabel != null) statusLabel.setText(text == null ? "" : text);
    }

    private void addUserMessage(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(520);
        label.getStyleClass().add("agent-user-text");
        VBox bubble = new VBox(4, label);
        bubble.setMaxWidth(560);
        bubble.getStyleClass().add("agent-bubble-user");
        HBox row = new HBox(bubble);
        row.setAlignment(Pos.CENTER_RIGHT);
        row.getStyleClass().add("agent-row-user");
        messageBox.getChildren().add(row);
        scrollToBottom();
    }

    private void addAssistantMessage(String markdown) {
        VBox bubble = new VBox(5);
        bubble.setMaxWidth(600);
        bubble.getStyleClass().add("agent-bubble-assistant");
        bubble.getChildren().add(buildMarkdown(markdown));
        HBox row = new HBox(bubble);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("agent-row-assistant");
        messageBox.getChildren().add(row);
        scrollToBottom();
    }

    private void addNoticeMessage(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(560);
        label.getStyleClass().add("agent-notice");
        HBox row = new HBox(label);
        row.setAlignment(Pos.CENTER_LEFT);
        messageBox.getChildren().add(row);
        scrollToBottom();
    }

    private void scrollToBottom() {
        Platform.runLater(() -> {
            if (scrollPane != null) scrollPane.setVvalue(1.0);
        });
    }

    /* ===================== 简单 Markdown 渲染 ===================== */

    private Node buildMarkdown(String markdown) {
        VBox box = new VBox(6);
        String[] lines = markdown.replace("\r\n", "\n").split("\n", -1);
        boolean inCode = false;
        StringBuilder code = new StringBuilder();
        for (String line : lines) {
            if (line.startsWith("```")) {
                if (inCode) {
                    box.getChildren().add(codeBlock(code.toString()));
                    code.setLength(0);
                    inCode = false;
                } else {
                    inCode = true;
                }
                continue;
            }
            if (inCode) {
                code.append(line).append('\n');
                continue;
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                box.getChildren().add(new Region()); // spacer
                continue;
            }
            if (trimmed.startsWith("### ")) {
                box.getChildren().add(paragraph(trimmed.substring(4), true, 1));
            } else if (trimmed.startsWith("## ")) {
                box.getChildren().add(paragraph(trimmed.substring(3), true, 2));
            } else if (trimmed.startsWith("# ")) {
                box.getChildren().add(paragraph(trimmed.substring(2), true, 2));
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                box.getChildren().add(bulletRow("•", trimmed.substring(2)));
            } else if (trimmed.matches("^\\d+\\.\\s+.*")) {
                int idx = trimmed.indexOf('.');
                box.getChildren().add(bulletRow(trimmed.substring(0, idx + 1), trimmed.substring(idx + 1).trim()));
            } else {
                box.getChildren().add(paragraph(line, false, 0));
            }
        }
        if (inCode && code.length() > 0) box.getChildren().add(codeBlock(code.toString()));
        if (box.getChildren().isEmpty()) box.getChildren().add(new TextFlow());
        return box;
    }

    private static TextFlow paragraph(String text, boolean bold, int sizeDelta) {
        TextFlow flow = new TextFlow();
        flow.setPrefWidth(548);
        flow.setMaxWidth(548);
        flow.getStyleClass().add("agent-text-flow");
        addInlineText(flow, text, bold, sizeDelta);
        return flow;
    }

    private static HBox bulletRow(String marker, String text) {
        Label bullet = new Label(marker);
        bullet.getStyleClass().add("agent-bullet");
        TextFlow flow = paragraph(text, false, 0);
        HBox.setHgrow(flow, Priority.ALWAYS);
        HBox row = new HBox(5, bullet, flow);
        row.setAlignment(Pos.TOP_LEFT);
        return row;
    }

    private static void addInlineText(TextFlow flow, String text, boolean extraBold, int sizeDelta) {
        int i = 0;
        StringBuilder normal = new StringBuilder();
        while (i < text.length()) {
            if (text.startsWith("**", i)) {
                flushNormal(flow, normal, extraBold, sizeDelta);
                int end = text.indexOf("**", i + 2);
                if (end < 0) {
                    normal.append(text.substring(i));
                    break;
                }
                addText(flow, text.substring(i + 2, end), "agent-text-bold", extraBold || true, sizeDelta);
                i = end + 2;
            } else if (text.charAt(i) == '`') {
                flushNormal(flow, normal, extraBold, sizeDelta);
                int end = text.indexOf('`', i + 1);
                if (end < 0) {
                    normal.append(text.substring(i));
                    break;
                }
                addText(flow, text.substring(i + 1, end), "agent-code-inline", false, 0);
                i = end + 1;
            } else {
                normal.append(text.charAt(i++));
            }
        }
        flushNormal(flow, normal, extraBold, sizeDelta);
    }

    private static void flushNormal(TextFlow flow, StringBuilder normal, boolean bold, int sizeDelta) {
        if (normal.length() == 0) return;
        addText(flow, normal.toString(), bold ? "agent-text-bold" : "agent-text", bold, sizeDelta);
        normal.setLength(0);
    }

    private static void addText(TextFlow flow, String text, String styleClass, boolean bold, int sizeDelta) {
        if (text.isEmpty()) return;
        Text t = new Text(text);
        t.getStyleClass().add(styleClass);
        if (bold) t.getStyleClass().add("agent-text-bold");
        if (sizeDelta >= 2) t.getStyleClass().add("agent-h2");
        else if (sizeDelta == 1) t.getStyleClass().add("agent-h3");
        flow.getChildren().add(t);
    }

    private static TextFlow codeBlock(String code) {
        TextFlow flow = new TextFlow();
        flow.setPrefWidth(548);
        flow.setMaxWidth(548);
        flow.getStyleClass().add("agent-code-block");
        Text t = new Text(code);
        t.getStyleClass().add("agent-code-text");
        flow.getChildren().add(t);
        return flow;
    }

    private static String truncate(String text) {
        if (text == null) return "";
        String s = text.replace('\n', ' ').trim();
        return s.length() > 300 ? s.substring(0, 300) + "…" : s;
    }

    /* ===================== DeepSeek 工具定义 ===================== */

    private static JsonArray buildTools() {
        String json = """
                [
                  {"type":"function","function":{"name":"list_contacts","description":"列出通讯录中的全部联系人","parameters":{"type":"object","properties":{}}}},
                  {"type":"function","function":{"name":"search_contacts","description":"按姓名、性别、电话、地址、邮箱或标签搜索联系人","parameters":{"type":"object","properties":{"query":{"type":"string","description":"搜索关键字"}},"required":["query"]}}},
                  {"type":"function","function":{"name":"get_contact","description":"按完整姓名查找联系人，返回同名联系人数组","parameters":{"type":"object","properties":{"name":{"type":"string"}},"required":["name"]}}},
                  {"type":"function","function":{"name":"add_contact","description":"添加一个新联系人（调用后系统会请求用户确认）","parameters":{"type":"object","properties":{"contact":{"type":"object","properties":{"name":{"type":"string"},"gender":{"type":"string"},"numbers":{"type":"array","items":{"type":"string"}},"addresses":{"type":"array","items":{"type":"string"}},"emails":{"type":"array","items":{"type":"string"}},"tags":{"type":"array","items":{"type":"string"}}},"required":["name"]}},"required":["contact"]}}},
                  {"type":"function","function":{"name":"update_contact","description":"按当前唯一姓名修改联系人；contact 里只需给出要改的字段（也可修改 name）。调用后系统会请求用户确认","parameters":{"type":"object","properties":{"name":{"type":"string","description":"当前联系人的完整姓名"},"contact":{"type":"object","properties":{"name":{"type":"string"},"gender":{"type":"string"},"numbers":{"type":"array","items":{"type":"string"}},"addresses":{"type":"array","items":{"type":"string"}},"emails":{"type":"array","items":{"type":"string"}},"tags":{"type":"array","items":{"type":"string"}}}}},"required":["name","contact"]}}},
                  {"type":"function","function":{"name":"add_tags","description":"按唯一姓名给联系人追加标签；调用后系统会请求用户确认","parameters":{"type":"object","properties":{"name":{"type":"string"},"tags":{"type":"array","items":{"type":"string"}}},"required":["name","tags"]}}},
                  {"type":"function","function":{"name":"delete_contact","description":"按唯一姓名删除联系人；调用后系统会请求用户确认","parameters":{"type":"object","properties":{"name":{"type":"string"}},"required":["name"]}}}
                ]
                """;
        return JsonParser.parseString(json).getAsJsonArray();
    }

    private static final String CHAT_CSS = """
            .agent-chat-root { -fx-background-color: #f7f8fa; -fx-font-family: "Microsoft YaHei"; -fx-font-size: 13px; }
            .agent-header { -fx-padding: 14px 18px 14px 18px; -fx-background-color: #ffffff; -fx-border-color: transparent transparent #e5e7eb transparent; }
            .agent-title { -fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #111827; }
            .agent-model { -fx-font-size: 12px; -fx-text-fill: #6b7280; }
            .agent-scroll, .agent-scroll .viewport { -fx-background-color: transparent; -fx-padding: 0; }
            .agent-messages { -fx-padding: 16px; -fx-background-color: #f7f8fa; }
            .agent-row-user { -fx-alignment: CENTER_RIGHT; }
            .agent-row-assistant { -fx-alignment: CENTER_LEFT; }
            .agent-bubble-user { -fx-background-color: #e0edff; -fx-background-radius: 14px; -fx-padding: 10px 14px 10px 14px; }
            .agent-bubble-assistant { -fx-background-color: #ffffff; -fx-background-radius: 14px; -fx-padding: 10px 14px 10px 14px; -fx-effect: dropshadow(gaussian, rgba(15,23,42,0.08), 8, 0, 0, 2); }
            .agent-user-text { -fx-text-fill: #0f172a; -fx-font-size: 13px; }
            .agent-text { -fx-fill: #111827; -fx-font-size: 13px; }
            .agent-text-bold { -fx-fill: #111827; -fx-font-weight: bold; -fx-font-size: 13px; }
            .agent-h2 { -fx-font-size: 17px; }
            .agent-h3 { -fx-font-size: 15px; }
            .agent-code-inline { -fx-font-family: "Consolas"; -fx-fill: #1f2937; -fx-font-size: 12px; }
            .agent-code-block { -fx-background-color: #eef2f7; -fx-background-radius: 8px; -fx-padding: 8px; }
            .agent-code-text { -fx-font-family: "Consolas"; -fx-fill: #1f2937; -fx-font-size: 12px; }
            .agent-bullet { -fx-text-fill: #111827; -fx-font-size: 13px; }
            .agent-notice { -fx-text-fill: #b45309; -fx-font-size: 12px; -fx-background-color: #fff7ed; -fx-background-radius: 8px; -fx-padding: 6px 10px; }
            .agent-input-area { -fx-padding: 12px 16px 16px 16px; -fx-background-color: #ffffff; -fx-border-color: #e5e7eb transparent transparent transparent; }
            .agent-textarea { -fx-background-color: #f7f8fa; -fx-background-radius: 12px; -fx-border-color: #dbe4ee; -fx-border-radius: 12px; -fx-padding: 4px; -fx-font-size: 13px; -fx-text-fill: #111827; }
            .agent-textarea:focused { -fx-border-color: #4d6bfe; }
            .agent-textarea .content { -fx-background-color: transparent; -fx-padding: 5px 7px 5px 7px; }
            .agent-send-button { -fx-background-color: #4d6bfe; -fx-text-fill: white; -fx-background-radius: 999px; -fx-padding: 9px 18px 9px 18px; -fx-font-weight: bold; -fx-cursor: hand; }
            .agent-send-button:hover { -fx-background-color: #3e5de0; }
            .agent-send-button:disabled { -fx-opacity: 0.5; }
            .agent-status { -fx-font-size: 11px; -fx-text-fill: #6b7280; }
            """;
}
