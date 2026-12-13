package scout24.techChallenge.support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Minimal local HTTP server so tests never depend on the real internet. */
public class StubHttpServer implements AutoCloseable {

    private final HttpServer server;

    public StubHttpServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
    }

    /** Serves {@code body} as text/html with {@code status} on {@code path}. */
    public StubHttpServer route(String path, int status, String body) {
        return route(path, status, body, null);
    }

    /** Same as {@link #route(String, int, String)} with an optional Location header. */
    public StubHttpServer route(String path, int status, String body, String location) {
        server.createContext(path, exchange -> {
            if (!exchange.getRequestURI().getPath().equals(path)) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            if (location != null) {
                exchange.getResponseHeaders().add("Location", location);
            }
            boolean head = "HEAD".equals(exchange.getRequestMethod());
            exchange.sendResponseHeaders(status, head || bytes.length == 0 ? -1 : bytes.length);
            if (!head && bytes.length > 0) {
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            }
            exchange.close();
        });
        return this;
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** Base url using the IP address (passes commons-validator's UrlValidator). */
    public String ipUrl(String path) {
        return "http://127.0.0.1:" + port() + path;
    }

    /** Base url using "localhost": a different host than {@link #ipUrl}, so it counts as external. */
    public String localhostUrl(String path) {
        return "http://localhost:" + port() + path;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
