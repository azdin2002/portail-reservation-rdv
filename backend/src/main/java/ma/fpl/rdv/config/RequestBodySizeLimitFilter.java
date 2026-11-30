package ma.fpl.rdv.config;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import ma.fpl.rdv.exception.ErrorCode;

/**
 * Enforces a hard 64 KB cap on JSON request bodies, including chunked transfers.
 * Runs after Spring Security so unauthenticated/CSRF-invalid admin requests are
 * rejected with 401/403 before the body is inspected.
 */
@Component
@Order(SecurityProperties.DEFAULT_FILTER_ORDER + 1)
public final class RequestBodySizeLimitFilter extends OncePerRequestFilter {

	public static final int MAX_BODY_BYTES = 64 * 1024;

	private final ObjectMapper objectMapper;

	public RequestBodySizeLimitFilter(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain chain) throws ServletException, IOException {
		if (request.getContentLengthLong() > MAX_BODY_BYTES) {
			reject(response);
			return;
		}
		byte[] body = readUpTo(request.getInputStream(), MAX_BODY_BYTES);
		if (body == null) {
			reject(response);
			return;
		}
		chain.doFilter(new BodyRequestWrapper(request, body), response);
	}

	private byte[] readUpTo(InputStream input, int limit) throws IOException {
		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		byte[] chunk = new byte[8192];
		int read;
		while ((read = input.read(chunk)) != -1) {
			if (buffer.size() + read > limit) {
				return null;
			}
			buffer.write(chunk, 0, read);
		}
		return buffer.toByteArray();
	}

	private void reject(HttpServletResponse response) throws IOException {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE,
				"Le corps de la requête dépasse la taille maximale autorisée.");
		body.setTitle("Requête trop volumineuse");
		body.setProperty("code", ErrorCode.PAYLOAD_TOO_LARGE.name());
		response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
		response.setContentType("application/problem+json");
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getOutputStream(), body);
	}

	private static final class BodyRequestWrapper extends HttpServletRequestWrapper {

		private final byte[] body;

		private BodyRequestWrapper(HttpServletRequest request, byte[] body) {
			super(request);
			this.body = body;
		}

		@Override
		public ServletInputStream getInputStream() {
			ByteArrayInputStream input = new ByteArrayInputStream(body);
			return new ServletInputStream() {
				@Override
				public boolean isFinished() {
					return input.available() == 0;
				}

				@Override
				public boolean isReady() {
					return true;
				}

				@Override
				public void setReadListener(ReadListener listener) {
					throw new UnsupportedOperationException();
				}

				@Override
				public int read() {
					return input.read();
				}
			};
		}

		@Override
		public BufferedReader getReader() {
			return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
		}

		@Override
		public int getContentLength() {
			return body.length;
		}

		@Override
		public long getContentLengthLong() {
			return body.length;
		}

	}

}
