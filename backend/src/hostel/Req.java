package hostel;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** A parsed API request: method, path segments after /api/{resource}, query string and JSON body. */
final class Req {
    final String method;
    final String resource;
    final List<String> path;
    final Map<String, String> query;
    final Map<String, Object> body;
    int status = 200;

    private Req(String method, String resource, List<String> path, Map<String, String> query, Map<String, Object> body) {
        this.method = method; this.resource = resource; this.path = path; this.query = query; this.body = body;
    }

    @SuppressWarnings("unchecked")
    static Req from(HttpExchange ex) throws IOException {
        List<String> segs = new ArrayList<>();
        for (String s : ex.getRequestURI().getRawPath().split("/"))
            if (!s.isEmpty()) segs.add(URLDecoder.decode(s, StandardCharsets.UTF_8));
        // segs[0] == "api"
        String resource = segs.size() > 1 ? segs.get(1) : "";
        List<String> rest = segs.size() > 2 ? segs.subList(2, segs.size()) : List.of();

        Map<String, String> q = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw != null) for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
            String v = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            q.put(k, v);
        }

        Map<String, Object> body = new HashMap<>();
        String text = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (!text.isEmpty()) {
            try {
                Object parsed = Json.parse(text);
                if (parsed instanceof Map<?, ?> m) body = (Map<String, Object>) m;
                else throw ApiException.badRequest("Request body must be a JSON object");
            } catch (IllegalArgumentException | StringIndexOutOfBoundsException e) {
                throw ApiException.badRequest("Request body is not valid JSON");
            }
        }
        return new Req(ex.getRequestMethod().toUpperCase(), resource, rest, q, body);
    }

    long idAt(int i) {
        try { return Long.parseLong(path.get(i)); }
        catch (RuntimeException e) { throw ApiException.badRequest("Invalid id in the URL"); }
    }

    String text(String key, String label, boolean required, int maxLen) {
        Object v = body.get(key);
        String s = v == null ? "" : v.toString().trim();
        if (s.isEmpty()) {
            if (required) throw ApiException.badRequest(label + " is required");
            return null;
        }
        if (s.length() > maxLen) throw ApiException.badRequest(label + " must be at most " + maxLen + " characters");
        return s;
    }

    long integer(String key, String label, long min, long max) {
        Object v = body.get(key);
        String msg = label + " must be a whole number between " + min + " and " + max;
        if (v == null || v.toString().isBlank()) throw ApiException.badRequest(label + " is required");
        try {
            long n = v instanceof Number num ? num.longValue() : Long.parseLong(v.toString().trim());
            if (n < min || n > max) throw ApiException.badRequest(msg);
            return n;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest(msg);
        }
    }
}
