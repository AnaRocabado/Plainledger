package com.plainledger.accounts.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainledger.TestcontainersConfiguration;
import com.plainledger.testsupport.ApiTestClient;
import com.plainledger.testsupport.ApiTestClient.Response;
import com.plainledger.testsupport.Verifies;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

/** Registration, login and the current account through real HTTP, as the web app uses them. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class AuthenticationIT {

    private static final String PASSWORD = "correct horse battery staple";

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    private ApiTestClient visitor;

    @BeforeEach
    void startFromAnEmptyDatabase() {
        jdbc.sql("delete from spring_session").update();
        jdbc.sql("delete from app_user").update();
        visitor = new ApiTestClient(port);
    }

    @Test
    @Verifies("ACCT-AC-01")
    void registeringCreatesTheAccountAndLogsTheVisitorIn() {
        Response registered = visitor.register(" Ana@Example.COM ", PASSWORD);

        assertThat(registered.status()).isEqualTo(201);
        assertThat(registered.header("Location")).contains("/api/me");
        assertThat(propertyNames(registered.json())).containsExactlyInAnyOrder("id", "email");
        assertThat(registered.json().get("email").asString()).isEqualTo("ana@example.com");
        assertThat(registered.body()).doesNotContain(PASSWORD).doesNotContainIgnoringCase("argon2");

        Response me = visitor.get("/api/me");
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.json().get("id").asString())
                .isEqualTo(registered.json().get("id").asString());
    }

    @Test
    @Verifies("ACCT-AC-02")
    void registeringAnEmailThatAlreadyHasAnAccountIsAConflict() {
        visitor.register("ana@example.com", PASSWORD);

        Response duplicate = new ApiTestClient(port).register("ANA@example.com", PASSWORD);

        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.contentType()).startsWith("application/problem+json");
        assertThat(duplicate.json().get("detail").asString()).isEqualTo("An account with this email already exists.");
        assertThat(jdbc.sql("select count(*) from app_user").query(Long.class).single())
                .isEqualTo(1);
    }

    @Test
    @Verifies("ACCT-AC-05")
    void loginGivesANewSessionIdentifierInAnHttpOnlySameSiteCookie() {
        new ApiTestClient(port).register("ana@example.com", PASSWORD);
        visitor.setCookie("SESSION", "planted-by-an-attacker");

        Response login = visitor.login("ANA@example.com", PASSWORD);

        assertThat(login.status()).isEqualTo(200);
        assertThat(login.json().get("email").asString()).isEqualTo("ana@example.com");
        assertThat(login.setCookie("SESSION"))
                .hasValueSatisfying(
                        cookie -> assertThat(cookie).contains("HttpOnly").containsIgnoringCase("SameSite=Lax"));
        String afterFirstLogin = visitor.cookie("SESSION").orElseThrow();
        assertThat(afterFirstLogin).isNotEqualTo("planted-by-an-attacker");

        visitor.login("ana@example.com", PASSWORD);
        String afterSecondLogin = visitor.cookie("SESSION").orElseThrow();

        assertThat(afterSecondLogin).isNotEqualTo(afterFirstLogin);
        ApiTestClient replay = new ApiTestClient(port);
        replay.setCookie("SESSION", afterFirstLogin);
        assertThat(replay.get("/api/me").status()).isEqualTo(401);
        assertThat(visitor.get("/api/me").status()).isEqualTo(200);
    }

    @Test
    @Verifies("ACCT-AC-06")
    void aFailedLoginLooksTheSameForAWrongPasswordAndAnUnknownEmail() {
        new ApiTestClient(port).register("ana@example.com", PASSWORD);

        Response wrongPassword = visitor.login("ana@example.com", "not the right password");
        Response unknownEmail = new ApiTestClient(port).login("nobody@example.com", PASSWORD);

        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(unknownEmail.status()).isEqualTo(401);
        assertThat(wrongPassword.contentType()).startsWith("application/problem+json");
        assertThat(wrongPassword.json().get("detail").asString()).isEqualTo("Email or password is incorrect.");
        assertThat(wrongPassword.body()).isEqualTo(unknownEmail.body());
        assertThat(visitor.get("/api/me").status()).isEqualTo(401);
    }

    @Test
    @Verifies("ACCT-AC-07")
    void theCurrentAccountIsTheLoggedInUserAndNothingElse() {
        JsonNode registered = visitor.register("ana@example.com", PASSWORD).json();
        new ApiTestClient(port).register("bob@example.com", PASSWORD);

        Response me = visitor.get("/api/me");

        assertThat(me.status()).isEqualTo(200);
        assertThat(propertyNames(me.json())).containsExactlyInAnyOrder("id", "email");
        assertThat(me.json().get("id").asString())
                .isEqualTo(registered.get("id").asString());
        assertThat(me.json().get("email").asString()).isEqualTo("ana@example.com");

        Response anonymous = new ApiTestClient(port).get("/api/me");
        assertThat(anonymous.status()).isEqualTo(401);
        assertThat(anonymous.contentType()).startsWith("application/problem+json");
    }

    private static List<String> propertyNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.propertyNames().forEach(names::add);
        return names;
    }
}
