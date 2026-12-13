package scout24.techChallenge.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.ServerSocket;
import java.net.URI;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import scout24.techChallenge.support.StubHttpServer;

@SpringBootTest
@AutoConfigureMockMvc
class UrlContentResourceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private StubHttpServer server;

    @BeforeEach
    void start() throws Exception {
        server = new StubHttpServer()
                .route("/ok", 200, "ok")
                .route("/missing", 404, "")
                .route("/error", 500, "");
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private ResultActions analyse(String url) throws Exception {
        return mockMvc.perform(post("/urlContent")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("url", url))));
    }

    @Test
    void returnsPageInformation() throws Exception {
        server.route("/page", 200, """
                <!DOCTYPE html>
                <html><head><title>Test page</title></head><body>
                  <h1>a</h1><h1>b</h1><h2>c</h2><h3>d</h3><h3>e</h3><h3>f</h3><h6>g</h6>
                  <form><input type="text" name="user"><input type="PASSWORD" name="pwd"></form>
                  <a href="/ok">relative internal</a>
                  <a href="%s">absolute internal</a>
                  <a href="%s">external</a>
                </body></html>
                """.formatted(server.ipUrl("/missing"), server.localhostUrl("/ok")));

        analyse(server.ipUrl("/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.entity.title").value("Test page"))
                .andExpect(jsonPath("$.entity.version").value("<!doctype html>"))
                .andExpect(jsonPath("$.entity.headingTags.h1").value(2))
                .andExpect(jsonPath("$.entity.headingTags.h2").value(1))
                .andExpect(jsonPath("$.entity.headingTags.h3").value(3))
                .andExpect(jsonPath("$.entity.headingTags.h4").value(0))
                .andExpect(jsonPath("$.entity.headingTags.h5").value(0))
                .andExpect(jsonPath("$.entity.headingTags.h6").value(1))
                .andExpect(jsonPath("$.entity.hasLoginForm").value(true))
                .andExpect(jsonPath("$.entity.internalLinks").value(2))
                .andExpect(jsonPath("$.entity.externalLinks").value(1))
                .andExpect(jsonPath("$.entity.hyperLinksMap['" + server.ipUrl("/ok") + "']").value(200))
                .andExpect(jsonPath("$.entity.hyperLinksMap['" + server.ipUrl("/missing") + "']").value(404))
                .andExpect(jsonPath("$.entity.hyperLinksMap['" + server.localhostUrl("/ok") + "']").value(200));
    }

    @Test
    void pageWithoutDoctypeFormOrLinks() throws Exception {
        server.route("/plain", 200,
                "<html><head><title>Plain</title></head><body><input type='text'></body></html>");

        analyse(server.ipUrl("/plain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entity.version").doesNotExist())
                .andExpect(jsonPath("$.entity.hasLoginForm").value(false))
                .andExpect(jsonPath("$.entity.internalLinks").value(0))
                .andExpect(jsonPath("$.entity.hyperLinksMap").isEmpty());
    }

    /** Regression: the old chunking skipped links between chunks and checked nothing for 1 link. */
    @Test
    void checksEveryLinkAcrossMultipleChunks() throws Exception {
        int linkCount = UrlContentResource.LINKS_PER_TASK * 2 + 5;
        for (int i = 0; i < linkCount; i++) {
            server.route("/link" + i, 200, "ok");
        }
        String anchors = IntStream.range(0, linkCount)
                .mapToObj(i -> "<a href=\"/link" + i + "\">" + i + "</a>")
                .collect(Collectors.joining());
        server.route("/many", 200, "<html><body>" + anchors + "</body></html>");

        ResultActions result = analyse(server.ipUrl("/many"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entity.internalLinks").value(linkCount));
        for (int i = 0; i < linkCount; i++) {
            result.andExpect(jsonPath("$.entity.hyperLinksMap['" + server.ipUrl("/link" + i) + "']").value(200));
        }
    }

    @Test
    void checksASingleLink() throws Exception {
        server.route("/single", 200, "<html><body><a href=\"/ok\">only</a></body></html>");

        analyse(server.ipUrl("/single"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entity.hyperLinksMap['" + server.ipUrl("/ok") + "']").value(200));
    }

    @Test
    void domainIgnoresLeadingWww() {
        assertThat(UrlContentResource.domainOf(URI.create("https://www.example.com/a"))).isEqualTo("example.com");
        assertThat(UrlContentResource.domainOf(URI.create("https://shop.example.com/"))).isEqualTo("shop.example.com");
        assertThat(UrlContentResource.domainOf(URI.create("https://WWW.Example.COM/"))).isEqualTo("example.com");
        assertThat(UrlContentResource.domainOf(URI.create("mailto:someone@example.com"))).isNull();
    }

    /** Regression: classification used href.contains(domain), so any url mentioning the domain was internal. */
    @Test
    void classifiesLinksByHost() {
        assertThat(UrlContentResource.isInternal("https://www.example.com/a", "example.com")).isTrue();
        assertThat(UrlContentResource.isInternal("https://shop.example.com/", "example.com")).isTrue();
        assertThat(UrlContentResource.isInternal("https://other.com/?ref=example.com", "example.com")).isFalse();
        assertThat(UrlContentResource.isInternal("https://notexample.com/", "example.com")).isFalse();
        assertThat(UrlContentResource.isInternal("https://example.com.evil.org/", "example.com")).isFalse();
        assertThat(UrlContentResource.isInternal("mailto:someone@example.com", "example.com")).isFalse();
        assertThat(UrlContentResource.isInternal("http://bad host/", "example.com")).isFalse();
    }

    @Test
    void followsRedirectsToThePage() throws Exception {
        server.route("/final", 200, "<html><head><title>Final</title></head></html>")
                .route("/hop2", 302, "", "/final")
                .route("/hop1", 301, "", server.ipUrl("/hop2"));

        analyse(server.ipUrl("/hop1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entity.title").value("Final"));
    }

    @Test
    void givesUpAfterTooManyRedirects() throws Exception {
        server.route("/loop", 302, "", "/loop");

        analyse(server.ipUrl("/loop"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errorMessage[0]", containsString("Too many redirects")));
    }

    @Test
    void rejectsInvalidUrl() throws Exception {
        analyse("not a url")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorMessage", hasItem("Not a valid Url")));
    }

    @Test
    void reportsErrorWhenPageReturnsErrorStatus() throws Exception {
        analyse(server.ipUrl("/error"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorMessage[0]", containsString("Unable to fetch url")))
                .andExpect(jsonPath("$.entity").doesNotExist());
    }

    @Test
    void reportsErrorWhenHostIsUnreachable() throws Exception {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }

        analyse("http://127.0.0.1:" + closedPort + "/")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.success").value(false));
    }
}
