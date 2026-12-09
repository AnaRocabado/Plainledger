package com.plainledger.shared.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.plainledger.shared.security.SecurityConfiguration;
import com.plainledger.testsupport.Verifies;
import java.math.BigDecimal;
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

/**
 * The decimal contract as seen through the real Spring MVC message conversion, by an authenticated
 * client with a CSRF token (spec 002 secures every API endpoint).
 */
@WebMvcTest(DecimalJsonWebTest.EchoController.class)
@Import({DecimalJsonWebTest.EchoController.class, SecurityConfiguration.class})
class DecimalJsonWebTest {

    @Autowired
    MockMvcTester mvc;

    record Amount(BigDecimal value) {}

    @RestController
    static class EchoController {

        @GetMapping("/api/test/decimal")
        Amount sample() {
            return new Amount(new BigDecimal("1E-8"));
        }

        @PostMapping("/api/test/decimal")
        Amount echo(@RequestBody Amount amount) {
            return amount;
        }
    }

    @Test
    @Verifies("FOUND-AC-06")
    void responsesCarryDecimalsAsPlainStrings() {
        assertThat(mvc.get().uri("/api/test/decimal").with(user("ana")))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"value\": \"0.00000001\"}");
    }

    @Test
    @Verifies("FOUND-AC-07")
    void requestsWithDecimalStringsAreAcceptedExactly() {
        assertThat(post("{\"value\": \"0.1\"}")).hasStatusOk().bodyJson().isLenientlyEqualTo("{\"value\": \"0.1\"}");
    }

    @Test
    @Verifies("FOUND-AC-07")
    void requestsWithJsonNumbersAreRejectedAsProblemDetails() {
        assertRejectedAsProblemDetails(post("{\"value\": 0.1}"));
    }

    @Test
    @Verifies("FOUND-AC-07")
    void requestsWithExponentNotationAreRejectedAsProblemDetails() {
        assertRejectedAsProblemDetails(post("{\"value\": \"1e-8\"}"));
    }

    @Test
    @Verifies("FOUND-AC-07")
    void requestsWithTooLongDecimalsAreRejectedAsProblemDetails() {
        assertRejectedAsProblemDetails(post("{\"value\": \"" + "7".repeat(101) + "\"}"));
    }

    /** 400 Problem Details that reveal nothing about the parser or the code. */
    private void assertRejectedAsProblemDetails(MockMvcTester.MockMvcRequestBuilder request) {
        var response = assertThat(request);
        response.hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().isLenientlyEqualTo("{\"status\": 400}");
        response.bodyText().doesNotContain("tools.jackson", "Exception", "at com.", "at org.");
    }

    private MockMvcTester.MockMvcRequestBuilder post(String body) {
        return mvc.post()
                .uri("/api/test/decimal")
                .with(user("ana"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
