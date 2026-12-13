package scout24.techChallenge.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ServerSocket;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import scout24.techChallenge.security.UrlGuard;
import scout24.techChallenge.support.StubHttpServer;

class HyperLinksTaskTest {

    private static final UrlGuard ALLOW_ALL = new UrlGuard(true);

    private StubHttpServer server;

    @BeforeEach
    void start() throws Exception {
        server = new StubHttpServer()
                .route("/ok", 200, "ok")
                .route("/missing", 404, "")
                .route("/moved", 301, "", "/ok")
                .route("/boom", 500, "");
    }

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    void returnsStatusCodeOfEachLink() {
        Map<String, Integer> result = new HyperLinksTask(List.of(
                server.ipUrl("/ok"), server.ipUrl("/missing"), server.ipUrl("/boom")), ALLOW_ALL).call();

        assertThat(result).containsExactlyInAnyOrderEntriesOf(Map.of(
                server.ipUrl("/ok"), 200,
                server.ipUrl("/missing"), 404,
                server.ipUrl("/boom"), 500));
    }

    @Test
    void doesNotFollowRedirects() throws Exception {
        assertThat(HyperLinksTask.getResponseCode(server.ipUrl("/moved"))).isEqualTo(301);
    }

    @Test
    void returnsZeroForNonHttpLinks() throws Exception {
        assertThat(HyperLinksTask.getResponseCode("mailto:someone@example.com")).isZero();
    }

    @Test
    void skipsLinksThatCannotBeReached() throws Exception {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        String unreachable = "http://127.0.0.1:" + closedPort + "/";

        Map<String, Integer> result =
                new HyperLinksTask(List.of(unreachable, server.ipUrl("/ok")), ALLOW_ALL).call();

        assertThat(result).containsOnlyKeys(server.ipUrl("/ok"));
    }

    @Test
    void emptyListGivesEmptyMap() {
        assertThat(new HyperLinksTask(List.of(), ALLOW_ALL).call()).isEmpty();
    }

    @Test
    void leavesOutLinksToNonPublicAddresses() {
        Map<String, Integer> result = new HyperLinksTask(
                List.of(server.ipUrl("/ok"), "mailto:someone@example.com"), new UrlGuard(false)).call();

        assertThat(result).containsOnly(Map.entry("mailto:someone@example.com", 0));
    }
}
