package br.remoto.web.security;

/**
 * The Content-Security-Policy of the whole domain, as defence in depth against XSS: the simulator
 * ({@code SecurityConfig}) and the descriptive site at the root ({@code SiteConfig}, another Tomcat
 * context, outside the Spring Security filters) send the same one. The simulator serves HTML, SVG
 * and JavaScript without login and shows names and texts that come from imported scenarios and
 * runs; Thymeleaf escapes them, and the policy makes an escape that is missed somewhere not run as
 * code.
 *
 * <ul>
 *   <li>{@code script-src 'self'}: no inline script, no {@code on*} attribute, no {@code eval}.
 *       The pages load their code from files and pass data in {@code data-*} attributes; htmx is
 *       told not to evaluate anything ({@code htmx-config} in index.html); uPlot and htmx are
 *       served by the simulator.</li>
 *   <li>{@code style-src 'self'}: no {@code <style>} and no {@code style} attribute in the markup.
 *       The templates of the simulator and the pages of the site style by class (app.css,
 *       site.css); the scripts that set a style do it through the CSSOM
 *       ({@code element.style.x = ...}), which CSP does not restrict; htmx is told not to add its
 *       indicator styles; the branding of Swagger UI is a file, and Swagger UI is drawn without its
 *       top bar, whose logo carries a {@code <style>} ({@code springdoc.swagger-ui.layout}).</li>
 *   <li>{@code img-src 'self' data:}: the stylesheet of Swagger UI draws its icons from
 *       {@code data:} SVG and PNG; nothing else needs it.</li>
 *   <li>{@code object-src 'none'}, {@code base-uri 'self'}, {@code form-action 'self'},
 *       {@code frame-ancestors 'none'} (the same as the {@code X-Frame-Options: DENY} that Spring
 *       Security already sends for the simulator).</li>
 * </ul>
 *
 * <p>Nothing of either side loads from another origin, so no host is named. A page that needs one,
 * or an inline script, should change the page, not this policy.
 */
public final class ContentSecurityPolicy {

    /** The name of the header. */
    public static final String HEADER = "Content-Security-Policy";

    /** The policy, the same on every response of the domain. */
    public static final String POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self'",
            "img-src 'self' data:",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    private ContentSecurityPolicy() {
    }
}
