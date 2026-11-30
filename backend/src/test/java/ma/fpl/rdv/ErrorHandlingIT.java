package ma.fpl.rdv;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import ma.fpl.rdv.config.RequestBodySizeLimitFilter;

@AutoConfigureMockMvc
final class ErrorHandlingIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void shouldReturn404ResourceNotFoundForAnUnknownRoute() throws Exception {
		mockMvc.perform(get("/api/inconnu"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
	}

	@Test
	void shouldReturn405MethodNotAllowedForAnUnsupportedMethod() throws Exception {
		mockMvc.perform(delete("/api/services"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
	}

	@Test
	void shouldRejectAnOversizedRequestBodyWith413() throws Exception {
		String oversized = "x".repeat(RequestBodySizeLimitFilter.MAX_BODY_BYTES + 1);

		mockMvc.perform(post("/api/bookings")
					.contentType(MediaType.APPLICATION_JSON)
					.content(oversized))
				.andExpect(status().isPayloadTooLarge())
				.andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
	}

}
