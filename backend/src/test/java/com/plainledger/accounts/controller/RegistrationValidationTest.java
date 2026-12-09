package com.plainledger.accounts.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.plainledger.accounts.service.AccountService;
import com.plainledger.shared.security.SecurityConfiguration;
import com.plainledger.testsupport.Verifies;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(AuthenticationController.class)
@Import(SecurityConfiguration.class)
class RegistrationValidationTest {

    private static final String VALID_EMAIL = "ana@example.com";
    private static final String VALID_PASSWORD = "correct horse battery staple";

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    AccountService accounts;

    @MockitoBean
    AuthenticationManager authenticationManager;

    static Stream<Arguments> invalidRegistrations() {
        return Stream.of(
                Arguments.of("ana", VALID_PASSWORD, List.of("email")),
                Arguments.of("ana@exam ple.com", VALID_PASSWORD, List.of("email")),
                Arguments.of("l".repeat(61) + "@" + "d".repeat(189) + ".com", VALID_PASSWORD, List.of("email")),
                Arguments.of(VALID_EMAIL, "elevenchars", List.of("password")),
                Arguments.of(VALID_EMAIL, "p".repeat(129), List.of("password")),
                Arguments.of("", "", List.of("email", "password")),
                Arguments.of(null, null, List.of("email", "password")));
    }

    @ParameterizedTest
    @MethodSource("invalidRegistrations")
    @Verifies("ACCT-AC-03")
    void invalidInputIsABadRequestThatNamesEachInvalidField(String email, String password, List<String> fields) {
        var response = assertThat(mvc.post()
                .uri("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(email, password)));

        response.hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.bodyJson().extractingPath("$.errors[*].field").asArray().containsExactlyElementsOf(fields);
        if (password != null && !password.isEmpty()) {
            response.bodyText().doesNotContain(password);
        }
        verifyNoInteractions(accounts);
    }

    private static String json(String email, String password) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("password", password);
        return JsonMapper.builder().build().writeValueAsString(body);
    }
}
