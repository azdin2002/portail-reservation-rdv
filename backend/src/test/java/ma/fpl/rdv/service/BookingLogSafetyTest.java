package ma.fpl.rdv.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import ma.fpl.rdv.dto.request.CreateBookingRequest;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.SlotRepository;

@ExtendWith({ MockitoExtension.class, OutputCaptureExtension.class })
final class BookingLogSafetyTest {

	private static final Long SLOT_ID = 42L;
	private static final String CODE = "ABCDEF-GHJKL-MNPQR-STVWX-YZ012";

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
				Clock.fixed(Instant.parse("2026-07-15T10:00:00Z"), ZoneOffset.UTC));
	}

	@Test
	void shouldCaptureConsoleLogsSoSafetyAssertionsAreNotVacuous(CapturedOutput output) {
		LoggerFactory.getLogger(BookingLogSafetyTest.class).info("RDV_LOG_CAPTURE_MARKER");

		assertThat(output.toString()).contains("RDV_LOG_CAPTURE_MARKER");
	}

	@Test
	void shouldNotLogThePlainCodeOrItsHashOnSuccessfulBooking(CapturedOutput output) {
		stubValidSlot();
		when(bookingRepository.saveAndFlush(any(Booking.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		service.create(new CreateBookingRequest(SLOT_ID, "Alice", "alice@example.com"));

		assertThat(output.toString()).doesNotContain(CODE).doesNotContain(hasher.hash(CODE));
	}

	@Test
	void shouldNotLogTheHashWhenTheUniqueViolationMessageContainsIt(CapturedOutput output) {
		String hash = hasher.hash(CODE);
		stubValidSlot();
		when(bookingRepository.saveAndFlush(any(Booking.class))).thenThrow(new DataIntegrityViolationException(
				"duplicate key value violates unique constraint uq_booking_active_slot; hash=" + hash));

		assertThatThrownBy(() -> service.create(new CreateBookingRequest(SLOT_ID, "Alice", "alice@example.com")))
				.isInstanceOf(ApiException.class);

		assertThat(output.toString()).doesNotContain(CODE).doesNotContain(hash);
	}

	private void stubValidSlot() {
		ServiceType serviceType = new ServiceType("Scolarité", null, "Africa/Casablanca");
		Slot slot = new Slot(serviceType, LocalDate.of(2035, 1, 10), LocalTime.of(9, 0), LocalTime.of(9, 30));
		ReflectionTestUtils.setField(slot, "id", SLOT_ID);
		when(slotRepository.findByIdForUpdate(SLOT_ID)).thenReturn(Optional.of(slot));
		when(bookingRepository.existsBySlotIdAndStatus(SLOT_ID, BookingStatus.CONFIRMED)).thenReturn(false);
		when(codeGenerator.generate()).thenReturn(CODE);
	}
}
