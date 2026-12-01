package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import org.yaml.snakeyaml.Yaml;

/**
 * Compares the hand-written frontend contract ({@code openapi.yaml}) with the
 * document generated from the running application. The comparison is semantic
 * rather than textual: path prefixes, schema names and the representation of
 * {@link java.time.LocalTime} differ between the two, so both sides are
 * normalised before being compared.
 *
 * <p>It checks what a client actually depends on: HTTP methods, response status
 * codes, request/response schema references, required request properties,
 * property types and formats, length bounds, {@code minProperties} and security
 * requirements.</p>
 */
@SpringBootTest(properties = "springdoc.swagger-ui.enabled=true")
@AutoConfigureMockMvc
final class OpenApiSnapshotTest extends AbstractIntegrationTest {

	private static final Path SNAPSHOT = Path.of("../openapi.yaml");

	private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch", "delete");

	/**
	 * The contract expresses a time of day as an HH:mm pattern because that is
	 * what the API serialises; springdoc represents {@link java.time.LocalTime}
	 * as {@code format: time-local}. Both mean the same constraint here.
	 */
	private static final String HH_MM_PATTERN = "^([01][0-9]|2[0-3]):[0-5][0-9]$";

	/** Contractual schema name -> schema name(s) emitted by springdoc. */
	private static final Map<String, List<String>> SCHEMA_ALIASES = Map.of(
			"BookingCreateRequest", List.of("CreateBookingRequest"),
			"BookingCodeRequest", List.of("BookingLookupRequest", "CancelBookingRequest"),
			"ServiceCreateRequest", List.of("CreateServiceRequest"),
			"ServicePatchRequest", List.of("UpdateServiceRequest"),
			"SlotCreateRequest", List.of("CreateSlotRequest"),
			"SlotPatchRequest", List.of("UpdateSlotRequest"));

	@Autowired
	private MockMvc mockMvc;

