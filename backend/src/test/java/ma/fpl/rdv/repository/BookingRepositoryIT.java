package ma.fpl.rdv.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import ma.fpl.rdv.AbstractIntegrationTest;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

final class BookingRepositoryIT extends AbstractIntegrationTest {

	private static final LocalDate DAY = LocalDate.of(2030, 7, 20);
	private static final Instant CREATED_AT = Instant.parse("2030-07-19T10:00:00Z");
	private static final Instant CANCELLED_AT = Instant.parse("2030-07-19T10:05:00Z");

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
	void shouldRejectASecondConfirmedBookingButAllowItAfterCancellation() {
		Slot slot = newSlot();
		String firstHash = hash();
		Booking first = bookingRepository.save(
				new Booking(slot, "Alice", "alice@example.com", firstHash, CREATED_AT));

		assertThat(bookingRepository.findByConfirmationCodeHash(firstHash)).isPresent();
		String secondHash = hash();
		assertThatThrownBy(() -> bookingRepository.save(
				new Booking(slot, "Bob", "bob@example.com", secondHash, CREATED_AT)))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThat(bookingRepository.existsBySlotIdAndStatus(slot.getId(), BookingStatus.CONFIRMED)).isTrue();

		Booking stored = bookingRepository.findById(first.getId()).orElseThrow();
		stored.cancel(CANCELLED_AT);
		bookingRepository.save(stored);
		assertThat(bookingRepository.existsBySlotIdAndStatus(slot.getId(), BookingStatus.CONFIRMED)).isFalse();

		Booking second = bookingRepository.save(
				new Booking(slot, "Bob", "bob@example.com", secondHash, CREATED_AT));
		assertThat(second.getId()).isNotNull();
		assertThat(bookingRepository.existsBySlotIdAndStatus(slot.getId(), BookingStatus.CONFIRMED)).isTrue();
		assertThat(bookingRepository.findByConfirmationCodeHash(firstHash).orElseThrow().getStatus())
				.isEqualTo(BookingStatus.CANCELLED);
		assertThat(countBookings(slot.getId())).isEqualTo(2);
	}

	@Test
	void shouldRejectADuplicateConfirmationCodeHash() {
		String hash = hash();
		bookingRepository.save(new Booking(newSlot(), "Alice", "alice@example.com", hash, CREATED_AT));
		Slot otherSlot = newSlot();

		assertThatThrownBy(() -> jdbcTemplate.update("""
				INSERT INTO booking(slot_id, client_name, client_email, confirmation_code_hash, status, created_at)
				VALUES (?, ?, ?, ?, 'CONFIRMED', ?)
				""", otherSlot.getId(), "Bob", "bob@example.com", hash, Timestamp.from(CREATED_AT)))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThat(bookingRepository.findByConfirmationCodeHash(hash)).isPresent();
	}

	@Test
	void shouldRejectInconsistentStatusAndCancellationTimestamp() {
		Slot slot = newSlot();

		assertThatThrownBy(() -> jdbcTemplate.update("""
				INSERT INTO booking(slot_id, client_name, client_email, confirmation_code_hash, status, created_at, cancelled_at)
				VALUES (?, ?, ?, ?, 'CONFIRMED', ?, ?)
				""", slot.getId(), "Alice", "alice@example.com", hash(),
				Timestamp.from(CREATED_AT), Timestamp.from(CANCELLED_AT)))
				.isInstanceOf(DataIntegrityViolationException.class);

		assertThatThrownBy(() -> jdbcTemplate.update("""
				INSERT INTO booking(slot_id, client_name, client_email, confirmation_code_hash, status, created_at)
				VALUES (?, ?, ?, ?, 'CANCELLED', ?)
				""", slot.getId(), "Bob", "bob@example.com", hash(), Timestamp.from(CREATED_AT)))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThat(countBookings(slot.getId())).isZero();
	}

	@Test
	void shouldRejectDeletingASlotOrServiceWithBookingHistory() {
		ServiceType service = serviceRepository.save(
				new ServiceType("it-" + UUID.randomUUID(), null, "Africa/Casablanca"));
		Slot slot = slotRepository.save(new Slot(service, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));
		Booking booking = bookingRepository.save(
				new Booking(slot, "Alice", "alice@example.com", hash(), CREATED_AT));

		Booking stored = bookingRepository.findById(booking.getId()).orElseThrow();
		stored.cancel(CANCELLED_AT);
		bookingRepository.save(stored);

		assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM slot WHERE id = ?", slot.getId()))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM service WHERE id = ?", service.getId()))
				.isInstanceOf(DataIntegrityViolationException.class);

		Booking kept = bookingRepository.findById(booking.getId()).orElseThrow();
		assertThat(kept.getStatus()).isEqualTo(BookingStatus.CANCELLED);
		assertThat(kept.getCancelledAt()).isEqualTo(CANCELLED_AT);
	}

	@Test
	void shouldLoadBookingByConfirmationCodeHashForUpdateInsideATransaction() {
		Slot slot = newSlot();
		String codeHash = hash();
		bookingRepository.save(new Booking(slot, "Alice", "alice@example.com", codeHash, CREATED_AT));

		TransactionTemplate transaction = new TransactionTemplate(transactionManager);
		transaction.executeWithoutResult(status -> {
			Booking locked = bookingRepository.findByConfirmationCodeHashForUpdate(codeHash).orElseThrow();
			assertThat(locked.getConfirmationCodeHash()).isEqualTo(codeHash);
			assertThat(locked.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
		});
	}

	private Slot newSlot() {
		ServiceType service = serviceRepository.save(
				new ServiceType("it-" + UUID.randomUUID(), null, "Africa/Casablanca"));
		return slotRepository.save(new Slot(service, DAY, LocalTime.of(9, 0), LocalTime.of(9, 30)));
	}

	private int countBookings(Long slotId) {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM booking WHERE slot_id = ?", Integer.class, slotId);
	}

	private static String hash() {
		return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
	}
}
