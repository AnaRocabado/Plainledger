package com.plainledger.shared.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.plainledger.shared.security.SecurityConfiguration;
import com.plainledger.testsupport.Verifies;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(ProblemDetailsTest.ProbeController.class)
@Import({ProblemDetailsTest.ProbeController.class, SecurityConfiguration.class})
class ProblemDetailsTest {

    @Autowired
    MockMvcTester mvc;

    @RestController
    static class ProbeController {

        @GetMapping("/api/test/get-only")
        String getOnly() {
            return "ok";
        }

        @PostMapping(path = "/api/test/json-only", consumes = MediaType.APPLICATION_JSON_VALUE)
        String jsonOnly(@RequestBody String body) {
            return body;
        }

        @GetMapping("/api/test/denied")
        String denied() {
            throw new AccessDeniedException("not for you");
        }
    }

    /** FOUND-AC-05, amended by spec 002 (Q7): unknown paths are 404 for authenticated clients. */
    @Test
    @Verifies("FOUND-AC-05")
    void unknownApiPathIsAProblemDetails404WithoutStackTrace() {
        var response = assertThat(mvc.get().uri("/api/does-not-exist").with(user("ana")));

        response.hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 404}");
        response.bodyJson().doesNotHavePath("$.trace");
        response.bodyJson().doesNotHavePath("$.exception");
        response.bodyText().doesNotContain("at com.", "at org.");
    }

    /** Without a session, the API does not reveal which paths exist (spec 002, Q7). */
    @Test
    @Verifies("ACCT-AC-10")
    void unknownApiPathIsA401ForAnonymousClients() {
        var response = assertThat(mvc.get().uri("/api/does-not-exist"));

        response.hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 401, \"detail\": \"Authentication required.\"}");
    }

    /** Regression guard: the catch-all for unexpected errors must not turn framework errors into a 500. */
    @Test
    void wrongMethodIsAProblemDetails405() {
        var response = assertThat(
                mvc.post().uri("/api/test/get-only").with(user("ana")).with(csrf()));

        response.hasStatus(HttpStatus.METHOD_NOT_ALLOWED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 405}");
    }

    /** Regression guard, as above. */
    @Test
    void unsupportedContentTypeIsAProblemDetails415() {
        var response = assertThat(mvc.post()
                .uri("/api/test/json-only")
                .with(user("ana"))
                .with(csrf())
                .contentType(MediaType.TEXT_PLAIN)
                .content("not json"));

        response.hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 415}");
    }

    /** Follow-up from spec 001: security exceptions reach Spring Security instead of becoming a 500. */
    @Test
    void accessDeniedInAControllerIsAProblemDetails403() {
        var response = assertThat(mvc.get().uri("/api/test/denied").with(user("ana")));

        response.hasStatus(HttpStatus.FORBIDDEN).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 403}");
    }
}
