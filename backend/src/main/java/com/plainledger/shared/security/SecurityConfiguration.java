package com.plainledger.shared.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * The API is secure by default (spec 002, FR-7): every request needs a session, except the explicit
 * public list below. Unknown paths therefore answer {@code 401} to anonymous clients, so the API
 * does not reveal which endpoints exist (Q7).
 *
 * <ul>
 *   <li>CSRF, SPA style: the token travels in the {@code XSRF-TOKEN} cookie and must come back in
 *       the {@code X-XSRF-TOKEN} header on every state-changing request, login and registration
 *       included (FR-6).
 *   <li>{@code 401} and {@code 403} are Problem Details (FR-8).
 *   <li>No form login, HTTP Basic or saved requests: the API never redirects. Login and logout are
 *       JSON endpoints in the {@code accounts} feature.
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, JsonMapper json) throws Exception {
        return http.authorizeHttpRequests(requests -> requests
                        // The container's error page must render for everyone (spec 001, FOUND-AC-10).
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf", "/actuator/health")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .csrf(csrf -> csrf.spa())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new ProblemDetailsAuthenticationEntryPoint(json))
                        .accessDeniedHandler(new ProblemDetailsAccessDeniedHandler(json)))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable) // a JSON logout endpoint comes with task T5
                .requestCache(cache -> cache.disable())
                .build();
    }
}
