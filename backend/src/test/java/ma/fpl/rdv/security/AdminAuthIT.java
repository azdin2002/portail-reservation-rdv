package ma.fpl.rdv.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;

import ma.fpl.rdv.AdminApiIT;
import ma.fpl.rdv.dto.request.LoginRequest;
import ma.fpl.rdv.dto.request.UpdateServiceRequest;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.repository.ServiceTypeRepository;

final class AdminAuthIT extends AdminApiIT {

	@Autowired
	private ServiceTypeRepository serviceRepository;

	private final List<Long> createdServiceIds = new ArrayList<>();

	@AfterEach
	void cleanupServices() {
		createdServiceIds.forEach(id -> jdbcTemplate.update("DELETE FROM service WHERE id = ?", id));
	}

	@Test
	void shouldReturn401ProblemDetailWhenAdminRouteHasNoSession() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.GET, "/api/admin/services", null, false);

		assertProblem(response, 401, "UNAUTHORIZED");
		assertThat(response.getHeaders().getLocation()).isNull();
	}

	@Test
	void shouldReturn403ProblemDetailForAuthenticatedUserWithoutAdminRole() throws Exception {
		mockMvc.perform(get("/api/admin/services")
				.with(user("bob").roles("USER"))
				.with(csrf()))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	@Test
	void shouldSetHttpOnlySameSiteLaxSessionCookieAndJavaScriptReadableCsrfCookieOnLogin() throws Exception {
		ResponseEntity<String> response = login();

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		assertThat(json(response).path("username").asText()).isEqualTo(ADMIN_USERNAME);
		String sessionCookie = cookies.rawHeader("SESSION");
		assertThat(sessionCookie).as("SESSION Set-Cookie header").isNotNull();
		String lowered = sessionCookie.toLowerCase(Locale.ROOT);
		assertThat(lowered).contains("httponly").contains("samesite=lax").doesNotContain("secure");
		String csrfCookie = cookies.rawHeader("XSRF-TOKEN");
		assertThat(csrfCookie).as("XSRF-TOKEN Set-Cookie header").isNotNull();
		assertThat(csrfCookie.toLowerCase(Locale.ROOT)).doesNotContain("httponly");
		assertThat(cookies.get("XSRF-TOKEN")).isNotBlank();
	}

	@Test
	void shouldPersistAdminSessionInPostgresOnLogin() throws Exception {
		login();

		Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM spring_session WHERE principal_name = ?", Integer.class, ADMIN_USERNAME);
		assertThat(count).isNotNull().isPositive();
	}

	@Test
	void shouldAllowAuthenticatedAdminToReadServicesAndMe() throws Exception {
		login();

		ResponseEntity<String> services = send(HttpMethod.GET, "/api/admin/services", null, false);
		ResponseEntity<String> me = send(HttpMethod.GET, "/api/admin/me", null, false);

		assertThat(services.getStatusCode().value()).isEqualTo(200);
		assertThat(json(services).isArray()).isTrue();
		assertThat(me.getStatusCode().value()).isEqualTo(200);
		assertThat(json(me).path("username").asText()).isEqualTo(ADMIN_USERNAME);
	}

	@Test
	void shouldInvalidateSessionOnLogout() throws Exception {
		login();
		String sessionId = cookies.get("SESSION");
		assertThat(sessionId).as("SESSION cookie").isNotBlank();

		ResponseEntity<String> logout = send(HttpMethod.POST, "/api/admin/logout", null, true);
		assertThat(logout.getStatusCode().value()).isEqualTo(204);

		Integer remaining = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM spring_session WHERE session_id = ?", Integer.class, sessionId);
		assertThat(remaining).isZero();
		cookies.clear();
		cookies.put("SESSION", sessionId);
		assertProblem(send(HttpMethod.GET, "/api/admin/me", null, false), 401, "UNAUTHORIZED");
	}

	@Test
	void shouldReturn401OnLogoutWithoutSessionButWithValidCsrfToken() throws Exception {
		send(HttpMethod.GET, "/api/admin/me", null, false);
		assertThat(cookies.get("XSRF-TOKEN")).as("readable CSRF cookie").isNotBlank();

		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/logout", null, true);

		assertProblem(response, 401, "UNAUTHORIZED");
	}

	@Test
	void shouldRejectTooShortUsernameWith400ValidationError() throws Exception {
		send(HttpMethod.GET, "/api/admin/me", null, false);

		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/login",
				new LoginRequest("ab", ADMIN_PASSWORD), true);

		assertProblem(response, 400, "VALIDATION_ERROR");
	}

	@Test
	void shouldReturnGeneric401ForBadCredentials() throws Exception {
		String wrongPassword = "wrong-" + UUID.randomUUID();

		ResponseEntity<String> response = login(ADMIN_USERNAME, wrongPassword);

		assertProblem(response, 401, "UNAUTHORIZED");
		JsonNode body = json(response);
		assertThat(body.path("detail").asText()).isEqualTo("Identifiants invalides.");
		assertThat(response.getBody()).doesNotContain(wrongPassword).doesNotContain("password");
	}

	@Test
	void shouldRejectLoginWithoutCsrfToken() throws Exception {
		send(HttpMethod.GET, "/api/admin/me", null, false);
		assertThat(cookies.get("XSRF-TOKEN")).as("readable CSRF cookie").isNotBlank();

		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/login",
				new LoginRequest(ADMIN_USERNAME, ADMIN_PASSWORD), false);

		assertProblem(response, 403, "FORBIDDEN");
	}

	@Test
	void shouldSetReadableCsrfCookieOnUnauthenticatedAdminRequest() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.GET, "/api/admin/me", null, false);

		assertProblem(response, 401, "UNAUTHORIZED");
		assertThat(cookies.get("XSRF-TOKEN")).isNotBlank();
		assertThat(cookies.rawHeader("XSRF-TOKEN").toLowerCase(Locale.ROOT)).doesNotContain("httponly");
	}

	@Test
	void shouldRejectPatchWithoutCsrfTokenButAcceptTokenFromCookie() throws Exception {
		login();
		ServiceType service = serviceRepository.save(
				new ServiceType("it-csrf-" + UUID.randomUUID(), null, "Africa/Casablanca"));
		createdServiceIds.add(service.getId());
		String path = "/api/admin/services/" + service.getId();
		UpdateServiceRequest request = new UpdateServiceRequest(null, "changed", null, null);

		assertProblem(send(HttpMethod.PATCH, path, request, false), 403, "FORBIDDEN");
		ResponseEntity<String> accepted = send(HttpMethod.PATCH, path, request, true);

		assertThat(accepted.getStatusCode().value()).isEqualTo(200);
		assertThat(json(accepted).path("description").asText()).isEqualTo("changed");
	}

	@Test
	void shouldNotReturnPasswordInLoginResponse() throws Exception {
		ResponseEntity<String> response = login();

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		assertThat(response.getBody()).doesNotContain(ADMIN_PASSWORD).doesNotContain("password").doesNotContain("hash");
	}

}
