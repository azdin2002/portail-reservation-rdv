package ma.fpl.rdv.security;

import java.io.IOException;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Forces the XSRF-TOKEN cookie on every response, including 401 responses. */
public final class CsrfCookieFilter extends OncePerRequestFilter {

	private final CsrfTokenRepository repository;

	public CsrfCookieFilter(CsrfTokenRepository repository) {
		this.repository = repository;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain chain) throws ServletException, IOException {
		CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
		if (token != null) {
			repository.saveToken(token, request, response);
		}
		chain.doFilter(request, response);
	}

}
