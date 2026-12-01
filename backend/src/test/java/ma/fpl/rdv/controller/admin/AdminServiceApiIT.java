package ma.fpl.rdv.controller.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;

import ma.fpl.rdv.AdminApiIT;
import ma.fpl.rdv.dto.request.CreateServiceRequest;
import ma.fpl.rdv.dto.request.UpdateServiceRequest;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.repository.ServiceTypeRepository;

final class AdminServiceApiIT extends AdminApiIT {

	@Autowired
	private ServiceTypeRepository serviceRepository;

	private final List<Long> createdServiceIds = new ArrayList<>();

	@BeforeEach
	void authenticate() throws Exception {
		login();
	}

	@AfterEach
	void cleanupOnlyRowsCreatedByThisTest() {
		createdServiceIds.forEach(id -> jdbcTemplate.update("DELETE FROM service WHERE id = ?", id));
	}

	private Long persistService(String name, boolean active) {
		ServiceType service = serviceRepository.save(new ServiceType(name, "seed description", "Africa/Casablanca"));
		createdServiceIds.add(service.getId());
		if (!active) {
			jdbcTemplate.update("UPDATE service SET active = false WHERE id = ?", service.getId());
		}
		return service.getId();
	}

	@Test
	void shouldListBothActiveAndInactiveServices() throws Exception {
		Long activeId = persistService("it-active-" + UUID.randomUUID(), true);
		Long inactiveId = persistService("it-inactive-" + UUID.randomUUID(), false);

		JsonNode list = json(send(HttpMethod.GET, "/api/admin/services", null, false));

		assertThat(list.isArray()).isTrue();
		assertThat(list).anySatisfy(node -> {
			assertThat(node.path("id").asLong()).isEqualTo(activeId);
			assertThat(node.path("active").asBoolean()).isTrue();
		});
		assertThat(list).anySatisfy(node -> {
			assertThat(node.path("id").asLong()).isEqualTo(inactiveId);
			assertThat(node.path("active").asBoolean()).isFalse();
		});
	}

	@Test
	void shouldReturnServiceDetails() throws Exception {
		String name = "it-detail-" + UUID.randomUUID();
		Long id = persistService(name, true);

		ResponseEntity<String> response = send(HttpMethod.GET, "/api/admin/services/" + id, null, false);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		JsonNode body = json(response);
		assertThat(body.path("id").asLong()).isEqualTo(id);
		assertThat(body.path("name").asText()).isEqualTo(name);
		assertThat(body.path("description").asText()).isEqualTo("seed description");
		assertThat(body.path("timezone").asText()).isEqualTo("Africa/Casablanca");
		assertThat(body.path("active").asBoolean()).isTrue();
	}

	@Test
	void shouldReturn404ServiceNotFoundForUnknownId() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.GET, "/api/admin/services/" + Long.MAX_VALUE, null, false);

		assertProblem(response, 404, "SERVICE_NOT_FOUND");
	}

	@Test
	void shouldCreateServiceAndReturn201() throws Exception {
		String name = "it-created-" + UUID.randomUUID();

		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/services",
				new CreateServiceRequest(name, "description", "Europe/Paris"), true);

		assertThat(response.getStatusCode().value()).isEqualTo(201);
		JsonNode body = json(response);
		assertThat(body.path("name").asText()).isEqualTo(name);
		assertThat(body.path("description").asText()).isEqualTo("description");
		assertThat(body.path("timezone").asText()).isEqualTo("Europe/Paris");
		assertThat(body.path("active").asBoolean()).isTrue();
		createdServiceIds.add(body.path("id").asLong());
	}

	@Test
	void shouldRejectDuplicateServiceNameWith409ResourceConflict() throws Exception {
		String name = "it-duplicate-" + UUID.randomUUID();
		persistService(name, true);

		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/services",
				new CreateServiceRequest(name, null, "Africa/Casablanca"), true);

		assertProblem(response, 409, "RESOURCE_CONFLICT");
	}

	@Test
	void shouldRejectInvalidIanaTimezoneWith400ValidationError() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/services",
				new CreateServiceRequest("it-tz-" + UUID.randomUUID(), null, "Mars/Olympus_Mons"), true);

		assertProblem(response, 400, "VALIDATION_ERROR");
	}

	@Test
	void shouldRejectBlankServiceNameWith400ValidationError() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/services",
				new CreateServiceRequest("", null, "Africa/Casablanca"), true);

		assertProblem(response, 400, "VALIDATION_ERROR");
	}

	@Test
	void shouldRejectDuplicateNameOnPatchWith409ResourceConflict() throws Exception {
		String existingName = "it-existing-" + UUID.randomUUID();
		persistService(existingName, true);
		Long id = persistService("it-rename-" + UUID.randomUUID(), true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/services/" + id,
				new UpdateServiceRequest(existingName, null, null, null), true);

		assertProblem(response, 409, "RESOURCE_CONFLICT");
	}

	@Test
	void shouldRejectEmptyServicePatchWith400ValidationError() throws Exception {
		Long id = persistService("it-empty-patch-" + UUID.randomUUID(), true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/services/" + id, Map.of(), true);

		assertProblem(response, 400, "VALIDATION_ERROR");
	}

	@Test
	void shouldApplyOnlyPresentFieldsOnPartialServiceUpdate() throws Exception {
		String name = "it-partial-" + UUID.randomUUID();
		Long id = persistService(name, true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/services/" + id,
				new UpdateServiceRequest(null, "new description", null, null), true);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		JsonNode body = json(response);
		assertThat(body.path("description").asText()).isEqualTo("new description");
		assertThat(body.path("name").asText()).isEqualTo(name);
		assertThat(body.path("timezone").asText()).isEqualTo("Africa/Casablanca");
		assertThat(body.path("active").asBoolean()).isTrue();
	}

	@Test
	void shouldToggleActiveFlagThroughServicePatch() throws Exception {
		Long id = persistService("it-toggle-" + UUID.randomUUID(), true);

		ResponseEntity<String> deactivated = send(HttpMethod.PATCH, "/api/admin/services/" + id,
				new UpdateServiceRequest(null, null, null, false), true);
		ResponseEntity<String> reactivated = send(HttpMethod.PATCH, "/api/admin/services/" + id,
				new UpdateServiceRequest(null, null, null, true), true);

		assertThat(deactivated.getStatusCode().value()).isEqualTo(200);
		assertThat(json(deactivated).path("active").asBoolean()).isFalse();
		assertThat(reactivated.getStatusCode().value()).isEqualTo(200);
		assertThat(json(reactivated).path("active").asBoolean()).isTrue();
	}

	@Test
	void shouldRejectUnknownServicePatchWith404ServiceNotFound() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/services/" + Long.MAX_VALUE,
				new UpdateServiceRequest(null, "description", null, null), true);

		assertProblem(response, 404, "SERVICE_NOT_FOUND");
	}

	@Test
	void shouldNotExposePasswordOrHashFieldsInAdminServiceResponses() throws Exception {
		persistService("it-no-secrets-" + UUID.randomUUID(), true);

		ResponseEntity<String> response = send(HttpMethod.GET, "/api/admin/services", null, false);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		assertThat(response.getBody()).doesNotContain(ADMIN_PASSWORD).doesNotContain("password")
				.doesNotContain("hash").doesNotContain("confirmationCode");
	}

}
