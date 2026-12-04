package br.remoto.web.api;

import br.remoto.web.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springdoc.webmvc.ui.SwaggerIndexPageTransformer;
import org.springdoc.webmvc.ui.SwaggerIndexTransformer;
import org.springdoc.webmvc.ui.SwaggerWelcomeCommon;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.resource.ResourceTransformerChain;
import org.springframework.web.servlet.resource.TransformedResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * The mark of ReMoto at the top of Swagger UI, in place of the black bar of Swagger: the logo and
 * the name lead back to the simulator, and the title "ReMoto" that Swagger draws from the
 * {@code info} becomes a link to the same place.
 *
 * <p>The page of Swagger UI comes ready inside the webjar, which is why this is the way to change
 * it: springdoc already passes index.html through a {@link SwaggerIndexTransformer} (that is how it
 * injects the configuration and the CSRF), and here what it returns gains a header, a style and a
 * short script. Nothing is copied from the webjar into the repository, so updating springdoc does
 * not leave an old copy behind.
 */
@Configuration(proxyBeanMethods = false)
class SwaggerUiBranding {

    @Bean
    SwaggerIndexTransformer remotoSwaggerIndexTransformer(SwaggerUiConfigProperties swaggerUiConfig,
                                                          SwaggerUiOAuthProperties swaggerUiOAuthProperties,
                                                          SwaggerWelcomeCommon swaggerWelcomeCommon,
                                                          ObjectMapperProvider objectMapperProvider) {
        return new BrandedIndexTransformer(swaggerUiConfig, swaggerUiOAuthProperties, swaggerWelcomeCommon,
                objectMapperProvider);
    }

    /**
     * The default transformer of springdoc changes {@code swagger-initializer.js} and lets
     * {@code index.html} through; this one takes care of the index and delegates the rest.
     */
    private static final class BrandedIndexTransformer extends SwaggerIndexPageTransformer {

        private BrandedIndexTransformer(SwaggerUiConfigProperties swaggerUiConfig,
                                        SwaggerUiOAuthProperties swaggerUiOAuthProperties,
                                        SwaggerWelcomeCommon swaggerWelcomeCommon,
                                        ObjectMapperProvider objectMapperProvider) {
            super(swaggerUiConfig, swaggerUiOAuthProperties, swaggerWelcomeCommon, objectMapperProvider);
        }

        @Override
        public Resource transform(HttpServletRequest request, Resource resource, ResourceTransformerChain chain)
                throws IOException {
            Resource transformed = super.transform(request, resource, chain);
            if (!"index.html".equals(transformed.getFilename())) {
                return transformed;
            }
            String html = new String(transformed.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            String branded = brand(html, request.getContextPath());
            return new TransformedResource(transformed, branded.getBytes(StandardCharsets.UTF_8));
        }

        /** The simulator and the icons are at the root of the context-path, beside /swagger-ui/. */
        private static String brand(String html, String contextPath) {
            String simulator = contextPath + "/";
            return html
                    .replace("<title>Swagger UI</title>", "<title>ReMoto &mdash; API</title>")
                    .replace("</head>", head(contextPath) + "  </head>")
                    .replace("<div id=\"swagger-ui\"></div>", header(simulator) + "    <div id=\"swagger-ui\"></div>")
                    .replace("</body>", script(simulator) + "  </body>");
        }

        /**
         * The icon and the style of the mark. The style is a file ({@code css/swagger-ui-branding.css})
         * and not a {@code <style>} in the page, so that the Content-Security-Policy can say
         * {@code style-src 'self'} ({@code SecurityConfig}).
         */
        private static String head(String contextPath) {
            return """
                        <link rel="icon" type="image/svg+xml" href="%1$s/img/remoto-icon.svg" />
                        <link rel="stylesheet" type="text/css" href="%1$s/css/swagger-ui-branding.css" />
                    """.formatted(contextPath);
        }

        /**
         * The header: the mark and the same bar of places as the site, the guide and the
         * simulator, so that the page of the API is not the one corner of ReMoto with no way out.
         * The addresses of the site and of the guide come from the keys {@code nav.*}, which have
         * one version per language, and the language is that of the request.
         */
        private static String header(String simulator) {
            return """
                        <header class="remoto-topo">
                          <a class="remoto-marca" href="%11$s" title="%2$s">
                            <img src="%1$simg/remoto-icon.svg" alt="" width="30" height="30">
                            <strong>ReMoto</strong>
                          </a>
                          <nav class="remoto-lugares" aria-label="ReMoto">
                            <a href="%3$s">%4$s</a>
                            <a href="%5$s">%6$s</a>
                            <a href="%1$s">%7$s</a>
                            <a class="atual" aria-current="page">%8$s</a>
                            <a href="%9$s" target="_blank" rel="noopener">%10$s</a>
                          </nav>
                        </header>
                    """.formatted(simulator, Messages.msg("nav.site"),
                    Messages.msg("nav.site.url"), Messages.msg("nav.site"),
                    Messages.msg("nav.guide.url"), Messages.msg("nav.guide"),
                    Messages.msg("nav.simulator"), Messages.msg("nav.api"),
                    Messages.msg("nav.repository.url"), Messages.msg("nav.repository"),
                    Messages.msg("nav.site.url"));
        }

        /**
         * The title comes from the React of Swagger UI, so it is linked after that draws it, by
         * {@code js/swagger-ui-branding.js}: a file and not an inline script, so that the
         * Content-Security-Policy can say {@code script-src 'self'} ({@code SecurityConfig}). The
         * address of the simulator goes in an attribute of the tag.
         */
        private static String script(String simulator) {
            return """
                        <script src="%1$sjs/swagger-ui-branding.js" data-simulator="%1$s"></script>
                    """.formatted(simulator);
        }
    }
}
