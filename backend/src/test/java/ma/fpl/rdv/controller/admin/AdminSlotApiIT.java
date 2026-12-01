package ma.fpl.rdv.controller.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;

import ma.fpl.rdv.AdminApiIT;
import ma.fpl.rdv.dto.request.CreateBookingRequest;
import ma.fpl.rdv.dto.request.CreateSlotRequest;
import ma.fpl.rdv.dto.request.UpdateSlotRequest;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;
import ma.fpl.rdv.service.ConfirmationCodeHasher;

final class AdminSlotApiIT extends AdminApiIT {

	@Autowired
	private ServiceTypeRepository serviceRepository;

	@Autowired
	private SlotRepository slotRepository;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private ConfirmationCodeHasher confirmationCodeHasher;

	private final List<Long> createdSlotIds = new ArrayList<>();
	private Long serviceId;
	private LocalDate date;

	@BeforeEach
	void authenticateAndCreateService() throws Exception {
		login();
		ServiceType service = serviceRepository.save(
				new ServiceType("it-slots-" + UUID.randomUUID(), null, "Africa/Casablanca"));
		serviceId = service.getId();
		date = LocalDate.now(clock).plusDays(30);
	}

	@AfterEach
	void cleanupOnlyRowsCreatedByThisTest() {
		createdSlotIds.forEach(id -> jdbcTemplate.update("DELETE FROM booking WHERE slot_id = ?", id));
		createdSlotIds.forEach(id -> jdbcTemplate.update("DELETE FROM slot WHERE id = ?", id));
		if (serviceId != null) {
			jdbcTemplate.update("DELETE FROM booking WHERE slot_id IN (SELECT id FROM slot WHERE service_id = ?)",
					serviceId);
			jdbcTemplate.update("DELETE FROM slot WHERE service_id = ?", serviceId);
			jdbcTemplate.update("DELETE FROM service WHERE id = ?", serviceId);
		}
	}

	private Long persistSlot(LocalTime start, LocalTime end, boolean active) {
		Slot slot = slotRepository.save(new Slot(serviceRepository.getReferenceById(serviceId), date, start, end));
		createdSlotIds.add(slot.getId());
		if (!active) {
			jdbcTemplate.update("UPDATE slot SET active = false WHERE id = ?", slot.getId());
		}
		return slot.getId();
	}

	private void persistBooking(Long slotId, BookingStatus status) {
		String hash = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
		Booking booking = new Booking(slotRepository.getReferenceById(slotId), "Client Privé",
				"client-prive@example.com", hash, clock.instant());
		if (status == BookingStatus.CANCELLED) {
			booking.cancel(clock.instant());
		}
		bookingRepository.save(booking);
	}

