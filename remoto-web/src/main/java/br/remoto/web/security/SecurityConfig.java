package br.remoto.web.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * No login and no accounts: each browser has its own area ({@link CallerResolver}). Spring
 * Security is here for the protection against CSRF and for the security headers, among them the
 * {@link #CONTENT_SECURITY_POLICY}.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    /**
     * The Content-Security-Policy of every response of the simulator, as defence in depth against
     * XSS: the simulator serves HTML, SVG and JavaScript without login, and shows names and texts
     * that come from imported scenarios and runs. Thymeleaf escapes them; this makes an escape that
     * is missed somewhere not run as code.
     *
     * <ul>
     *   <li>{@code script-src 'self'}: no inline script, no {@code on*} attribute, no
     *       {@code eval}. The pages load their code from {@code static/js} and pass data in
     *       {@code data-*} attributes; htmx is told not to evaluate anything
     *       ({@code htmx-config} in index.html); uPlot and htmx are served by the simulator.</li>
     *   <li>{@code style-src 'self'}: no {@code <style>} and no {@code style} attribute in the
     *       markup. The figures of the editor are styled by class in app.css; the scripts that set a
     *       style do it through the CSSOM ({@code element.style.x = ...}), which CSP does not
     *       restrict; htmx is told not to add its indicator styles; the branding of Swagger UI is
     *       a file ({@code SwaggerUiBranding}).</li>
     *   <li>{@code img-src 'self' data:}: the stylesheet of Swagger UI draws its icons from
     *       {@code data:} SVG and PNG; nothing else needs it.</li>
     *   <li>{@code object-src 'none'}, {@code base-uri 'self'}, {@code form-action 'self'},
     *       {@code frame-ancestors 'none'} (the same as the {@code X-Frame-Options: DENY} that
     *       Spring Security already sends).</li>
     * </ul>
     *
     * <p>The descriptive site at the root of the domain is not covered: it is served by another
     * Tomcat context, outside these filters ({@code SiteConfig}), and its pages still carry inline
     * scripts and styles.
     */
    static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self'",
            "img-src 'self' data:",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(csrf -> csrf.spa())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)));
        return http.build();
    }

    /** No users: keeps Spring Boot from creating its default user with a generated password. */
    @Bean
    UserDetailsService noUsers() {
        return new InMemoryUserDetailsManager();
    }
}
