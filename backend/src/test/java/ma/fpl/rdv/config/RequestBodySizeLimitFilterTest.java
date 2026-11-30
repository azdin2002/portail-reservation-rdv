package ma.fpl.rdv.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;

import com.fasterxml.jackson.databind.ObjectMapper;

final class RequestBodySizeLimitFilterTest {

	private final RequestBodySizeLimitFilter filter = new RequestBodySizeLimitFilter(new ObjectMapper());

	@Test
	void shouldRejectChunkedBodyLargerThanTheLimit() throws Exception {
		byte[] oversized = new byte[RequestBodySizeLimitFilter.MAX_BODY_BYTES + 1];
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/bookings") {
			@Override
			public int getContentLength() {
				return -1;
			}

			@Override
			public long getContentLengthLong() {
				return -1;
			}

			@Override
			public ServletInputStream getInputStream() {
				return stream(oversized);
			}
		};
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicBoolean chained = new AtomicBoolean(false);

		filter.doFilter(request, response, (req, res) -> chained.set(true));

		assertThat(response.getStatus()).isEqualTo(413);
		assertThat(response.getContentAsString()).contains("PAYLOAD_TOO_LARGE");
		assertThat(chained).isFalse();
	}

	private static ServletInputStream stream(byte[] bytes) {
		ByteArrayInputStream input = new ByteArrayInputStream(bytes);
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

	@Test
	void shouldPassARequestWithinTheLimit() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/bookings");
		request.setContent("{\"ok\":true}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicBoolean chained = new AtomicBoolean(false);

		filter.doFilter(request, response, (req, res) -> chained.set(true));

		assertThat(chained).isTrue();
		assertThat(response.getStatus()).isEqualTo(200);
	}

}
