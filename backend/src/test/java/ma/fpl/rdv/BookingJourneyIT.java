package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ma.fpl.rdv.dto.request.BookingLookupRequest;
import ma.fpl.rdv.dto.request.CancelBookingRequest;
import ma.fpl.rdv.dto.request.CreateBookingRequest;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;
import ma.fpl.rdv.service.ConfirmationCodeHasher;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestSecurityConfig.class)
final class BookingJourneyIT extends AbstractIntegrationTest {

	@Autowired
	private TestRestTemplate restTemplate;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private Clock clock;
	@Autowired
	private ConfirmationCodeHasher hasher;
	@Autowired
	private ServiceTypeRepository serviceRepository;
	@Autowired
	private SlotRepository slotRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	private Long serviceId;
	private Long slotId;
	private String serviceName;

	@BeforeEach
	void setUp() {
		serviceName = "it-journey-" + UUID.randomUUID();
		ServiceType service = serviceRepository.save(new ServiceType(serviceName, null, "Africa/Casablanca"));
		serviceId = service.getId();
		Slot slot = slotRepository.save(new Slot(service, LocalDate.now(clock).plusDays(30),
				LocalTime.of(9, 0), LocalTime.of(9, 30)));
		slotId = slot.getId();
	}

	@Test
	void shouldCreateLookupCancelAndCreateAgainOnTheSameSlot() throws Exception {
		ResponseEntity<String> created = restTemplate.postForEntity("/api/bookings",
				new CreateBookingRequest(slotId, "Alice", "alice@example.com"), String.class);
		assertThat(created.getStatusCode().value()).isEqualTo(201);
		String code = objectMapper.readTree(created.getBody()).path("confirmationCode").asText();
		assertThat(code).isNotBlank();

		String looselyTyped = code.toLowerCase(Locale.ROOT).replace("-", "");
		ResponseEntity<String> lookedUp = restTemplate.postForEntity("/api/bookings/lookup",
				new BookingLookupRequest(looselyTyped), String.class);
		assertThat(lookedUp.getStatusCode().value()).isEqualTo(200);
		JsonNode details = objectMapper.readTree(lookedUp.getBody());
		assertThat(details.path("serviceName").asText()).isEqualTo(serviceName);
		assertThat(details.path("status").asText()).isEqualTo("CONFIRMED");
		assertThat(details.path("startTime").asText()).isEqualTo("09:00");
		assertThat(lookedUp.getBody()).doesNotContain(code).doesNotContain(hasher.hash(code))
				.doesNotContain("Alice").doesNotContain("alice@example.com");

		ResponseEntity<String> unknown = restTemplate.postForEntity("/api/bookings/lookup",
				new BookingLookupRequest("UNKNOWN-CODE-00000-00000-00000"), String.class);
		assertThat(unknown.getStatusCode().value()).isEqualTo(404);
		assertThat(objectMapper.readTree(unknown.getBody()).path("code").asText()).isEqualTo("BOOKING_NOT_FOUND");
		assertThat(unknown.getBody()).doesNotContain(code);

		ResponseEntity<Void> cancelled = restTemplate.postForEntity("/api/bookings/cancel",
				new CancelBookingRequest(code), Void.class);
		assertThat(cancelled.getStatusCode().value()).isEqualTo(204);

		ResponseEntity<String> secondCancel = restTemplate.postForEntity("/api/bookings/cancel",
				new CancelBookingRequest(code), String.class);
		assertThat(secondCancel.getStatusCode().value()).isEqualTo(409);
		assertThat(objectMapper.readTree(secondCancel.getBody()).path("code").asText())
				.isEqualTo("BOOKING_ALREADY_CANCELLED");

		ResponseEntity<String> afterCancel = restTemplate.postForEntity("/api/bookings/lookup",
				new BookingLookupRequest(code), String.class);
		assertThat(objectMapper.readTree(afterCancel.getBody()).path("status").asText()).isEqualTo("CANCELLED");

		ResponseEntity<String> again = restTemplate.postForEntity("/api/bookings",
				new CreateBookingRequest(slotId, "Bob", "bob@example.com"), String.class);
		assertThat(again.getStatusCode().value()).isEqualTo(201);

		assertThat(count("SELECT COUNT(*) FROM booking WHERE slot_id = ? AND status = 'CONFIRMED'"))
				.isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM booking WHERE slot_id = ? AND status = 'CANCELLED'"))
				.isEqualTo(1);
	}

	@Test
	void shouldRejectCancellingAfterTheStartTime() throws Exception {
		Slot past = slotRepository.save(new Slot(
				serviceRepository.findById(serviceId).orElseThrow(),
				LocalDate.now(clock).minusDays(1), LocalTime.of(15, 0), LocalTime.of(15, 30)));
		ResponseEntity<String> created = restTemplate.postForEntity("/api/bookings",
				new CreateBookingRequest(slotId, "Alice", "alice@example.com"), String.class);
		String code = objectMapper.readTree(created.getBody()).path("confirmationCode").asText();

		// Move the booked slot into the past through the DB (the public API never creates past slots).
		jdbcTemplate.update("UPDATE slot SET slot_date = ? WHERE id = ?",
				java.sql.Date.valueOf(LocalDate.now(clock).minusDays(1)), slotId);
		try {
			ResponseEntity<String> response = restTemplate.postForEntity("/api/bookings/cancel",
					new CancelBookingRequest(code), String.class);
			assertThat(response.getStatusCode().value()).isEqualTo(409);
			assertThat(objectMapper.readTree(response.getBody()).path("code").asText())
					.isEqualTo("CANCELLATION_DEADLINE_PASSED");
		}
		finally {
			jdbcTemplate.update("UPDATE slot SET slot_date = ? WHERE id = ?",
					java.sql.Date.valueOf(LocalDate.now(clock).plusDays(30)), slotId);
			jdbcTemplate.update("DELETE FROM booking WHERE slot_id = ?", past.getId());
			jdbcTemplate.update("DELETE FROM slot WHERE id = ?", past.getId());
		}
	}

	private Integer count(String sql) {
		return jdbcTemplate.queryForObject(sql, Integer.class, slotId);
	}

	@AfterEach
	void cleanUpOnlyRowsCreatedByThisTest() {
		jdbcTemplate.update("DELETE FROM booking WHERE slot_id = ?", slotId);
		jdbcTemplate.update("DELETE FROM slot WHERE id = ?", slotId);
		jdbcTemplate.update("DELETE FROM service WHERE id = ?", serviceId);
	}

}
