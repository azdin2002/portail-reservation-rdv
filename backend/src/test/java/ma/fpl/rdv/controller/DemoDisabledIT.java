package ma.fpl.rdv.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import ma.fpl.rdv.AbstractIntegrationTest;

@SpringBootTest(properties = "demo.enabled=false")
@AutoConfigureMockMvc
final class DemoDisabledIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void shouldReturn404WhenTheDemoEndpointIsDisabled() throws Exception {
		mockMvc.perform(get("/api/demo/cpu").param("ms", "10").header("X-Demo-Token", "any"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
	}

}
