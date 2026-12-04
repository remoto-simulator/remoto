package br.remoto.web.config;

import br.remoto.web.security.ContentSecurityPolicy;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.catalina.Host;
import org.apache.catalina.Wrapper;
import org.apache.catalina.core.StandardContext;
import org.apache.catalina.servlets.DefaultServlet;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.ErrorPage;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.tomcat.TomcatContextCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The descriptive site (the pages of {@code docs/}) at the root of the domain, served by the same
 * Tomcat that serves the simulator.
 *
 * <p>The two are one system on one domain, and the links between them are relative to it
 * ({@code /pt/} in the menu of the simulator, {@code simulator/} in the pages of the site). The path
 * decides who serves what: the simulator has the context-path {@code /simulator} and takes
 * everything that starts with it; the rest is the site. In development this makes both sides work
 * on localhost as they do online, with no server in front; in production the reverse proxy only
 * takes care of TLS and passes the whole domain on.
 *
 * <p>Tomcat hosts more than one application, and that is what this is about: beside the Spring
 * application comes a second context, at the root, which is only the DefaultServlet serving a
 * folder. So the simulator stays exactly where it is — nothing in it changes address — and the site
 * does not pass through its filters nor its error pages. So the one thing the site shares with the
 * simulator is added here: the {@link ContentSecurityPolicy}, on every response of the site,
 * the page of an error included.
 *
 * <p>The folder is {@code remoto.site-dir} (REMOTO_SITE_DIR), {@code ./docs} by default, which is
 * where it is in the repository. If it does not exist, the simulator starts alone and the root
 * stays empty: that is the case of someone who runs only the application.
 */
@Configuration(proxyBeanMethods = false)
class SiteConfig {

    private static final Logger log = LoggerFactory.getLogger(SiteConfig.class);

    @Bean
    TomcatContextCustomizer siteOnTheRoot(RemotoProperties props) {
        return context -> {
            Path dir = Path.of(props.siteDir()).toAbsolutePath().normalize();
            if (!Files.isDirectory(dir)) {
                log.info("Site descritivo: {} não existe, a raiz do domínio fica sem nada", dir);
                return;
            }
            if (!(context.getParent() instanceof Host host)) {
                return;
            }
            host.addChild(siteContext(dir));
            log.info("Site descritivo em {} | servido na raiz, ao lado de {}", dir, context.getPath() + "/");
        };
    }

    private static StandardContext siteContext(Path dir) {
        StandardContext site = new StandardContext();
        site.setName("site");
        site.setPath("");                    // the root: what is not the simulator's falls here
        site.setDocBase(dir.toString());
        site.addLifecycleListener(new Tomcat.FixContextListener());
        Tomcat.addDefaultMimeTypeMappings(site);

        Wrapper files = Tomcat.addServlet(site, "default", new DefaultServlet());
        files.setLoadOnStartup(1);
        files.addMapping("/");
        site.addWelcomeFile("index.html");

        // the same page of an error that GitHub Pages served on the mirror of the site
        ErrorPage notFound = new ErrorPage();
        notFound.setErrorCode(404);
        notFound.setLocation("/404.html");
        site.addErrorPage(notFound);

        // the policy of the simulator, on every response: the pages, the assets and, through the
        // ERROR dispatch, the page of the 404
        FilterDef csp = new FilterDef();
        csp.setFilterName("contentSecurityPolicy");
        csp.setFilterClass(ContentSecurityPolicyFilter.class.getName());
        csp.setFilter(new ContentSecurityPolicyFilter());
        site.addFilterDef(csp);
        FilterMap everything = new FilterMap();
        everything.setFilterName("contentSecurityPolicy");
        everything.addURLPattern("/*");
        everything.setDispatcher(DispatcherType.REQUEST.name());
        everything.setDispatcher(DispatcherType.ERROR.name());
        site.addFilterMap(everything);
        return site;
    }

    /**
     * Sets the {@link ContentSecurityPolicy} on a response of the site. The pages load their code
     * from {@code docs/assets} and style by class, so the policy of the simulator fits them as it is.
     */
    static final class ContentSecurityPolicyFilter implements Filter {

        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            if (response instanceof HttpServletResponse http) {
                http.setHeader(ContentSecurityPolicy.HEADER, ContentSecurityPolicy.POLICY);
            }
            chain.doFilter(request, response);
        }
    }
}
