package ma.fpl.rdv.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import ma.fpl.rdv.AbstractIntegrationTest;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;

/**
 * Public booking route through the real security chain (no mock user, no CSRF
 * post-processor): the contract makes POST /api/bookings anonymous.
 */
@AutoConfigureMockMvc
final class BookingControllerIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ServiceTypeRepository serviceRepository;
	@Autowired
	private SlotRepository slotRepository;
	@Autowired
	private BookingRepository bookingRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;
	@Autowired
	private Clock clock;

	private final List<Long> serviceIds = new ArrayList<>();
	private final List<Long> slotIds = new ArrayList<>();

	@AfterEach
	void cleanupOnlyRowsCreatedByThisTest() {
		slotIds.forEach(id -> jdbcTemplate.update("DELETE FROM booking WHERE slot_id = ?", id));
		slotIds.forEach(id -> jdbcTemplate.update("DELETE FROM slot WHERE id = ?", id));
		serviceIds.forEach(id -> jdbcTemplate.update("DELETE FROM service WHERE id = ?", id));
		slotIds.clear();
		serviceIds.clear();
	}

	@Test
	void shouldReturn400ValidationErrorWhenSlotIdIsMissing() throws Exception {
		mockMvc.perform(post("/api/bookings")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Alice\",\"email\":\"alice@example.com\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.errors[0].field").value("slotId"));
	}

	@Test
	void shouldReturn400ValidationErrorForAnInvalidEmail() throws Exception {
		mockMvc.perform(post("/api/bookings")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"slotId\":1,\"name\":\"Alice\",\"email\":\"not-an-email\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.errors[0].field").value("email"))
				.andExpect(jsonPath("$.errors[0].message").value(
						org.hamcrest.Matchers.containsString("adresse email")));
	}

	@Test
	void shouldReturn404SlotNotFoundForAnUnknownSlot() throws Exception {
		book("999999")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("SLOT_NOT_FOUND"));
	}

	@Test
	void shouldReturn409SlotInPastForAPastSlot() throws Exception {
		Slot slot = persistSlot(LocalDate.now(clock).minusDays(1), true);

		book(slot.getId().toString())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SLOT_IN_PAST"));
	}

	@Test
	void shouldReturn409SlotInactiveForAnInactiveSlot() throws Exception {
		Slot slot = persistSlot(LocalDate.now(clock).plusDays(30), false);

		book(slot.getId().toString())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SLOT_INACTIVE"));
	}

	@Test
	void shouldReturn409SlotAlreadyBookedForAConfirmedSlot() throws Exception {
		Slot slot = persistSlot(LocalDate.now(clock).plusDays(30), true);
		bookingRepository.save(new Booking(slot, "Bob", "bob@example.com", newHash(), clock.instant()));

		book(slot.getId().toString())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SLOT_ALREADY_BOOKED"));
	}

	private org.springframework.test.web.servlet.ResultActions book(String slotId) throws Exception {
		return mockMvc.perform(post("/api/bookings")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"slotId\":" + slotId + ",\"name\":\"Alice\",\"email\":\"alice@example.com\"}"));
	}

	private Slot persistSlot(LocalDate date, boolean active) {
		ServiceType service = serviceRepository.save(
				new ServiceType("it-booking-" + UUID.randomUUID(), null, "Africa/Casablanca"));
		serviceIds.add(service.getId());
		Slot slot = slotRepository.save(new Slot(service, date, LocalTime.of(9, 0), LocalTime.of(9, 30)));
		if (!active) {
			slot.deactivate();
			slot = slotRepository.save(slot);
		}
		slotIds.add(slot.getId());
		return slot;
	}

	private static String newHash() {
		return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
	}

}
