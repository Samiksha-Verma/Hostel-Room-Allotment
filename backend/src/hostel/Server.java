package hostel;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;

/** Routes /api/* to resources and serves the built React app for everything else. */
final class Server implements HttpHandler {
    private final Map<String, Resource> routes;
    private final Path staticRoot;

    Server(Map<String, Resource> routes, Path staticRoot) {
        this.routes = routes;
        this.staticRoot = staticRoot;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        ex.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
        try {
            if (ex.getRequestMethod().equalsIgnoreCase("OPTIONS")) { send(ex, 204, "text/plain", new byte[0]); return; }
            String path = ex.getRequestURI().getPath();
            if (path.equals("/api") || path.startsWith("/api/")) api(ex);
            else staticFile(ex, path);
        } finally {
            ex.close();
        }
    }

    private void api(HttpExchange ex) throws IOException {
        int status;
        Object out;
        try {
            Req req = Req.from(ex);
            Resource res = routes.get(req.resource);
            if (res == null) throw ApiException.notFound("Unknown API route");
            out = res.handle(req);
            status = req.status;
        } catch (ApiException e) {
            status = e.status;
            out = Map.of("error", e.getMessage());
        } catch (Exception e) {
            RuntimeException translated = e instanceof SQLException se ? Db.translate(se) : null;
            if (translated instanceof ApiException ae) {
                status = ae.status;
                out = Map.of("error", ae.getMessage());
            } else {
                e.printStackTrace();
                status = 500;
                out = Map.of("error", "Something went wrong on the server. Check the backend console for details");
            }
        }
        send(ex, status, "application/json; charset=utf-8", Json.write(out).getBytes(StandardCharsets.UTF_8));
    }

    private void staticFile(HttpExchange ex, String urlPath) throws IOException {
        if (staticRoot == null) {
            String msg = "Hostel Allotment API is running. The React app is not built yet (see README).";
            send(ex, 200, "text/plain; charset=utf-8", msg.getBytes(StandardCharsets.UTF_8));
            return;
        }
        Path file = staticRoot.resolve(urlPath.substring(1)).normalize();
        if (!file.startsWith(staticRoot) || !Files.isRegularFile(file)) {
            // Single-page app: unknown paths without an extension fall back to index.html
            file = urlPath.contains(".") ? null : staticRoot.resolve("index.html");
        }
        if (file == null || !Files.isRegularFile(file)) { send(ex, 404, "text/plain", "Not found".getBytes()); return; }
        send(ex, 200, contentType(file.getFileName().toString()), Files.readAllBytes(file));
    }

    private static String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".woff2")) return "font/woff2";
        if (n.endsWith(".woff")) return "font/woff";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".json")) return "application/json";
        return "application/octet-stream";
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        boolean empty = status == 204 || body.length == 0;
        ex.sendResponseHeaders(status, empty ? -1 : body.length);
        if (!empty) try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }
}
