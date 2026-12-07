package com.plainledger.shared.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainledger.TestcontainersConfiguration;
import com.plainledger.testsupport.Verifies;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Unexpected errors through a real HTTP server: MockMvc cannot show this, because it neither runs
 * the servlet container's error page nor the filters outside Spring MVC.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    TestcontainersConfiguration.class,
    UnexpectedErrorIT.FailingController.class,
    UnexpectedErrorIT.FailingFilterConfiguration.class
})
@Verifies("FOUND-AC-10")
class UnexpectedErrorIT {

    private static final String SECRET = "internal-detail-7f3a";

    @LocalServerPort
    int port;

    @RestController
    static class FailingController {

        @GetMapping("/api/test/controller-error")
        String fail() {
            throw new IllegalStateException("database password is " + SECRET);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingFilterConfiguration {

        /** Fails outside Spring MVC, the way a security filter could. */
        @Bean
        OncePerRequestFilter failingFilter() {
            return new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(
                        HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                        throws jakarta.servlet.ServletException, IOException {
                    if (request.getRequestURI().equals("/api/test/filter-error")) {
                        throw new IllegalStateException("token " + SECRET);
                    }
                    chain.doFilter(request, response);
                }
            };
        }
    }

    @Test
    void exceptionInAControllerIsAGenericProblemDetails500() throws Exception {
        assertGenericProblem500(get("/api/test/controller-error"), "/api/test/controller-error");
    }

    @Test
    void exceptionOutsideSpringMvcIsAGenericProblemDetails500() throws Exception {
        assertGenericProblem500(get("/api/test/filter-error"), "/api/test/filter-error");
    }

    private static void assertGenericProblem500(HttpResponse<String> response, String requestedPath) {
        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith("application/problem+json"));
        JsonNode body = JsonMapper.builder().build().readTree(response.body());
        assertThat(body.get("status").asInt()).isEqualTo(500);
        assertThat(body.get("detail").asString()).isEqualTo("An unexpected error occurred.");
        assertThat(body.get("instance").asString()).isEqualTo(requestedPath);
        assertThat(response.body()).doesNotContain(SECRET, "IllegalStateException", "at com.", "trace");
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "application/json")
                .GET()
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
