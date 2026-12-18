package demo;

import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

public final class ApiTest {
    private static int passed;
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static String root;

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        passed++;
        System.out.println("PASS " + name);
    }

    private static HttpResponse<String> request(String method, String path, String body, String contentType) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(root + path));
        if (contentType != null) b.header("Content-Type", contentType);
        return CLIENT.send(b.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    public static void main(String[] args) throws Exception {
        String form = "application/x-www-form-urlencoded";
        TaskStore store = new TaskStore();
        Task t = store.create("  Review Java  ", Task.Priority.LOW, 30);
        check(t.title().equals("Review Java") && t.status() == Task.Status.TODO, "domain creation and normalization");
        try { store.create(" ", Task.Priority.LOW, 1); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { check(true, "blank title rejected"); }
        try { store.create("Task", Task.Priority.LOW, 0); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { check(true, "nonpositive estimate rejected"); }
        check(store.complete(t.id()).completedAt() != null, "domain completion time");
        HttpServer server = TaskApi.start(0);
        root = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1/tasks";
        try {
            check(request("GET", "", null, null).body().equals("[]"), "empty list");
            var created = request("POST", "", "title=Review+Java&priority=HIGH&estimateMinutes=30", form);
            check(created.statusCode() == 201 && created.body().contains("\"status\":\"TODO\""), "create returns 201");
            String location = created.headers().firstValue("Location").orElseThrow();
            String id = location.substring(location.lastIndexOf('/'));
            check(request("GET", id, null, null).statusCode() == 200, "retrieve task");
            check(request("GET", "?status=TODO", null, null).body().contains("Review Java"), "list status filter");
            var updated = request("PUT", id, "title=Write+%22test%22&priority=LOW&estimateMinutes=15", form);
            check(updated.statusCode() == 200 && updated.body().contains("Write \\\"test\\\""), "update and JSON escaping");
            check(request("POST", id + "/complete", null, null).body().contains("\"status\":\"COMPLETED\""), "complete task");
            check(request("POST", id + "/complete", null, null).statusCode() == 409, "duplicate completion rejected");
            check(request("GET", "?status=TODO", null, null).body().equals("[]"), "completed task filtered");
            check(request("POST", "", "title=&priority=HIGH&estimateMinutes=30", form).statusCode() == 400, "invalid title returns 400");
            check(request("POST", "", "title=Task&priority=LOW&estimateMinutes=0", form).statusCode() == 400, "invalid estimate returns 400");
            check(request("POST", "", "{}", "application/json").statusCode() == 415, "unsupported media type");
            check(request("POST", "", "title=" + "a".repeat(9000), form).statusCode() == 413, "oversized request rejected");
            check(request("GET", "/" + UUID.randomUUID(), null, null).statusCode() == 404, "missing task returns 404");
            check(request("PATCH", id, null, null).statusCode() == 405, "unsupported method returns 405");
            check(request("DELETE", id, null, null).statusCode() == 204, "delete returns 204");
            check(request("GET", id, null, null).statusCode() == 404, "deleted task missing");
        } finally { server.stop(0); }
        System.out.println("PASS " + passed + " checks");
    }
}
