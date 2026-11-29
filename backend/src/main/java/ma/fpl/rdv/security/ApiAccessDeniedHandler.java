package ma.fpl.rdv.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.fpl.rdv.exception.ErrorCode;

@Component
public final class ApiAccessDeniedHandler implements AccessDeniedHandler {

	private final ObjectMapper objectMapper;
	private final CsrfTokenRepository csrfTokenRepository;

	public ApiAccessDeniedHandler(ObjectMapper objectMapper, CsrfTokenRepository csrfTokenRepository) {
		this.objectMapper = objectMapper;
		this.csrfTokenRepository = csrfTokenRepository;
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException exception) throws IOException {
		// CsrfFilter short-circuits on an invalid token, so CsrfCookieFilter never
		// runs; make sure the SPA still receives the XSRF-TOKEN cookie on 403.
		CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
		if (token != null) {
			csrfTokenRepository.saveToken(token, request, response);
		}
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Accès interdit.");
		body.setTitle("Accès interdit");
		body.setProperty("code", ErrorCode.FORBIDDEN.name());
		response.setStatus(HttpStatus.FORBIDDEN.value());
		response.setContentType("application/problem+json");
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getOutputStream(), body);
	}

}
