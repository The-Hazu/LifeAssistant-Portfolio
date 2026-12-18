package demo;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public final class TaskApi {
    private static final String ROOT = "/api/v1/tasks";
    private static final int MAX_BODY = 8192;
    private final TaskStore store = new TaskStore();

    private static final class HttpError extends RuntimeException {
        final int status;
        HttpError(int status, String message) { super(message); this.status = status; }
    }

    public static HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 16);
        TaskApi api = new TaskApi();
        server.createContext(ROOT, api::handle);
        server.start();
        return server;
    }

    public static void main(String[] args) throws IOException {
        start(8080);
        System.out.println("Task demo: http://127.0.0.1:8080" + ROOT);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            route(exchange);
        } catch (HttpError e) {
            error(exchange, e.status, e.getMessage());
        } catch (TaskStore.MissingTask e) {
            error(exchange, 404, "Task not found");
        } catch (TaskStore.Conflict e) {
            error(exchange, 409, e.getMessage());
        } catch (IllegalArgumentException e) {
            error(exchange, 400, "Invalid task fields or identifier");
        } catch (RuntimeException e) {
            error(exchange, 500, "Internal error");
        } finally {
            exchange.close();
        }
    }

    private void route(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        if (path.equals(ROOT) || path.equals(ROOT + "/")) {
            if (method.equals("GET")) {
                Map<String, String> query = fields(ex.getRequestURI().getRawQuery());
                if (query.keySet().stream().anyMatch(k -> !k.equals("status")))
                    throw new HttpError(400, "Unsupported query parameter");
                Task.Status status = query.containsKey("status") ? Task.Status.valueOf(query.get("status")) : null;
                json(ex, 200, store.list(status).stream().map(TaskApi::taskJson).collect(Collectors.joining(",", "[", "]")));
            } else if (method.equals("POST")) {
                Map<String, String> body = body(ex);
                Task task = store.create(body.get("title"), priority(body), estimate(body));
                ex.getResponseHeaders().set("Location", ROOT + "/" + task.id());
                json(ex, 201, taskJson(task));
            } else methodNotAllowed(ex, "GET, POST");
            return;
        }
        if (!path.startsWith(ROOT + "/")) throw new HttpError(404, "Route not found");
        String[] parts = path.substring(ROOT.length() + 1).split("/", -1);
        if (parts.length == 2 && parts[1].equals("complete")) {
            if (!method.equals("POST")) { methodNotAllowed(ex, "POST"); return; }
            json(ex, 200, taskJson(store.complete(UUID.fromString(parts[0]))));
            return;
        }
        if (parts.length != 1) throw new HttpError(404, "Route not found");
        UUID id = UUID.fromString(parts[0]);
        switch (method) {
            case "GET" -> json(ex, 200, taskJson(store.get(id)));
            case "PUT" -> {
                Map<String, String> body = body(ex);
                json(ex, 200, taskJson(store.update(id, body.get("title"), priority(body), estimate(body))));
            }
            case "DELETE" -> { store.delete(id); ex.sendResponseHeaders(204, -1); }
            default -> methodNotAllowed(ex, "GET, PUT, DELETE");
        }
    }

    private static Task.Priority priority(Map<String, String> body) {
        String value = body.get("priority");
        if (value == null) throw new IllegalArgumentException();
        return Task.Priority.valueOf(value);
    }

    private static int estimate(Map<String, String> body) {
        return Integer.parseInt(body.get("estimateMinutes"));
    }

    private static Map<String, String> body(HttpExchange ex) throws IOException {
        String type = ex.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.split(";", 2)[0].strip().toLowerCase(Locale.ROOT).equals("application/x-www-form-urlencoded"))
            throw new HttpError(415, "Expected form-encoded body");
        byte[] bytes = ex.getRequestBody().readNBytes(MAX_BODY + 1);
        if (bytes.length > MAX_BODY) throw new HttpError(413, "Request too large");
        Map<String, String> body = fields(new String(bytes, StandardCharsets.UTF_8));
        if (body.keySet().stream().anyMatch(k -> !k.equals("title") && !k.equals("priority") && !k.equals("estimateMinutes")))
            throw new HttpError(400, "Unsupported task field");
        return body;
    }

    private static Map<String, String> fields(String raw) {
        Map<String, String> result = new HashMap<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String pair : raw.split("&", -1)) {
            String[] item = pair.split("=", 2);
            if (item.length != 2) throw new IllegalArgumentException();
            String key = URLDecoder.decode(item[0], StandardCharsets.UTF_8);
            String value = URLDecoder.decode(item[1], StandardCharsets.UTF_8);
            if (result.putIfAbsent(key, value) != null) throw new IllegalArgumentException();
        }
        return result;
    }

    private static String quote(String s) {
        if (s == null) return "null";
        StringBuilder out = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                default -> { if (c < 32) out.append(String.format("\\u%04x", (int)c)); else out.append(c); }
            }
        }
        return out.append('"').toString();
    }

    private static String taskJson(Task t) {
        return "{\"id\":" + quote(t.id().toString()) + ",\"title\":" + quote(t.title())
                + ",\"priority\":" + quote(t.priority().name()) + ",\"status\":" + quote(t.status().name())
                + ",\"estimateMinutes\":" + t.estimateMinutes() + ",\"completedAt\":"
                + quote(t.completedAt() == null ? null : t.completedAt().toString()) + "}";
    }

    private static void methodNotAllowed(HttpExchange ex, String allowed) throws IOException {
        ex.getResponseHeaders().set("Allow", allowed);
        error(ex, 405, "Method not allowed");
    }

    private static void error(HttpExchange ex, int status, String message) throws IOException {
        json(ex, status, "{\"error\":" + quote(message) + "}");
    }

    private static void json(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
    }
}
