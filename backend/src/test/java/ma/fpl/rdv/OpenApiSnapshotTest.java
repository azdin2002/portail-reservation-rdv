package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import org.yaml.snakeyaml.Yaml;

@SpringBootTest(properties = "springdoc.swagger-ui.enabled=true")
@AutoConfigureMockMvc
final class OpenApiSnapshotTest extends AbstractIntegrationTest {

	private static final Path SNAPSHOT = Path.of("../openapi.yaml");

	private static final Map<String, String> SCHEMA_ALIASES = Map.of(
			"BookingCreateRequest", "CreateBookingRequest",
			"BookingCodeRequest", "BookingLookupRequest",
			"ServiceCreateRequest", "CreateServiceRequest",
			"ServicePatchRequest", "UpdateServiceRequest",
			"SlotCreateRequest", "CreateSlotRequest",
			"SlotPatchRequest", "UpdateSlotRequest",
			"AdminMeResponse", "LoginResponse");

	@Autowired
	private MockMvc mockMvc;

	@Test
	void generatedOpenApiMatchesTheRootContractSemantically() throws Exception {
		byte[] generatedBytes = mockMvc.perform(get("/v3/api-docs.yaml"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();
		String generated = new String(generatedBytes, StandardCharsets.UTF_8);
		String current = Files.readString(SNAPSHOT, StandardCharsets.UTF_8);

		String output = System.getProperty("openapi.output");
		if (output != null && !output.isBlank()) {
			Files.writeString(Path.of(output), generated, StandardCharsets.UTF_8);
			return;
		}
		if (Boolean.getBoolean("openapi.update")) {
			String lineSeparator = current.contains("\r\n") ? "\r\n" : "\n";
			Files.writeString(SNAPSHOT, generated.replace("\n", lineSeparator), StandardCharsets.UTF_8);
			return;
		}

		Map<String, Object> root = new Yaml().load(current);
		Map<String, Object> spec = new Yaml().load(generated);

		assertThat(paths(spec))
				.as("Generated /v3/api-docs.yaml paths (without the /api prefix) differ from %s", SNAPSHOT)
				.isEqualTo(paths(root));

		Map<String, Set<String>> rootSchemas = properties(root);
		Map<String, Set<String>> generatedSchemas = properties(spec);
		for (Map.Entry<String, String> alias : SCHEMA_ALIASES.entrySet()) {
			assertThat(generatedSchemas.get(alias.getValue()))
					.as("Properties of generated %s vs contractual %s", alias.getValue(), alias.getKey())
					.isEqualTo(rootSchemas.get(alias.getKey()));
		}
		for (String name : Set.of("AdminServiceResponse", "AdminSlotResponse", "BookingCreatedResponse",
				"BookingDetailsResponse", "DemoResponse", "LoginRequest", "LoginResponse", "ServiceResponse",
				"SlotDetailResponse", "SlotResponse")) {
			assertThat(generatedSchemas.get(name))
					.as("Properties of %s", name)
					.isEqualTo(rootSchemas.get(name));
		}
	}

	private Set<String> paths(Map<String, Object> document) {
		Map<?, ?> paths = (Map<?, ?>) document.get("paths");
		return paths.keySet().stream()
				.map(key -> ((String) key).replaceFirst("^/api(?=/|$)", ""))
				.collect(Collectors.toCollection(TreeSet::new));
	}

	private Map<String, Set<String>> properties(Map<String, Object> document) {
		Map<?, ?> schemas = (Map<?, ?>) ((Map<?, ?>) document.get("components")).get("schemas");
		return schemas.entrySet().stream().collect(Collectors.toMap(
				entry -> (String) entry.getKey(),
				entry -> {
					Object props = ((Map<?, ?>) entry.getValue()).get("properties");
					if (props == null) {
						return Set.of();
					}
					return ((Map<?, ?>) props).keySet().stream()
							.map(String.class::cast)
							.collect(Collectors.toCollection(TreeSet::new));
				}));
	}

}
