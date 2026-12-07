package com.plainledger.shared.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainledger.testsupport.Verifies;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest
@Import(ProblemDetailsTest.ProbeController.class)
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
    }

    @Test
    @Verifies("FOUND-AC-05")
    void unknownApiPathIsAProblemDetails404WithoutStackTrace() {
        var response = assertThat(mvc.get().uri("/api/does-not-exist"));

        response.hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 404}");
        response.bodyJson().doesNotHavePath("$.trace");
        response.bodyJson().doesNotHavePath("$.exception");
        response.bodyText().doesNotContain("at com.", "at org.");
    }

    /** Regression guard: the catch-all for unexpected errors must not turn framework errors into a 500. */
    @Test
    void wrongMethodIsAProblemDetails405() {
        var response = assertThat(mvc.post().uri("/api/test/get-only"));

        response.hasStatus(HttpStatus.METHOD_NOT_ALLOWED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 405}");
    }

    /** Regression guard, as above. */
    @Test
    void unsupportedContentTypeIsAProblemDetails415() {
        var response = assertThat(mvc.post()
                .uri("/api/test/json-only")
                .contentType(MediaType.TEXT_PLAIN)
                .content("not json"));

        response.hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 415}");
    }
}
