package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
final class ActuatorExposureIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void shouldExposeHealthAndProbes() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.groups[0]").value("liveness"))
				.andExpect(jsonPath("$.groups[1]").value("readiness"));

		mockMvc.perform(get("/actuator/health/liveness"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));

		mockMvc.perform(get("/actuator/health/readiness"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void shouldExposeInfoWithoutSensitiveData() throws Exception {
		String body = mockMvc.perform(get("/actuator/info"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(body).doesNotContain("password").doesNotContain("token").doesNotContain("DB_URL");
	}

	@Test
	void shouldNotExposeSensitiveActuatorEndpoints() throws Exception {
		for (String path : new String[] { "/actuator/env", "/actuator/beans", "/actuator/heapdump" }) {
			mockMvc.perform(get(path)).andExpect(status().isNotFound());
		}
	}

}
