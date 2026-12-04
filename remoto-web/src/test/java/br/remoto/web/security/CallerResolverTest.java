package br.remoto.web.security;

import br.remoto.storage.UserId;
import br.remoto.storage.area.AreaRepository;
import br.remoto.web.config.RemotoProperties;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.util.unit.DataSize;

import java.io.OutputStream;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The session holds the area only for a browser that keeps session cookies and refuses the
 * persistent one; a reading request without identity (a crawler, a script) does not need it, and
 * a session of 12 hours on the server for each of them is memory spent for nothing (04/12/2026).
 *
 * <p>Tested here, on the resolver alone: in the integration tests the CSRF post-processor of
 * Spring Security swaps the token repository for one kept in the session, which creates the session
 * before the resolver runs. In production the token is a cookie ({@code csrf.spa()}).
 */
class CallerResolverTest {

    private final CallerResolver resolver = new CallerResolver(new NoAreas(), new RemotoProperties("./data",
            "./scenarios", "./docs", "", List.of("en"),
            new RemotoProperties.Simulation(1, 2, 20, 20, 200, 1, 0),
            new RemotoProperties.Retention(30, 30),
            new RemotoProperties.Storage(DataSize.ofBytes(0), DataSize.ofBytes(0)),
            new RemotoProperties.Limits(0),
            new RemotoProperties.Python("", java.time.Duration.ofMinutes(10))));

    @Test
    void aReadWithoutIdentityCreatesNoSession() {
        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/scenarios");
        MockHttpServletResponse response = new MockHttpServletResponse();
        resolver.resolve(get, response);
        assertThat(get.getSession(false)).isNull();
        assertThat(response.getHeader("Set-Cookie")).as("the cookie still goes out").startsWith(CallerResolver.COOKIE + "=");
    }

    @Test
    void aWriteCreatesTheSessionWithTheArea() {
        MockHttpServletRequest post = new MockHttpServletRequest("POST", "/api/scenarios");
        Caller caller = resolver.resolve(post, new MockHttpServletResponse());
        assertThat(post.getSession(false)).isNotNull();
        assertThat(post.getSession(false).getAttribute(CallerResolver.AREA_ATTRIBUTE)).isEqualTo(caller.id().value());
    }

    @Test
    void aReadKeepsAnExistingSessionAndTheAreaOfTheCookie() {
        String area = UserId.newSession().value();
        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/scenarios");
        get.setCookies(new Cookie(CallerResolver.COOKIE, area));
        get.getSession(true);
        Caller caller = resolver.resolve(get, new MockHttpServletResponse());
        assertThat(caller.id().value()).isEqualTo(area);
        assertThat(get.getSession(false).getAttribute(CallerResolver.AREA_ATTRIBUTE)).isEqualTo(area);
    }

    /** No disk: the resolver only touches the area. */
    private static final class NoAreas implements AreaRepository {
        @Override public void touch(UserId user) { }
        @Override public int deleteUnusedSince(Instant limit) { return 0; }
        @Override public void exportZip(UserId user, OutputStream out) { }
        @Override public void delete(UserId user) { }
        @Override public long diskUsageBytes(UserId user) { return 0; }
    }
}
