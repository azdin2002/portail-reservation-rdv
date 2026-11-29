package ma.fpl.rdv.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Date;
import java.sql.Time;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import ma.fpl.rdv.AbstractIntegrationTest;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

final class SlotRepositoryIT extends AbstractIntegrationTest {

	private static final LocalDate DAY = LocalDate.of(2030, 6, 15);
	private static final LocalDateTime NOW = LocalDateTime.of(2030, 6, 15, 8, 30);

	@Autowired
	private ServiceTypeRepository serviceRepository;

	@Autowired
	private SlotRepository slotRepository;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Test
	void shouldRejectDuplicateActiveSlotButAllowItAfterDeactivation() {
		ServiceType service = newService();
		Slot first = slotRepository.save(new Slot(service, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));

		assertThatThrownBy(() -> slotRepository.save(
				new Slot(service, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30))))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThat(countActiveSlots(service.getId(), LocalTime.of(9, 0))).isEqualTo(1);

		Slot stored = slotRepository.findById(first.getId()).orElseThrow();
		stored.deactivate();
		slotRepository.save(stored);
		assertThat(countActiveSlots(service.getId(), LocalTime.of(9, 0))).isZero();

		Slot recreated = slotRepository.save(new Slot(service, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));
		assertThat(recreated.getId()).isNotEqualTo(first.getId());
		assertThat(countActiveSlots(service.getId(), LocalTime.of(9, 0))).isEqualTo(1);
		assertThat(slotRepository.findById(recreated.getId())).isPresent();
	}

	@Test
	void shouldRejectSlotWhoseEndIsNotAfterItsStart() {
		ServiceType service = newService();

		assertThatThrownBy(() -> insertSlot(service.getId(), LocalTime.of(11, 0), LocalTime.of(10, 0)))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertSlot(service.getId(), LocalTime.of(10, 0), LocalTime.of(10, 0)))
				.isInstanceOf(DataIntegrityViolationException.class);

		assertThat(insertSlot(service.getId(), LocalTime.of(10, 0), LocalTime.of(10, 30))).isEqualTo(1);
	}

	@Test
	void shouldRejectDeletingAServiceThatStillHasSlots() {
		ServiceType service = newService();
		Slot slot = slotRepository.save(new Slot(service, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));

		assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM service WHERE id = ?", service.getId()))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThat(serviceRepository.findById(service.getId())).isPresent();
		assertThat(slotRepository.findById(slot.getId())).isPresent();
	}

	@Test
	void shouldReturnOnlyFreeActiveFutureSlotsOfAnActiveService() {
		ServiceType service = newService();
		Slot startingNow = slotRepository.save(new Slot(service, DAY, LocalTime.of(8, 30), LocalTime.of(9, 0)));
		Slot futureFree = slotRepository.save(new Slot(service, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));
		Slot booked = slotRepository.save(new Slot(service, DAY, LocalTime.of(10, 0), LocalTime.of(10, 30)));
		Slot inactive = slotRepository.save(new Slot(service, DAY, LocalTime.of(11, 0), LocalTime.of(11, 30)));
		Slot pastDay = slotRepository.save(new Slot(service, DAY.minusDays(1), LocalTime.of(9, 0), LocalTime.of(9, 30)));
		Slot pastTime = slotRepository.save(new Slot(service, DAY, LocalTime.of(8, 0), LocalTime.of(8, 29)));

		bookingRepository.save(new Booking(booked, "Bob", "bob@example.com", hash(),
				Instant.parse("2030-06-14T10:00:00Z")));
		Slot storedInactive = slotRepository.findById(inactive.getId()).orElseThrow();
		storedInactive.deactivate();
		slotRepository.save(storedInactive);

		ServiceType inactiveService = newService();
		inactiveService.deactivate();
		serviceRepository.save(inactiveService);
		Slot slotOfInactiveService = slotRepository.save(
				new Slot(inactiveService, DAY, LocalTime.of(12, 0), LocalTime.of(12, 30)));

		List<Slot> available = slotRepository.findAvailableSlots(service.getId(), DAY, NOW);

		assertThat(available).extracting(Slot::getId)
				.containsExactlyInAnyOrder(startingNow.getId(), futureFree.getId())
				.doesNotContain(booked.getId(), inactive.getId(), pastDay.getId(), pastTime.getId(),
						slotOfInactiveService.getId());
	}

	@Test
	void shouldLoadSlotForUpdateInsideATransaction() {
		Slot slot = slotRepository.save(new Slot(newService(), DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));

		TransactionTemplate transaction = new TransactionTemplate(transactionManager);
		transaction.executeWithoutResult(status -> {
			Slot locked = slotRepository.findByIdForUpdate(slot.getId()).orElseThrow();
			assertThat(locked.getId()).isEqualTo(slot.getId());
		});
	}

	private ServiceType newService() {
		return serviceRepository.save(new ServiceType("it-" + UUID.randomUUID(), null, "Africa/Casablanca"));
	}

	private int insertSlot(Long serviceId, LocalTime start, LocalTime end) {
		return jdbcTemplate.update(
				"INSERT INTO slot(service_id, slot_date, start_time, end_time) VALUES (?, ?, ?, ?)",
				serviceId, Date.valueOf(DAY), Time.valueOf(start), Time.valueOf(end));
	}

	private int countActiveSlots(Long serviceId, LocalTime start) {
		return jdbcTemplate.queryForObject("""
				SELECT COUNT(*) FROM slot
				WHERE service_id = ? AND slot_date = ? AND start_time = ? AND active = TRUE
				""", Integer.class, serviceId, Date.valueOf(DAY), Time.valueOf(start));
	}

	private static String hash() {
		return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
	}
}
