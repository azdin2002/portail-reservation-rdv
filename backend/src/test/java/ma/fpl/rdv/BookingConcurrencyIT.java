package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ma.fpl.rdv.dto.request.CreateBookingRequest;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;

/**
 * Real HTTP proof: 10 simultaneous POSTs for one slot, repeated 20 times with a
 * fresh slot each time. Spring Security is still Boot's default in this step,
 * so {@link TestSecurityConfig} (test source only) permits the public route.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestSecurityConfig.class)
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=20")
final class BookingConcurrencyIT extends AbstractIntegrationTest {

	private static final int REQUESTS_PER_SLOT = 10;
	private static final int ITERATIONS = 20;

	@Autowired
	private TestRestTemplate restTemplate;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private ServiceTypeRepository serviceRepository;
	@Autowired
	private SlotRepository slotRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;
	@Autowired
	private Clock clock;

	private final List<Long> slotIds = new ArrayList<>();
	private final List<Long> serviceIds = new ArrayList<>();

	@Test
	void shouldAcceptExactlyOneConcurrentBookingPerSlotAcrossTwentyRuns() throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(REQUESTS_PER_SLOT);
		try {
			for (int iteration = 0; iteration < ITERATIONS; iteration++) {
				Slot slot = newFutureSlot();
				List<ResponseEntity<String>> responses = fireSimultaneousBookings(pool, slot.getId());

				long created = responses.stream()
						.filter(response -> response.getStatusCode().value() == 201)
						.count();
				long conflicts = responses.stream()
						.filter(response -> response.getStatusCode().value() == 409)
						.filter(response -> "SLOT_ALREADY_BOOKED".equals(codeOf(response)))
						.count();

				assertThat(created).as("iteration %d: exactly one 201", iteration).isEqualTo(1);
				assertThat(conflicts).as("iteration %d: nine 409 SLOT_ALREADY_BOOKED", iteration).isEqualTo(9);
				assertThat(responses).as("iteration %d: no unexpected status", iteration)
						.allSatisfy(response -> assertThat(response.getStatusCode().value()).isIn(201, 409));

				Integer confirmed = jdbcTemplate.queryForObject(
						"SELECT COUNT(*) FROM booking WHERE slot_id = ? AND status = 'CONFIRMED'",
						Integer.class, slot.getId());
				assertThat(confirmed).as("iteration %d: exactly one CONFIRMED row in database", iteration)
						.isEqualTo(1);
			}
		}
		finally {
			pool.shutdownNow();
		}
	}

	private List<ResponseEntity<String>> fireSimultaneousBookings(ExecutorService pool, Long slotId)
			throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		CreateBookingRequest body = new CreateBookingRequest(slotId, "Alice", "alice@example.com");
		List<Future<ResponseEntity<String>>> futures = new ArrayList<>();
		for (int index = 0; index < REQUESTS_PER_SLOT; index++) {
			futures.add(pool.submit(() -> {
				start.await();
				return restTemplate.postForEntity("/api/bookings", body, String.class);
			}));
		}
		start.countDown();

		List<ResponseEntity<String>> responses = new ArrayList<>();
		for (Future<ResponseEntity<String>> future : futures) {
			responses.add(future.get(30, TimeUnit.SECONDS));
		}
		return responses;
	}

	private String codeOf(ResponseEntity<String> response) {
		try {
			JsonNode body = objectMapper.readTree(response.getBody());
			return body.path("code").asText();
		}
		catch (Exception exception) {
			return "<unparseable body>";
		}
	}

	private Slot newFutureSlot() {
		ServiceType service = serviceRepository.save(new ServiceType(
				"it-booking-" + UUID.randomUUID(), "Description", "Africa/Casablanca"));
		serviceIds.add(service.getId());
		Slot slot = slotRepository.save(new Slot(service, LocalDate.now(clock).plusYears(5),
				LocalTime.of(9, 0), LocalTime.of(9, 30)));
		slotIds.add(slot.getId());
		return slot;
	}

	@AfterEach
	void cleanUpOnlyRowsCreatedByThisTest() {
		for (Long slotId : slotIds) {
			jdbcTemplate.update("DELETE FROM booking WHERE slot_id = ?", slotId);
			jdbcTemplate.update("DELETE FROM slot WHERE id = ?", slotId);
		}
		for (Long serviceId : serviceIds) {
			jdbcTemplate.update("DELETE FROM service WHERE id = ?", serviceId);
		}
		slotIds.clear();
		serviceIds.clear();
	}
}
