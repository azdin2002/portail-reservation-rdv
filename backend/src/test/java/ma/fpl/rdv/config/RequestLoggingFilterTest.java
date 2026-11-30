package ma.fpl.rdv.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(OutputCaptureExtension.class)
final class RequestLoggingFilterTest {

	@Test
	void shouldLogOnlyMethodPathStatusAndDuration(CapturedOutput output) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bookings/lookup");
		request.setQueryString("confirmationCode=SECRET-CODE&email=secret@example.com");
		request.addHeader("Cookie", "SESSION=SECRET-SESSION");
		request.addHeader("Authorization", "Bearer SECRET-TOKEN");
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicBoolean chained = new AtomicBoolean(false);

		new RequestLoggingFilter().doFilter(request, response, (req, res) -> {
			((MockHttpServletResponse) res).setStatus(200);
			chained.set(true);
		});

		assertThat(chained).isTrue();
		assertThat(output.toString()).contains("GET").contains("/api/bookings/lookup").contains("200").contains("ms");
		assertThat(output.toString()).doesNotContain("SECRET-CODE").doesNotContain("secret@example.com")
				.doesNotContain("SECRET-SESSION").doesNotContain("SECRET-TOKEN");
	}

}
