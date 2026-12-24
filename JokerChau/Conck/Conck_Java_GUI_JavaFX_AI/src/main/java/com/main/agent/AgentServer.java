package com.main.agent;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import javafx.application.Platform;

import java.io.IOException;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 本地 Agent HTTP 接口：只监听 127.0.0.1，请求必须带 token，并在执行前弹出同意窗口。
 *
 * POST /agent
 * Header: X-Agent-Token: <token>
 * Body: {"operations":[{"op":"search_contacts","arguments":{"query":"张"}}]}
 *
 * 启动后会在运行目录写入 agent-api.json，里面包含 url 和 token。
 */
public final class AgentServer {
    public static final String TOKEN_HEADER = "X-Agent-Token";
    private static final int FIRST_PORT = 17888;
    private static final int LAST_PORT = 17898;
    private static final int MAX_OPERATIONS = 30;

    private final AgentHost host;
    private final Gson gson = new Gson();
    private final String token = generateToken();
    private HttpServer server;
    private ExecutorService executor;
    private Path discoveryFile;
    private int port = -1;

    public AgentServer(AgentHost host) {
        this.host = host;
    }

    public synchronized void start(Path discoveryFile) throws IOException {
        if (server != null) return;
        this.discoveryFile = discoveryFile;
        IOException last = null;
        for (int candidate = FIRST_PORT; candidate <= LAST_PORT; candidate++) {
            try {
                HttpServer created = HttpServer.create(
                        new InetSocketAddress("127.0.0.1", candidate), 0);
                server = created;
                port = candidate;
                break;
            } catch (BindException ex) {
                last = ex;
            }
        }
        if (server == null) {
            throw last == null ? new IOException("没有可用的本地端口") : last;
        }
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "conck-agent-http");
            thread.setDaemon(true);
            return thread;
        });
        server.setExecutor(executor);
        server.createContext("/agent", this::handle);
        server.start();
        writeDiscovery();
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        if (discoveryFile != null) {
            try {
                Files.deleteIfExists(discoveryFile);
            } catch (IOException ignored) {
            }
        }
        port = -1;
    }

    public String token() {
        return token;
    }

    public int port() {
        return port;
    }

    private void writeDiscovery() {
        if (discoveryFile == null) return;
        try {
            JsonObject info = new JsonObject();
            info.addProperty("url", "http://127.0.0.1:" + port + "/agent");
            info.addProperty("token", token);
            info.addProperty("protocol", "Conck Agent HTTP JSON v1");
            Path parent = discoveryFile.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Files.writeString(discoveryFile, gson.toJson(info), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            System.err.println("Agent API: failed to write discovery file: " + ex.getMessage());
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, error(false, false, "只支持 POST 请求"));
                return;
            }
            String supplied = exchange.getRequestHeaders().getFirst(TOKEN_HEADER);
            if (supplied == null || !constantTimeEquals(supplied, token)) {
                send(exchange, 401, error(false, false, "token 无效；请读取运行目录的 agent-api.json"));
                return;
            }
            byte[] body = exchange.getRequestBody().readAllBytes();
            JsonObject request;
            try {
                JsonElement parsed = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
                if (parsed == null || !parsed.isJsonObject()) throw new IllegalArgumentException("请求体必须是 JSON 对象");
                request = parsed.getAsJsonObject();
            } catch (Exception ex) {
                send(exchange, 400, error(false, false, "请求 JSON 无效：" + ex.getMessage()));
                return;
            }
            if (!request.has("operations") || !request.get("operations").isJsonArray()) {
                send(exchange, 400, error(false, false, "缺少 operations 数组"));
                return;
            }
            JsonArray operationArray = request.getAsJsonArray("operations");
            if (operationArray.isEmpty() || operationArray.size() > MAX_OPERATIONS) {
                send(exchange, 400, error(false, false, "operations 数量必须在 1 到 " + MAX_OPERATIONS + " 之间"));
                return;
            }

            List<String> opCodes = new ArrayList<>();
            List<JsonObject> operations = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (JsonElement element : operationArray) {
                if (!element.isJsonObject()) {
                    send(exchange, 400, error(false, false, "operations 的每一项都必须是对象"));
                    return;
                }
                JsonObject operation = element.getAsJsonObject().deepCopy();
                if (!operation.has("op") || !operation.get("op").isJsonPrimitive()
                        || !operation.get("op").getAsJsonPrimitive().isString()) {
                    send(exchange, 400, error(false, false, "每个操作必须包含字符串字段 op"));
                    return;
                }
                String op = operation.get("op").getAsString();
                String label = displayName(op);
                if (label == null) {
                    send(exchange, 400, error(false, false, "未知操作：" + op));
                    return;
                }
                JsonObject arguments = new JsonObject();
                if (operation.has("arguments")) {
                    if (!operation.get("arguments").isJsonObject()) {
                        send(exchange, 400, error(false, false, op + " 的 arguments 必须是对象"));
                        return;
                    }
                    arguments = operation.getAsJsonObject("arguments");
                } else {
                    operation.remove("op");
                    arguments = operation;
                }
                opCodes.add(op);
                operations.add(arguments);
                labels.add(label);
            }

            boolean approved;
            try {
                approved = onFx(() -> host.confirmAgentOperations(labels));
            } catch (Exception ex) {
                send(exchange, 500, error(false, false, "等待用户确认失败：" + shortMessage(ex)));
                return;
            }
            if (!approved) {
                JsonObject denied = error(false, false, "用户拒绝了操作");
                denied.addProperty("approved", false);
                send(exchange, 200, denied);
                return;
            }

            JsonArray results = new JsonArray();
            boolean allSucceeded = true;
            for (int i = 0; i < operations.size(); i++) {
                String op = opCodes.get(i);
                JsonObject arguments = operations.get(i);
                JsonObject result = new JsonObject();
                result.addProperty("op", op);
                try {
                    JsonElement data = onFx(() -> host.executeAgentOperation(op, arguments));
                    result.addProperty("ok", true);
                    if (data != null) result.add("data", data);
                } catch (Exception ex) {
                    result.addProperty("ok", false);
                    result.addProperty("error", shortMessage(ex));
                    allSucceeded = false;
                }
                results.add(result);
            }

            JsonObject response = new JsonObject();
            response.addProperty("ok", allSucceeded);
            response.addProperty("approved", true);
            response.add("results", results);
            send(exchange, 200, response);
        } catch (Throwable t) {
            try {
                send(exchange, 500, error(false, false, "服务内部错误：" + shortMessage(t)));
            } catch (IOException ignored) {
            }
        } finally {
            exchange.close();
        }
    }

    private JsonObject error(boolean ok, boolean approved, String message) {
        JsonObject obj = new JsonObject();
        obj.addProperty("ok", ok);
        obj.addProperty("approved", approved);
        obj.addProperty("error", message);
        return obj;
    }

    private void send(HttpExchange exchange, int status, JsonElement body) throws IOException {
        byte[] bytes = gson.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private <T> T onFx(Callable<T> task) throws Exception {
        if (Platform.isFxApplicationThread()) return task.call();
        FutureTask<T> future = new FutureTask<>(task);
        Platform.runLater(future);
        try {
            return future.get(180, TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            future.cancel(false);
            throw new Exception("等待用户处理超时");
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof Exception exception) throw exception;
            throw new Exception(cause);
        }
    }

    /** 操作代码对应的中文确认名；null 表示未知操作。 */
    public static String displayName(String op) {
        if (op == null) return null;
        return switch (op) {
            case "list_contacts", "search_contacts", "get_contact" -> "查询联系人";
            case "add_contact" -> "添加联系人";
            case "update_contact" -> "修改联系人";
            case "add_tags" -> "添加标签";
            case "delete_contact" -> "删除联系人";
            default -> null;
        };
    }

    private static String generateToken() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int diff = 0;
        for (int i = 0; i < a.length(); i++) diff |= a.charAt(i) ^ b.charAt(i);
        return diff == 0;
    }

    private static String shortMessage(Throwable t) {
        return t.getMessage() == null || t.getMessage().isBlank()
                ? t.getClass().getSimpleName() : t.getMessage();
    }
}
