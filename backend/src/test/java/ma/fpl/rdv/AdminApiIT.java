package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ma.fpl.rdv.dto.request.LoginRequest;

/**
 * Shared fixture for tests that must exercise the production security chain.
 * No test-only SecurityFilterChain is imported here. The bootstrap credentials
 * are generated per JVM (never checked in) and are supplied through
 * {@link DynamicPropertySource} so the real AdminBootstrap creates the account.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
public abstract class AdminApiIT extends AbstractIntegrationTest {

	protected static final String ADMIN_USERNAME = "it-admin-" + UUID.randomUUID();
	protected static final String ADMIN_PASSWORD = "it-password-" + UUID.randomUUID();

	@DynamicPropertySource
	static void adminBootstrapProperties(DynamicPropertyRegistry registry) {
		registry.add("APP_ADMIN_BOOTSTRAP_USERNAME", () -> ADMIN_USERNAME);
		registry.add("APP_ADMIN_BOOTSTRAP_PASSWORD", () -> ADMIN_PASSWORD);
		registry.add("SESSION_COOKIE_SECURE", () -> "false");
	}

	@Autowired
	protected TestRestTemplate restTemplate;

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected ObjectMapper objectMapper;

	@Autowired
	protected JdbcTemplate jdbcTemplate;

	@Autowired
	protected Clock clock;

	protected final CookieJar cookies = new CookieJar();

	/** Cookies and sessions are per test; order is irrelevant. */
	@org.junit.jupiter.api.AfterEach
	void clearSessionState() {
		cookies.clear();
		jdbcTemplate.update("DELETE FROM spring_session WHERE principal_name = ?", ADMIN_USERNAME);
	}

	protected ResponseEntity<String> send(HttpMethod method, String path, Object body, boolean withCsrf)
			throws Exception {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.setAccept(List.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
		String cookieHeader = cookies.header();
		if (!cookieHeader.isEmpty()) {
			headers.set(HttpHeaders.COOKIE, cookieHeader);
		}
		if (withCsrf) {
			String token = cookies.get("XSRF-TOKEN");
			assertThat(token).as("XSRF-TOKEN cookie").isNotBlank();
			headers.set("X-XSRF-TOKEN", token);
		}
		String json = body == null ? null : objectMapper.writeValueAsString(body);
		ResponseEntity<String> response = restTemplate.exchange(path, method, new HttpEntity<>(json, headers),
				String.class);
		cookies.capture(response);
		return response;
	}

	protected ResponseEntity<String> login(String username, String password) throws Exception {
		if (cookies.get("XSRF-TOKEN") == null) {
			send(HttpMethod.GET, "/api/admin/me", null, false);
		}
		return send(HttpMethod.POST, "/api/admin/login", new LoginRequest(username, password), true);
	}

	protected ResponseEntity<String> login() throws Exception {
		return login(ADMIN_USERNAME, ADMIN_PASSWORD);
	}

	protected JsonNode json(ResponseEntity<String> response) throws Exception {
		assertThat(response.getBody()).as("response body").isNotBlank();
		return objectMapper.readTree(response.getBody());
	}

	protected void assertProblem(ResponseEntity<String> response, int status, String code) throws Exception {
		assertThat(response.getStatusCode().value()).as("HTTP status").isEqualTo(status);
		JsonNode body = json(response);
		assertThat(body.path("status").asInt()).as("ProblemDetail.status").isEqualTo(status);
		assertThat(body.path("code").asText()).as("ProblemDetail.code").isEqualTo(code);
		assertThat(body.path("detail").asText()).as("ProblemDetail.detail").isNotBlank();
	}

	/** Minimal manual cookie jar: TestRestTemplate does not keep cookies for us. */
	protected static final class CookieJar {

		private final Map<String, String> values = new LinkedHashMap<>();
		private final Map<String, String> rawHeaders = new LinkedHashMap<>();

		public void capture(ResponseEntity<?> response) {
			List<String> setCookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
			if (setCookies == null) {
				return;
			}
			for (String header : setCookies) {
				String nameValue = header.split(";", 2)[0].trim();
				int separator = nameValue.indexOf('=');
				if (separator < 1) {
					continue;
				}
				String name = nameValue.substring(0, separator).trim();
				String value = nameValue.substring(separator + 1).trim();
				rawHeaders.put(name, header);
				if (value.isEmpty() || header.toLowerCase(Locale.ROOT).contains("max-age=0")) {
					values.remove(name);
				}
				else {
					values.put(name, value);
				}
			}
		}

		public String header() {
			StringBuilder builder = new StringBuilder();
			values.forEach((name, value) -> {
				if (builder.length() > 0) {
					builder.append("; ");
				}
				builder.append(name).append('=').append(value);
			});
			return builder.toString();
		}

		public String get(String name) {
			return values.get(name);
		}

		public String rawHeader(String name) {
			return rawHeaders.get(name);
		}

		public void put(String name, String value) {
			values.put(name, value);
		}

		public void clear() {
			values.clear();
			rawHeaders.clear();
		}

	}

}
