package dev.jobtrail.ratelimit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Rejects clients that call the sensitive endpoints too often with 429 and a Retry-After header.
 *
 * <ul>
 *   <li>Login and register: per client address, to slow down password guessing and account spam.</li>
 *   <li>Parse, match and PDF extract: per signed-in user, because they cost CPU and, with an API key
 *       configured, money.</li>
 * </ul>
 *
 * It runs after Spring Security, so the signed-in user is known and unauthenticated calls to the protected
 * endpoints are already turned away with 401 before they reach it.
 */
@Component
@ConditionalOnProperty(prefix = "jobtrail.rate-limit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> AUTH_PATHS = Set.of("/api/auth/login", "/api/auth/register");
    private static final Set<String> HEAVY_PATHS =
            Set.of("/api/postings/parse", "/api/postings/match", "/api/resume/extract");

    private final RateLimitProperties props;
    private final FixedWindowRateLimiter limiter = new FixedWindowRateLimiter();

    public RateLimitFilter(RateLimitProperties props) {
        this.props = props;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || bucket(request.getRequestURI()) == Bucket.NONE;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Bucket bucket = bucket(request.getRequestURI());
        String key;
        int limit;
        if (bucket == Bucket.AUTH) {
            // Behind a proxy, server.forward-headers-strategy makes this the real client address.
            key = "auth:" + request.getRemoteAddr();
            limit = props.authRequests();
        } else {
            key = "heavy:" + userOrAddress(request);
            limit = props.heavyRequests();
        }
        long retryAfter = limiter.tryAcquire(key, limit, props.window().toMillis());
        if (retryAfter == 0) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(retryAfter));
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Too Many Requests\",\"status\":429,"
                + "\"detail\":\"Too many requests. Try again in " + retryAfter + " seconds.\"}");
    }

    private enum Bucket { AUTH, HEAVY, NONE }

    private static Bucket bucket(String path) {
        String p = path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        if (AUTH_PATHS.contains(p)) return Bucket.AUTH;
        if (HEAVY_PATHS.contains(p)) return Bucket.HEAVY;
        return Bucket.NONE;
    }

    private static String userOrAddress(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return "user:" + auth.getName();
        }
        return "ip:" + request.getRemoteAddr();
    }
}
