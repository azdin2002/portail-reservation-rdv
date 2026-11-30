package ma.fpl.rdv.config;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Logs method, path, status and duration only — never bodies, headers or cookies.
 * Runs before Spring Security so rejected (401/403) requests are logged too.
 */
@Component
@Order(SecurityProperties.DEFAULT_FILTER_ORDER - 1)
public final class RequestLoggingFilter extends OncePerRequestFilter {

	private static final Logger LOG = LoggerFactory.getLogger("ma.fpl.rdv.request");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain chain) throws ServletException, IOException {
		long start = System.nanoTime();
		try {
			chain.doFilter(request, response);
		}
		finally {
			long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
			// getRequestURI excludes the query string; never log parameters, cookies or headers.
			LOG.info("{} {} {} {}ms", request.getMethod(), request.getRequestURI(),
					response.getStatus(), elapsedMs);
		}
	}

}
