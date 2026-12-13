package scout24.techChallenge.rest;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import scout24.techChallenge.support.StubHttpServer;

/** The endpoint with the url guard switched on, as in production. */
@SpringBootTest(properties = "urlcheck.allow-private-addresses=false")
@AutoConfigureMockMvc
class UrlContentResourceGuardTest {

    @Autowired
    private MockMvc mockMvc;

    private StubHttpServer server;

    @BeforeEach
    void start() throws Exception {
        server = new StubHttpServer().route("/page", 200, "<html><title>internal</title></html>");
    }

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    void refusesUrlsOnTheInternalNetwork() throws Exception {
        mockMvc.perform(post("/urlContent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + server.ipUrl("/page") + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorMessage[0]", containsString("non-public address")));
    }
}
