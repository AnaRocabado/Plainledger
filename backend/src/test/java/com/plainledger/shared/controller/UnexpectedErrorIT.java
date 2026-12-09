package com.plainledger.shared.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainledger.TestcontainersConfiguration;
import com.plainledger.testsupport.ApiTestClient;
import com.plainledger.testsupport.ApiTestClient.Response;
import com.plainledger.testsupport.Verifies;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.JsonNode;

/**
 * Unexpected errors through a real HTTP server, for a logged-in client: MockMvc cannot show this,
 * because it neither runs the servlet container's error page nor the filters outside Spring MVC.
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

    @Autowired
    JdbcClient jdbc;

    private ApiTestClient client;

    @RestController
    static class FailingController {

        @GetMapping("/api/test/controller-error")
        String fail() {
            throw new IllegalStateException("database password is " + SECRET);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingFilterConfiguration {

        /** Fails outside Spring MVC, after the security filters, the way a custom filter could. */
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

    @BeforeEach
    void logIn() {
        jdbc.sql("delete from spring_session").update();
        jdbc.sql("delete from app_user").update();
        client = new ApiTestClient(port);
        assertThat(client.register("ana@example.com", "correct horse battery staple")
                        .status())
                .isEqualTo(201);
    }

    @Test
    void exceptionInAControllerIsAGenericProblemDetails500() {
        assertGenericProblem500(client.get("/api/test/controller-error"), "/api/test/controller-error");
    }

    @Test
    void exceptionOutsideSpringMvcIsAGenericProblemDetails500() {
        assertGenericProblem500(client.get("/api/test/filter-error"), "/api/test/filter-error");
    }

    private static void assertGenericProblem500(Response response, String requestedPath) {
        assertThat(response.status()).isEqualTo(500);
        assertThat(response.contentType()).startsWith("application/problem+json");
        JsonNode body = response.json();
        assertThat(body.get("status").asInt()).isEqualTo(500);
        assertThat(body.get("detail").asString()).isEqualTo("An unexpected error occurred.");
        assertThat(body.get("instance").asString()).isEqualTo(requestedPath);
        assertThat(response.body()).doesNotContain(SECRET, "IllegalStateException", "at com.", "trace");
    }
}
