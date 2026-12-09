package com.plainledger.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A browser-like client for integration tests: real HTTP against the running application, with a
 * cookie jar and the SPA's CSRF handling (spec 002). It sends the raw {@code XSRF-TOKEN} cookie
 * value back in the {@code X-XSRF-TOKEN} header for every state-changing request, fetching a token
 * first when it has none.
 */
public final class ApiTestClient {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final URI base;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private final HttpClient http;

    public ApiTestClient(int port) {
        this.base = URI.create("http://localhost:" + port);
        this.http = HttpClient.newBuilder().cookieHandler(cookies).build();
    }

    public Response register(String email, String password) {
        return post("/api/auth/register", credentials(email, password));
    }

    public Response login(String email, String password) {
        return post("/api/auth/login", credentials(email, password));
    }

    public Response get(String path) {
        return send(HttpRequest.newBuilder(base.resolve(path)).GET(), null);
    }

    /** A state-changing request with a valid CSRF token. */
    public Response post(String path, Object body) {
        return send(jsonPost(path, body), csrfToken());
    }

    /** A state-changing request with the given CSRF header value, or none if {@code null}. */
    public Response postWithCsrfHeader(String path, Object body, String csrfHeader) {
        return send(jsonPost(path, body), csrfHeader);
    }

    public Optional<String> cookie(String name) {
        return cookies.getCookieStore().get(base).stream()
                .filter(cookie -> cookie.getName().equals(name))
                .map(HttpCookie::getValue)
                .findFirst();
    }

    /**
     * Puts a cookie in the jar, as an attacker who planted it would. It goes through the same path as
     * a server's {@code Set-Cookie}, so a later cookie with the same name replaces it, as in a browser.
     */
    public void setCookie(String name, String value) {
        try {
            cookies.put(base, Map.of("Set-Cookie", List.of(name + "=" + value + "; Path=/")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String csrfToken() {
        return cookie("XSRF-TOKEN").orElseGet(() -> {
            get("/api/auth/csrf");
            return cookie("XSRF-TOKEN").orElseThrow(() -> new IllegalStateException("No XSRF-TOKEN cookie"));
        });
    }

    private HttpRequest.Builder jsonPost(String path, Object body) {
        return HttpRequest.newBuilder(base.resolve(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
    }

    private Response send(HttpRequest.Builder request, String csrfHeader) {
        request.header("Accept", "application/json");
        if (csrfHeader != null) {
            request.header("X-XSRF-TOKEN", csrfHeader);
        }
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Response(response.statusCode(), response.headers(), response.body());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, String> credentials(String email, String password) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("password", password);
        return body;
    }

    /** Status, headers and body of one response. */
    public record Response(int status, HttpHeaders headers, String body) {

        public JsonNode json() {
            return JSON.readTree(body);
        }

        public String contentType() {
            return headers.firstValue("Content-Type").orElse("");
        }

        public Optional<String> header(String name) {
            return headers.firstValue(name);
        }

        /** The raw {@code Set-Cookie} header for a cookie, with its attributes. */
        public Optional<String> setCookie(String name) {
            List<String> all = headers.allValues("Set-Cookie");
            return all.stream().filter(value -> value.startsWith(name + "=")).findFirst();
        }
    }
}
