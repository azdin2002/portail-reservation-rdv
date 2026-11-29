package ma.fpl.rdv.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import ma.fpl.rdv.dto.response.BookingDetailsResponse;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.SlotRepository;

@ExtendWith({ MockitoExtension.class, OutputCaptureExtension.class })
final class BookingLookupCancelServiceTest {

	private static final String CODE = "ABCDEF-GHJKL-MNPQR-STVWX-YZ012";
	private static final Instant NOW = Instant.parse("2026-07-15T10:00:00Z");

	@Mock
	private SlotRepository slotRepository;
	@Mock
	private BookingRepository bookingRepository;
	@Mock
	private ConfirmationCodeGenerator codeGenerator;

	private ConfirmationCodeHasher hasher;
	private BookingService service;

	@BeforeEach
	void setUp() {
		hasher = new ConfirmationCodeHasher();
		service = new BookingService(slotRepository, bookingRepository, codeGenerator, hasher,
				Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void shouldReturnBookingDetailsWithoutCodeHashOrPersonalData() {
		Booking booking = booking(LocalDate.of(2030, 1, 10));
		when(bookingRepository.findByConfirmationCodeHash(hasher.hash(CODE))).thenReturn(Optional.of(booking));

		BookingDetailsResponse details = service.lookup(CODE.toLowerCase(java.util.Locale.ROOT).replace("-", ""));

		assertThat(details.serviceName()).isEqualTo("Scolarité");
		assertThat(details.date()).isEqualTo(LocalDate.of(2030, 1, 10));
		assertThat(details.startTime()).isEqualTo(LocalTime.of(9, 0));
		assertThat(details.status()).isEqualTo("CONFIRMED");
		assertThat(details.toString()).doesNotContain(CODE).doesNotContain(hasher.hash(CODE))
				.doesNotContain("Alice").doesNotContain("alice@example.com");
	}

	@Test
	void shouldReturnGenericNotFoundForUnknownOrInvalidCode() {
		assertNotFound(() -> service.lookup(CODE));
		assertNotFound(() -> service.lookup("not-a-code"));
	}

	@Test
	void shouldCancelAConfirmedBookingBeforeItsStartTime() {
		Booking booking = booking(LocalDate.of(2030, 1, 10));
		when(bookingRepository.findByConfirmationCodeHashForUpdate(hasher.hash(CODE)))
				.thenReturn(Optional.of(booking));

		service.cancel(CODE);

		assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
		assertThat(booking.getCancelledAt()).isEqualTo(NOW);
		verify(bookingRepository).findByConfirmationCodeHashForUpdate(hasher.hash(CODE));
	}

	@Test
	void shouldRejectSecondCancellationWith409AlreadyCancelled() {
		Booking booking = booking(LocalDate.of(2030, 1, 10));
		booking.cancel(NOW.minusSeconds(60));
		when(bookingRepository.findByConfirmationCodeHashForUpdate(hasher.hash(CODE)))
				.thenReturn(Optional.of(booking));

		assertConflict(() -> service.cancel(CODE), ErrorCode.BOOKING_ALREADY_CANCELLED);
	}

	@Test
	void shouldRejectCancellationAtOrAfterStartTimeWith409DeadlinePassed() {
		Booking atStart = booking(LocalDate.of(2026, 7, 15));
		ReflectionTestUtils.setField(atStart.getSlot(), "startTime", LocalTime.of(11, 0));
		when(bookingRepository.findByConfirmationCodeHashForUpdate(hasher.hash(CODE)))
				.thenReturn(Optional.of(atStart));
		assertConflict(() -> service.cancel(CODE), ErrorCode.CANCELLATION_DEADLINE_PASSED);

		Booking afterStart = booking(LocalDate.of(2020, 1, 1));
		when(bookingRepository.findByConfirmationCodeHashForUpdate(hasher.hash(CODE)))
				.thenReturn(Optional.of(afterStart));
		assertConflict(() -> service.cancel(CODE), ErrorCode.CANCELLATION_DEADLINE_PASSED);
	}

	@Test
	void shouldNotLogCodeOrHashDuringLookupAndCancellation(CapturedOutput output) {
		Booking booking = booking(LocalDate.of(2030, 1, 10));
		when(bookingRepository.findByConfirmationCodeHash(hasher.hash(CODE))).thenReturn(Optional.of(booking));
		when(bookingRepository.findByConfirmationCodeHashForUpdate(hasher.hash(CODE)))
				.thenReturn(Optional.of(booking));

		service.lookup(CODE);
		service.cancel(CODE);

		assertThat(output.toString()).doesNotContain(CODE).doesNotContain(hasher.hash(CODE));
	}

	private Booking booking(LocalDate day) {
		ServiceType serviceType = new ServiceType("Scolarité", null, "Africa/Casablanca");
		Slot slot = new Slot(serviceType, day, LocalTime.of(9, 0), LocalTime.of(9, 30));
		return new Booking(slot, "Alice", "alice@example.com", hasher.hash(CODE), NOW.minusSeconds(300));
	}

	private void assertNotFound(Runnable call) {
		assertThatThrownBy(call::run)
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(exception.getCode()).isEqualTo(ErrorCode.BOOKING_NOT_FOUND);
					assertThat(exception.getMessage()).isEqualTo("Réservation introuvable.");
				});
	}

	private void assertConflict(Runnable call, ErrorCode expected) {
		assertThatThrownBy(call::run)
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(exception.getCode()).isEqualTo(expected);
				});
	}

}
