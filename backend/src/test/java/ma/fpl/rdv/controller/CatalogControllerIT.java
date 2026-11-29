package ma.fpl.rdv.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import ma.fpl.rdv.AbstractIntegrationTest;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;

@AutoConfigureMockMvc
@WithMockUser // Spring Security is configured in step 7; until then public routes need a test user.
final class CatalogControllerIT extends AbstractIntegrationTest {

	private static final LocalDate DAY = LocalDate.of(2035, 1, 10);

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ServiceTypeRepository serviceRepository;
	@Autowired
	private SlotRepository slotRepository;
	@Autowired
	private BookingRepository bookingRepository;

	private ServiceType activeService;
	private Slot freeSlot;
	private Slot bookedSlot;
	private Slot inactiveSlot;
	private Slot pastSlot;

	@BeforeEach
	void setUp() {
		activeService = serviceRepository.save(new ServiceType(newName(), "Description", "Africa/Casablanca"));
		freeSlot = slotRepository.save(new Slot(activeService, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));
		bookedSlot = slotRepository.save(new Slot(activeService, DAY, LocalTime.of(10, 0), LocalTime.of(10, 30)));
		inactiveSlot = slotRepository.save(new Slot(activeService, DAY, LocalTime.of(11, 0), LocalTime.of(11, 30)));
		inactiveSlot.deactivate();
		slotRepository.save(inactiveSlot);
		pastSlot = slotRepository.save(new Slot(activeService, LocalDate.of(2020, 1, 1),
				LocalTime.of(9, 0), LocalTime.of(9, 30)));
		bookingRepository.save(new Booking(bookedSlot, "Bob", "bob@example.com", hash(),
				Instant.parse("2034-12-31T10:00:00Z")));
	}

	@Test
	void shouldListOnlyActiveServices() throws Exception {
		ServiceType inactive = serviceRepository.save(new ServiceType(newName(), null, "Africa/Casablanca"));
		inactive.deactivate();
		serviceRepository.save(inactive);

		mockMvc.perform(get("/api/services"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].name", hasItem(activeService.getName())))
				.andExpect(jsonPath("$[*].name", not(hasItem(inactive.getName()))));
	}

	@Test
	void shouldListFreeActiveSlotsForAServiceAndDate() throws Exception {
		mockMvc.perform(get("/api/slots")
					.param("serviceId", activeService.getId().toString())
					.param("date", DAY.toString()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].id", hasItem(freeSlot.getId().intValue())))
				.andExpect(jsonPath("$[*].id", not(hasItem(bookedSlot.getId().intValue()))))
				.andExpect(jsonPath("$[*].id", not(hasItem(inactiveSlot.getId().intValue()))));
	}

	@Test
	void shouldReturnAnEmptyListForAPastDate() throws Exception {
		mockMvc.perform(get("/api/slots")
					.param("serviceId", activeService.getId().toString())
					.param("date", "2020-01-01"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void shouldReturn400WithValidationErrorForMissingOrInvalidParameters() throws Exception {
		mockMvc.perform(get("/api/slots").param("date", DAY.toString()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mockMvc.perform(get("/api/slots").param("serviceId", activeService.getId().toString()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mockMvc.perform(get("/api/slots").param("serviceId", "abc").param("date", DAY.toString()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void shouldReturn404ServiceNotFoundForAnUnknownService() throws Exception {
		mockMvc.perform(get("/api/slots").param("serviceId", "999999").param("date", DAY.toString()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("SERVICE_NOT_FOUND"));
	}

	@Test
	void shouldReturnSlotDetailForAFreeFutureSlot() throws Exception {
		mockMvc.perform(get("/api/slots/" + freeSlot.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(freeSlot.getId()))
				.andExpect(jsonPath("$.serviceId").value(activeService.getId()))
				.andExpect(jsonPath("$.serviceName").value(activeService.getName()))
				.andExpect(jsonPath("$.timezone").value("Africa/Casablanca"))
				.andExpect(jsonPath("$.date").value(DAY.toString()))
				.andExpect(jsonPath("$.startTime").value("09:00"))
				.andExpect(jsonPath("$.endTime").value("09:30"));
	}

	@Test
	void shouldReturn404SlotNotFoundForMissingInactiveBookedOrPastSlot() throws Exception {
		for (Long id : new Long[] { 999999L, inactiveSlot.getId(), bookedSlot.getId(), pastSlot.getId() }) {
			mockMvc.perform(get("/api/slots/" + id))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("SLOT_NOT_FOUND"));
		}
	}

	private static String newName() {
		return "it-catalogue-" + UUID.randomUUID();
	}

	private static String hash() {
		return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
	}

}