	private ResponseEntity<String> createSlotViaApi(LocalTime start, LocalTime end) throws Exception {
		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/slots",
				new CreateSlotRequest(serviceId, date, start, end), true);
		if (response.getStatusCode().value() == 201) {
			createdSlotIds.add(json(response).path("id").asLong());
		}
		return response;
	}

	@Test
	void shouldListBookedAndInactiveSlotsWithCorrectBookingStatus() throws Exception {
		Long freeId = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);
		Long confirmedId = persistSlot(LocalTime.of(10, 0), LocalTime.of(10, 30), true);
		Long cancelledId = persistSlot(LocalTime.of(11, 0), LocalTime.of(11, 30), true);
		Long inactiveId = persistSlot(LocalTime.of(12, 0), LocalTime.of(12, 30), false);
		persistBooking(confirmedId, BookingStatus.CONFIRMED);
		persistBooking(cancelledId, BookingStatus.CANCELLED);

		ResponseEntity<String> response = send(HttpMethod.GET,
				"/api/admin/services/" + serviceId + "/slots?date=" + date, null, false);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		JsonNode list = json(response);
		assertThat(list.size()).isEqualTo(4);
		assertThat(list).anySatisfy(node -> {
			assertThat(node.path("id").asLong()).isEqualTo(freeId);
			assertThat(node.path("bookingStatus").asText()).isEqualTo("FREE");
			assertThat(node.path("active").asBoolean()).isTrue();
		});
		assertThat(list).anySatisfy(node -> {
			assertThat(node.path("id").asLong()).isEqualTo(confirmedId);
			assertThat(node.path("bookingStatus").asText()).isEqualTo("CONFIRMED");
		});
		assertThat(list).anySatisfy(node -> {
			assertThat(node.path("id").asLong()).isEqualTo(cancelledId);
			assertThat(node.path("bookingStatus").asText()).isEqualTo("CANCELLED_HISTORY");
		});
		assertThat(list).anySatisfy(node -> {
			assertThat(node.path("id").asLong()).isEqualTo(inactiveId);
			assertThat(node.path("active").asBoolean()).isFalse();
		});
	}

	@Test
	void shouldReturnSlotDetailsWithHhMmTimes() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = send(HttpMethod.GET, "/api/admin/slots/" + id, null, false);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		JsonNode body = json(response);
		assertThat(body.path("id").asLong()).isEqualTo(id);
		assertThat(body.path("serviceId").asLong()).isEqualTo(serviceId);
		assertThat(body.path("date").asText()).isEqualTo(date.toString());
		assertThat(body.path("startTime").asText()).isEqualTo("09:00");
		assertThat(body.path("endTime").asText()).isEqualTo("09:30");
		assertThat(body.path("active").asBoolean()).isTrue();
		assertThat(body.path("bookingStatus").asText()).isEqualTo("FREE");
	}

	@Test
	void shouldReturn404SlotNotFoundForUnknownId() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.GET, "/api/admin/slots/" + Long.MAX_VALUE, null, false);

		assertProblem(response, 404, "SLOT_NOT_FOUND");
	}

	@Test
	void shouldCreateSlotAndReturn201() throws Exception {
		ResponseEntity<String> response = createSlotViaApi(LocalTime.of(9, 0), LocalTime.of(9, 30));

		assertThat(response.getStatusCode().value()).isEqualTo(201);
		JsonNode body = json(response);
		assertThat(body.path("serviceId").asLong()).isEqualTo(serviceId);
		assertThat(body.path("date").asText()).isEqualTo(date.toString());
		assertThat(body.path("startTime").asText()).isEqualTo("09:00");
		assertThat(body.path("endTime").asText()).isEqualTo("09:30");
		assertThat(body.path("active").asBoolean()).isTrue();
		assertThat(body.path("bookingStatus").asText()).isEqualTo("FREE");
	}

	@Test
	void shouldReturn404ServiceNotFoundWhenCreatingSlotForUnknownService() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/slots",
				new CreateSlotRequest(Long.MAX_VALUE, date, LocalTime.of(9, 0), LocalTime.of(9, 30)), true);

		assertProblem(response, 404, "SERVICE_NOT_FOUND");
	}

	@Test
	void shouldRejectSlotCreationOnInactiveServiceWith409ResourceConflict() throws Exception {
		jdbcTemplate.update("UPDATE service SET active = false WHERE id = ?", serviceId);

		ResponseEntity<String> response = createSlotViaApi(LocalTime.of(9, 0), LocalTime.of(9, 30));

		assertProblem(response, 409, "RESOURCE_CONFLICT");
	}

	@Test
	void shouldRejectPastSlotStartWith409SlotInPast() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.POST, "/api/admin/slots",
				new CreateSlotRequest(serviceId, LocalDate.now(clock).minusDays(1),
						LocalTime.of(9, 0), LocalTime.of(9, 30)), true);

		assertProblem(response, 409, "SLOT_IN_PAST");
	}

	@Test
	void shouldRejectInvalidSlotTimesWith400ValidationError() throws Exception {
		ResponseEntity<String> response = createSlotViaApi(LocalTime.of(10, 0), LocalTime.of(9, 0));

		assertProblem(response, 400, "VALIDATION_ERROR");
	}

	@Test
	void shouldRejectInvalidTimesOnPatchWith400ValidationError() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/slots/" + id,
				new UpdateSlotRequest(null, LocalTime.of(10, 0), LocalTime.of(9, 0), null), true);

		assertProblem(response, 400, "VALIDATION_ERROR");
	}

	@Test
	void shouldReturn404ServiceNotFoundWhenListingSlotsOfUnknownService() throws Exception {
		ResponseEntity<String> response = send(HttpMethod.GET,
				"/api/admin/services/999999/slots?date=" + date, null, false);

		assertProblem(response, 404, "SERVICE_NOT_FOUND");
	}

	@Test
	void shouldRejectDuplicateActiveSlotStartWith409SlotOverlap() throws Exception {
		persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = createSlotViaApi(LocalTime.of(9, 0), LocalTime.of(10, 0));

		assertProblem(response, 409, "SLOT_OVERLAP");
	}

	@Test
	void shouldAllowBackToBackSlots() throws Exception {
		persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = createSlotViaApi(LocalTime.of(9, 30), LocalTime.of(10, 0));

		assertThat(response.getStatusCode().value()).isEqualTo(201);
	}

	@Test
	void shouldRejectPartialOverlapWith409SlotOverlap() throws Exception {
		persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = createSlotViaApi(LocalTime.of(9, 15), LocalTime.of(10, 0));

		assertProblem(response, 409, "SLOT_OVERLAP");
	}

	@Test
	void shouldRejectAContainedSlotWith409SlotOverlap() throws Exception {
		persistSlot(LocalTime.of(9, 0), LocalTime.of(10, 0), true);

		ResponseEntity<String> response = createSlotViaApi(LocalTime.of(9, 15), LocalTime.of(9, 30));

		assertProblem(response, 409, "SLOT_OVERLAP");
	}

	@Test
	void shouldAllowPatchingASlotWithoutOverlappingItself() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/slots/" + id,
				new UpdateSlotRequest(null, LocalTime.of(9, 0), LocalTime.of(9, 45), null), true);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
	}

	@Test
	void shouldRejectReactivatingASlotThatOverlapsAnActiveOne() throws Exception {
		Long inactiveId = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), false);
		persistSlot(LocalTime.of(9, 15), LocalTime.of(9, 45), true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/slots/" + inactiveId,
				new UpdateSlotRequest(null, null, null, true), true);

		assertProblem(response, 409, "SLOT_OVERLAP");
		assertThat(jdbcTemplate.queryForObject("SELECT active FROM slot WHERE id = ?", Boolean.class, inactiveId))
				.isFalse();
	}

	@Test
	void shouldRejectEmptySlotPatchWith400ValidationError() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/slots/" + id, Map.of(), true);

		assertProblem(response, 400, "VALIDATION_ERROR");
	}

	@Test
	void shouldApplyOnlyPresentFieldsOnPartialSlotUpdate() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/slots/" + id,
				new UpdateSlotRequest(null, null, LocalTime.of(10, 0), null), true);

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		JsonNode body = json(response);
		assertThat(body.path("date").asText()).isEqualTo(date.toString());
		assertThat(body.path("startTime").asText()).isEqualTo("09:00");
		assertThat(body.path("endTime").asText()).isEqualTo("10:00");
		assertThat(body.path("active").asBoolean()).isTrue();
	}

	@Test
	void shouldRejectDeactivatingSlotWithConfirmedBookingWith409ResourceConflict() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);
		persistBooking(id, BookingStatus.CONFIRMED);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/slots/" + id,
				new UpdateSlotRequest(null, null, null, false), true);

		assertProblem(response, 409, "RESOURCE_CONFLICT");
		assertThat(jdbcTemplate.queryForObject("SELECT active FROM slot WHERE id = ?", Boolean.class, id)).isTrue();
	}

	@Test
	void shouldRejectReschedulingSlotWithConfirmedBookingWith409ResourceConflict() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);
		persistBooking(id, BookingStatus.CONFIRMED);

		ResponseEntity<String> response = send(HttpMethod.PATCH, "/api/admin/slots/" + id,
				new UpdateSlotRequest(null, LocalTime.of(11, 0), null, null), true);

		assertProblem(response, 409, "RESOURCE_CONFLICT");
		assertThat(jdbcTemplate.queryForObject("SELECT start_time FROM slot WHERE id = ?", java.sql.Time.class, id)
				.toLocalTime()).isEqualTo(LocalTime.of(9, 0));
	}

	@Test
	void shouldNotExposeConfirmationCodeHashOrClientDataInAdminSlotResponses() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);
		String clientName = "Client-" + UUID.randomUUID();
		String clientEmail = "client-" + UUID.randomUUID() + "@example.com";
		ResponseEntity<String> created = send(HttpMethod.POST, "/api/bookings",
				new CreateBookingRequest(id, clientName, clientEmail), false);
		assertThat(created.getStatusCode().value()).isEqualTo(201);
		String code = json(created).path("confirmationCode").asText();
		assertThat(code).isNotBlank();
		String hash = confirmationCodeHasher.hash(code);

		ResponseEntity<String> detail = send(HttpMethod.GET, "/api/admin/slots/" + id, null, false);
		ResponseEntity<String> list = send(HttpMethod.GET,
				"/api/admin/services/" + serviceId + "/slots?date=" + date, null, false);

		assertThat(detail.getStatusCode().value()).isEqualTo(200);
		assertThat(json(detail).path("bookingStatus").asText()).isEqualTo("CONFIRMED");
		assertThat(list.getStatusCode().value()).isEqualTo(200);
		for (String body : List.of(detail.getBody(), list.getBody())) {
			assertThat(body).doesNotContain(code).doesNotContain(hash)
					.doesNotContain(clientName).doesNotContain(clientEmail);
		}
	}

	@Test
	void shouldNotDeleteSlotBecauseNoDeleteRouteExists() throws Exception {
		Long id = persistSlot(LocalTime.of(9, 0), LocalTime.of(9, 30), true);

		ResponseEntity<String> response = send(HttpMethod.DELETE, "/api/admin/slots/" + id, null, true);

		assertThat(response.getStatusCode().isError()).isTrue();
		assertThat(json(response).path("code").asText()).isNotBlank();
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM slot WHERE id = ?", Integer.class, id)).isEqualTo(1);
	}

	@Test
	void shouldAllowOnlyOneOfTwoConcurrentOverlappingCreations() throws Exception {
		login();
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.setAccept(List.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
		headers.set(HttpHeaders.COOKIE, cookies.header());
		headers.set("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
		String json = objectMapper.writeValueAsString(
				new CreateSlotRequest(serviceId, date, LocalTime.of(9, 0), LocalTime.of(9, 30)));

		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<ResponseEntity<String>>> futures = new ArrayList<>();
			for (int i = 0; i < 2; i++) {
				futures.add(pool.submit(() -> {
					start.await();
					return restTemplate.exchange("/api/admin/slots", HttpMethod.POST,
							new HttpEntity<>(json, headers), String.class);
				}));
			}
			start.countDown();
			List<ResponseEntity<String>> responses = new ArrayList<>();
			for (Future<ResponseEntity<String>> future : futures) {
				responses.add(future.get(30, TimeUnit.SECONDS));
			}

			assertThat(responses).filteredOn(response -> response.getStatusCode().value() == 201).hasSize(1);
			assertThat(responses).filteredOn(response -> response.getStatusCode().value() == 409
					&& response.getBody() != null
					&& response.getBody().contains("\"code\":\"SLOT_OVERLAP\"")).hasSize(1);
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM slot WHERE service_id = ? AND slot_date = ?",
					Integer.class, serviceId, java.sql.Date.valueOf(date))).isEqualTo(1);
		}
		finally {
			pool.shutdownNow();
		}
	}

}
