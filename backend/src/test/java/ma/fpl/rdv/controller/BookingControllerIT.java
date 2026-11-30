package ma.fpl.rdv.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import ma.fpl.rdv.AbstractIntegrationTest;

@AutoConfigureMockMvc
@WithMockUser // Spring Security is configured in step 7; until then POST needs a user and CSRF.
final class BookingControllerIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void shouldReturn400ValidationErrorWhenSlotIdIsMissing() throws Exception {
		mockMvc.perform(post("/api/bookings")
					.with(csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Alice\",\"email\":\"alice@example.com\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.errors[0].field").value("slotId"));
	}

	@Test
	void shouldReturn400ValidationErrorForAnInvalidEmail() throws Exception {
		mockMvc.perform(post("/api/bookings")
					.with(csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"slotId\":1,\"name\":\"Alice\",\"email\":\"not-an-email\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.errors[0].field").value("email"))
				.andExpect(jsonPath("$.errors[0].message").value(
						org.hamcrest.Matchers.containsString("adresse email")));
	}

}
