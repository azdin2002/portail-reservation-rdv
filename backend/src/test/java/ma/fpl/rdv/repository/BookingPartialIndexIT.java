package ma.fpl.rdv.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import ma.fpl.rdv.AbstractIntegrationTest;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;

final class BookingPartialIndexIT extends AbstractIntegrationTest {

	private static final Instant CREATED_AT = Instant.parse("2035-01-09T10:00:00Z");

	@Autowired
	private ServiceTypeRepository serviceRepository;
	@Autowired
	private SlotRepository slotRepository;
	@Autowired
	private BookingRepository bookingRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	private final List<Long> slotIds = new ArrayList<>();
	private final List<Long> serviceIds = new ArrayList<>();

	@Test
	void shouldRejectSecondConfirmedBookingThroughPartialUniqueIndexAlone() {
		ServiceType service = serviceRepository.save(
				new ServiceType("it-partial-" + UUID.randomUUID(), null, "Africa/Casablanca"));
		serviceIds.add(service.getId());
		Slot slot = slotRepository.save(new Slot(service, LocalDate.of(2035, 1, 10),
				LocalTime.of(9, 0), LocalTime.of(9, 30)));
		slotIds.add(slot.getId());
		bookingRepository.saveAndFlush(new Booking(slot, "Alice", "alice@example.com", hash(), CREATED_AT));

		assertThatThrownBy(() -> bookingRepository.saveAndFlush(
				new Booking(slot, "Bob", "bob@example.com", hash(), CREATED_AT)))
				.isInstanceOf(DataIntegrityViolationException.class);

		assertThat(bookingRepository.existsBySlotIdAndStatus(slot.getId(), BookingStatus.CONFIRMED)).isTrue();
	}

	private static String hash() {
		return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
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
