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

        private static String head(String contextPath) {
            return """
                        <link rel="icon" type="image/svg+xml" href="%1$s/img/remoto-icon.svg" />
                        <style>
                          /* the black bar of Swagger goes: the mark of ReMoto identifies the page */
                          .swagger-ui .topbar { display: none; }
                          /* the same sizes and colours as the header of the simulator (app.css) */
                          .remoto-topo {
                            display: flex; align-items: center; gap: 10px; flex-wrap: wrap;
                            min-height: 56px; padding: 6px 24px;
                            border-bottom: 1px solid #ddd8ca; background: #fcfaf5;
                            font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
                          }
                          .remoto-topo .remoto-marca {
                            display: inline-flex; align-items: center; gap: 8px;
                            color: #17212b; text-decoration: none;
                          }
                          .remoto-topo .remoto-marca:hover strong { text-decoration: underline; }
                          .remoto-topo strong {
                            font: 700 1.3rem/1 "Sitka Display", "Iowan Old Style", "Palatino Linotype", Palatino, Georgia, serif;
                            letter-spacing: -.01em;
                          }
                          .remoto-topo .remoto-sub { color: #5d6874; font-size: .9rem; }
                          /* the places as text, the current one underlined: the bar of the site and of
                             the simulator (app.css, .lugar) */
                          .remoto-topo .remoto-lugares {
                            display: flex; align-items: center; gap: 4px 22px; flex-wrap: wrap; margin-left: auto;
                          }
                          .remoto-topo .remoto-lugares a {
                            display: inline-flex; align-items: center; min-height: 44px; padding-top: 2px;
                            border-bottom: 2px solid transparent; color: #5d6874; text-decoration: none;
                            font: .75rem/1 ui-monospace, "Cascadia Mono", "SF Mono", Menlo, Consolas, monospace;
                            letter-spacing: .08em; text-transform: uppercase;
                          }
                          .remoto-topo .remoto-lugares a:hover { color: #17212b; }
                          .remoto-topo .remoto-lugares a.atual {
                            color: #17212b; font-weight: 700; border-bottom-color: #1f5f99; cursor: default;
                          }
                          /* the title that Swagger builds from the info, now a link */
                          .swagger-ui .info .title a.remoto-link { color: inherit; text-decoration: none; }
                          .swagger-ui .info .title a.remoto-link:hover { text-decoration: underline; }
                        </style>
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
         * The title comes from the React of Swagger UI, so it is linked after that draws it; the
         * observer covers a redraw (changing the document, for example) and does not repeat the
         * link.
         */
        private static String script(String simulator) {
            return """
                        <script>
                          (function () {
                            var simulator = "%1$s";
                            function linkTitle() {
                              var title = document.querySelector(".swagger-ui .info .title");
                              if (!title) return;
                              var first = title.firstChild;
                              if (!first || first.nodeType !== Node.TEXT_NODE || !first.textContent.trim()) return;
                              var link = document.createElement("a");
                              link.className = "remoto-link";
                              link.href = simulator;
                              link.title = "Back to the simulator";
                              link.textContent = first.textContent;
                              title.replaceChild(link, first);
                            }
                            new MutationObserver(linkTitle).observe(document.body, { childList: true, subtree: true });
                            linkTitle();
                          })();
                        </script>
                    """.formatted(simulator);
        }
    }
}
