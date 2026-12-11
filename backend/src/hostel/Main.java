package hostel;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

public final class Main {
    public static void main(String[] args) throws Exception {
        Db.init();

        Map<String, Resource> routes = new HashMap<>();
        routes.put("students", new StudentApi());
        routes.put("rooms", new RoomApi());
        routes.put("allotments", new AllotmentApi());
        routes.put("reports", new ReportApi());
        routes.put("seed", new SeedApi());

        Path staticRoot = null;
        for (String candidate : new String[] {"../frontend/dist", "frontend/dist"}) {
            Path p = Paths.get(candidate).toAbsolutePath().normalize();
            if (Files.isRegularFile(p.resolve("index.html"))) { staticRoot = p; break; }
        }

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new Server(routes, staticRoot));
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("Hostel Allotment running at http://localhost:" + port);
        System.out.println(staticRoot != null ? "Serving React app from " + staticRoot : "React app not built yet: API only");
    }
}
