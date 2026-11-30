package ma.fpl.rdv.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ma.fpl.rdv.AbstractIntegrationTest;

@SpringBootTest(properties = { "demo.enabled=true", "demo.token=it-demo-token" })
@AutoConfigureMockMvc
final class DemoControllerIT extends AbstractIntegrationTest {

	private static final String TOKEN = "it-demo-token";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void shouldRejectMissingOrWrongTokenWith401() throws Exception {
		mockMvc.perform(get("/api/demo/cpu").param("ms", "10"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

		mockMvc.perform(get("/api/demo/cpu").param("ms", "10").header("X-Demo-Token", "wrong"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void shouldBurnTheRequestedMillisecondsWithAValidToken() throws Exception {
		String body = mockMvc.perform(get("/api/demo/cpu").param("ms", "10").header("X-Demo-Token", TOKEN))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		long burnedMs = objectMapper.readTree(body).path("burnedMs").asLong();
		assertThat(burnedMs).isGreaterThanOrEqualTo(0).isLessThan(200);
	}

	@Test
	void shouldCapTheRequestedDurationAt2000Milliseconds() throws Exception {
		String body = mockMvc.perform(get("/api/demo/cpu").param("ms", "3000").header("X-Demo-Token", TOKEN))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		JsonNode response = objectMapper.readTree(body);
		assertThat(response.path("burnedMs").asLong()).isGreaterThanOrEqualTo(1800).isLessThanOrEqualTo(2100);
	}

	@Test
	void shouldFloorTheRequestedDurationToOneMillisecond() throws Exception {
		String body = mockMvc.perform(get("/api/demo/cpu").param("ms", "0").header("X-Demo-Token", TOKEN))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(objectMapper.readTree(body).path("burnedMs").asLong()).isLessThan(200);
	}

}
