package br.remoto.web.security;

import br.remoto.storage.JsonCodec;
import br.remoto.web.i18n.Messages;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * No login and no accounts: each browser has its own area ({@link CallerResolver}). Spring
 * Security is here for the protection against CSRF and for the security headers, among them the
 * {@link ContentSecurityPolicy}, which the descriptive site at the root of the domain sends too
 * ({@code SiteConfig}, outside these filters).
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(csrf -> csrf.spa())
                // a write to the API without the token answered 403 with an empty body (issue
                // #73, G28); the pages keep the answer of Spring Security
                .exceptionHandling(e -> e.defaultAccessDeniedHandlerFor(API_DENIED,
                        request -> request.getRequestURI().startsWith(request.getContextPath() + "/api/")))
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(ContentSecurityPolicy.POLICY)));
        return http.build();
    }

    /** A refusal of the API as the other errors of the API: an RFC 9457 problem that says why. */
    static final AccessDeniedHandler API_DENIED = (request, response, denied) -> {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("title", "Forbidden");
        problem.put("status", HttpStatus.FORBIDDEN.value());
        problem.put("detail", denied instanceof CsrfException ? Messages.msg("api.csrf") : denied.getMessage());
        problem.put("instance", request.getRequestURI());
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getOutputStream().write(new JsonCodec().toBytes(problem));
    };

    /** No users: keeps Spring Boot from creating its default user with a generated password. */
    @Bean
    UserDetailsService noUsers() {
        return new InMemoryUserDetailsManager();
    }
}