	@Test
	void generatedOpenApiMatchesTheRootContractSemantically() throws Exception {
		byte[] generatedBytes = mockMvc.perform(get("/v3/api-docs.yaml"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();
		String generated = new String(generatedBytes, StandardCharsets.UTF_8);
		String current = Files.readString(SNAPSHOT, StandardCharsets.UTF_8);

		Map<String, Object> root = new Yaml().load(current);
		Map<String, Object> spec = new Yaml().load(generated);

		assertOperationsMatch(root, spec);
		assertSchemasMatch(root, spec);
		assertEverySchemaIsReferenced(root);
		assertLoginResponseDeclaresCookiesUnderHeaders(root);
	}

	private void assertOperationsMatch(Map<String, Object> root, Map<String, Object> spec) {
		Map<String, Map<String, Object>> rootOperations = operations(root);
		Map<String, Map<String, Object>> generatedOperations = operations(spec);

		assertThat(generatedOperations.keySet())
				.as("HTTP methods and paths generated from the controllers differ from %s", SNAPSHOT)
				.isEqualTo(rootOperations.keySet());

		for (String operation : rootOperations.keySet()) {
			Map<String, Object> rootOperation = rootOperations.get(operation);
			Map<String, Object> generatedOperation = generatedOperations.get(operation);

			assertThat(statuses(generatedOperation))
					.as("%s response status codes", operation)
					.isEqualTo(statuses(rootOperation));

			assertThat(securityRequirements(generatedOperation))
					.as("%s security requirements", operation)
					.isEqualTo(securityRequirements(rootOperation));

			assertThat(requestSchema(generatedOperation, spec))
					.as("%s request body schema", operation)
					.isEqualTo(requestSchema(rootOperation, root));

			assertThat(responseSchemas(generatedOperation, spec))
					.as("%s response body schemas", operation)
					.isEqualTo(responseSchemas(rootOperation, root));
		}
	}

	private void assertSchemasMatch(Map<String, Object> root, Map<String, Object> spec) {
		Map<String, Map<String, Object>> rootSchemas = schemas(root);
		Map<String, Map<String, Object>> generatedSchemas = schemas(spec);
		Set<String> requestSchemas = requestSchemaNames(root);

		// Without these the loop below would pass silently on an empty document.
		assertThat(rootSchemas).as("%s must declare component schemas", SNAPSHOT).isNotEmpty();
		assertThat(generatedSchemas).as("the generated document must declare component schemas").isNotEmpty();

		for (Map.Entry<String, Map<String, Object>> entry : rootSchemas.entrySet()) {
			String contractualName = entry.getKey();
			Map<String, Object> contractualSchema = entry.getValue();

			assertThat(requiredProperties(contractualSchema))
					.as("required entries of %s must be declared properties", contractualName)
					.isSubsetOf(propertyNames(contractualSchema));

			for (String generatedName : SCHEMA_ALIASES.getOrDefault(contractualName, List.of(contractualName))) {
				Map<String, Object> generatedSchema = generatedSchemas.get(generatedName);
				assertThat(generatedSchema)
						.as("generated schema %s (contractual %s)", generatedName, contractualName)
						.isNotNull();

				assertThat(propertyNames(generatedSchema))
						.as("properties of generated %s vs contractual %s", generatedName, contractualName)
						.isEqualTo(propertyNames(contractualSchema));

				for (String property : propertyNames(contractualSchema)) {
					assertThat(propertyShape(generatedSchema, property))
							.as("shape of %s.%s", generatedName, property)
							.isEqualTo(propertyShape(contractualSchema, property));
				}

				assertThat(minProperties(generatedSchema))
						.as("minProperties of generated %s", generatedName)
						.isEqualTo(minProperties(contractualSchema));

				// springdoc emits no "required" for response schemas, so only
				// request bodies are compared; the contract's own response
				// "required" lists are checked for internal consistency above.
				if (requestSchemas.contains(contractualName)) {
					assertThat(requiredProperties(generatedSchema))
							.as("required properties of generated %s vs contractual %s",
									generatedName, contractualName)
							.isEqualTo(requiredProperties(contractualSchema));
				}
			}
		}
	}

	private void assertEverySchemaIsReferenced(Map<String, Object> root) {
		Set<String> referenced = new TreeSet<>();
		for (Map<String, Object> operation : operations(root).values()) {
			referenced.addAll(requestSchema(operation, root).values());
			for (String descriptor : responseSchemas(operation, root).values()) {
				if (descriptor.startsWith("array<")) {
					referenced.add(descriptor.substring("array<".length(), descriptor.length() - 1));
				}
				else if (!descriptor.isBlank()) {
					referenced.add(descriptor);
				}
			}
		}

		assertThat(schemas(root).keySet())
				.as("every schema in %s must be referenced by an operation", SNAPSHOT)
				.isSubsetOf(referenced);
	}

	private void assertLoginResponseDeclaresCookiesUnderHeaders(Map<String, Object> root) {
		Map<String, Object> login = operations(root).get("POST /admin/login");
		assertThat(login).as("POST /admin/login must be documented").isNotNull();
		Map<String, Object> ok = response(login, "200");
		assertThat(ok).as("POST /admin/login 200 response").isNotNull();
		assertThat(ok).as("Set-Cookie must be declared under headers").doesNotContainKey("Set-Cookie");
		assertThat(asMap(ok.get("headers"))).as("POST /admin/login 200 headers").containsKey("Set-Cookie");
	}

	private Map<String, Map<String, Object>> operations(Map<String, Object> document) {
		Map<String, Object> paths = asMap(document.get("paths"));
		Map<String, Map<String, Object>> operations = new TreeMap<>();
		paths.forEach((rawPath, item) -> {
			String path = rawPath.replaceFirst("^/api(?=/|$)", "");
			asMap(item).forEach((method, operation) -> {
				if (HTTP_METHODS.contains(method)) {
					operations.put(method.toUpperCase(Locale.ROOT) + " " + path, asMap(operation));
				}
			});
		});
		return operations;
	}

	private Map<String, Map<String, Object>> schemas(Map<String, Object> document) {
		Map<String, Object> components = asMap(document.get("components"));
		Map<String, Map<String, Object>> schemas = new TreeMap<>();
		asMap(components.get("schemas")).forEach((name, schema) -> schemas.put(name, asMap(schema)));
		return schemas;
	}

	private Set<String> statuses(Map<String, Object> operation) {
		return new TreeSet<>(asMap(operation.get("responses")).keySet());
	}

	private Set<String> securityRequirements(Map<String, Object> operation) {
		Object security = operation.get("security");
		if (security == null) {
			return Set.of();
		}
		Set<String> schemes = new TreeSet<>();
		for (Object requirement : (List<?>) security) {
			schemes.addAll(asMap(requirement).keySet());
		}
		return schemes;
	}

	private Map<String, String> requestSchema(Map<String, Object> operation, Map<String, Object> document) {
		Map<String, Object> requestBody = asMap(operation.get("requestBody"));
		if (requestBody.isEmpty()) {
			return Map.of();
		}
		Map<String, Object> schema = mediaSchema(requestBody);
		String name = schemaReference(schema);
		return name == null ? Map.of() : Map.of("body", contractualName(name));
	}

	private Set<String> requestSchemaNames(Map<String, Object> document) {
		return operations(document).values().stream()
				.flatMap(operation -> requestSchema(operation, document).values().stream())
				.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	private Map<String, String> responseSchemas(Map<String, Object> operation, Map<String, Object> document) {
		Map<String, String> schemas = new TreeMap<>();
		asMap(operation.get("responses")).forEach((status, response) -> {
			// Error responses carry a ProblemDetail body, which the contract
			// describes through the shared error components rather than a schema
			// reference; only success responses are compared here.
			if (!status.startsWith("2")) {
				return;
			}
			Map<String, Object> resolved = resolveResponse(response, document);
			if (!resolved.containsKey("content")) {
				return;
			}
			Map<String, Object> schema = mediaSchema(resolved);
			String descriptor = schemaDescriptor(schema);
			if (!descriptor.isBlank()) {
				schemas.put(status, descriptor);
			}
		});
		return schemas;
	}

	private Map<String, Object> resolveResponse(Object response, Map<String, Object> document) {
		Map<String, Object> resolved = asMap(response);
		String reference = schemaReference(resolved);
		if (reference == null) {
			return resolved;
		}
		Map<String, Object> responses = asMap(asMap(document.get("components")).get("responses"));
		return asMap(responses.get(reference));
	}

	/** Returns the schema of the first media type; springdoc may emit a wildcard media type where the contract says JSON. */
	private Map<String, Object> mediaSchema(Map<String, Object> container) {
		Map<String, Object> content = asMap(container.get("content"));
		if (content.isEmpty()) {
			return Map.of();
		}
		return asMap(asMap(content.values().iterator().next()).get("schema"));
	}

	private String schemaDescriptor(Map<String, Object> schema) {
		String reference = schemaReference(schema);
		if (reference != null) {
			return contractualName(reference);
		}
		if ("array".equals(schema.get("type"))) {
			return "array<" + schemaDescriptor(asMap(schema.get("items"))) + ">";
		}
		Object type = schema.get("type");
		return type == null ? "" : String.valueOf(type);
	}

	/** Returns the last path segment of a {@code $ref}, or {@code null}. */
	private String schemaReference(Map<String, Object> schema) {
		Object reference = schema.get("$ref");
		if (!(reference instanceof String value)) {
			return null;
		}
		return value.substring(value.lastIndexOf('/') + 1);
	}

	private String contractualName(String generatedName) {
		for (Map.Entry<String, List<String>> alias : SCHEMA_ALIASES.entrySet()) {
			if (alias.getValue().contains(generatedName)) {
				return alias.getKey();
			}
		}
		return generatedName;
	}

	private Set<String> propertyNames(Map<String, Object> schema) {
		return new TreeSet<>(asMap(schema.get("properties")).keySet());
	}

	private PropertyShape propertyShape(Map<String, Object> schema, String property) {
		Map<String, Object> definition = asMap(asMap(schema.get("properties")).get(property));
		return new PropertyShape(
				baseType(definition.get("type")),
				format(definition),
				integerOrZero(definition.get("minLength")),
				integerOrNull(definition.get("maxLength")),
				integerOrNull(definition.get("exclusiveMinimum")));
	}

	private String baseType(Object type) {
		if (type instanceof List<?> types) {
			return types.stream()
					.filter(candidate -> !"null".equals(candidate))
					.map(String::valueOf)
					.findFirst()
					.orElse("");
		}
		return type == null ? "" : String.valueOf(type);
	}

	private String format(Map<String, Object> definition) {
		Object format = definition.get("format");
		Object pattern = definition.get("pattern");
		// RFC 3339 "time" carries an offset; the contract standardises on HH:mm.
		if ("time-local".equals(format) || HH_MM_PATTERN.equals(pattern)) {
			return "HH:mm";
		}
		return format == null ? "" : String.valueOf(format);
	}

	private Set<String> requiredProperties(Map<String, Object> schema) {
		Object required = schema.get("required");
		if (!(required instanceof List<?> values)) {
			return Set.of();
		}
		return values.stream().map(String::valueOf).collect(Collectors.toCollection(TreeSet::new));
	}

	private int minProperties(Map<String, Object> schema) {
		return integerOrZero(schema.get("minProperties"));
	}

	private int integerOrZero(Object value) {
		Integer integer = integerOrNull(value);
		return integer == null ? 0 : integer;
	}

	private Integer integerOrNull(Object value) {
		return value instanceof Number number ? number.intValue() : null;
	}

	private Map<String, Object> response(Map<String, Object> operation, String status) {
		return asMap(asMap(operation.get("responses")).get(status));
	}

	@SuppressWarnings("unchecked")
	private Map<String, Object> asMap(Object value) {
		return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
	}

	private record PropertyShape(String type, String format, int minLength, Integer maxLength,
			Integer exclusiveMinimum) {

		@Override
		public boolean equals(Object other) {
			return other instanceof PropertyShape shape
					&& type.equals(shape.type)
					&& format.equals(shape.format)
					&& minLength == shape.minLength
					&& Objects.equals(maxLength, shape.maxLength)
					&& Objects.equals(exclusiveMinimum, shape.exclusiveMinimum);
		}

		@Override
		public int hashCode() {
			return Objects.hash(type, format, minLength, maxLength, exclusiveMinimum);
		}

	}

}
