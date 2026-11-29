package ma.fpl.rdv.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import ma.fpl.rdv.dto.request.CreateBookingRequest;
import ma.fpl.rdv.dto.response.BookingCreatedResponse;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.SlotRepository;

@ExtendWith(MockitoExtension.class)
final class BookingServiceTest {

	private static final Instant NOW = Instant.parse("2026-07-15T10:00:00Z");
	private static final LocalDate FUTURE_DAY = LocalDate.of(2035, 1, 10);
	private static final LocalTime START = LocalTime.of(9, 0);
	private static final LocalTime END = LocalTime.of(9, 30);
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
				Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void shouldReturnCreatedBookingAndPersistOnlyTheConfirmationCodeHash() {
		when(slotRepository.findByIdForUpdate(SLOT_ID)).thenReturn(Optional.of(activeSlot()));
		when(bookingRepository.existsBySlotIdAndStatus(SLOT_ID, BookingStatus.CONFIRMED)).thenReturn(false);
		when(codeGenerator.generate()).thenReturn(CODE);
		when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(invocation -> {
			Booking booking = invocation.getArgument(0);
			ReflectionTestUtils.setField(booking, "id", 105L);
			return booking;
		});

		BookingCreatedResponse response = service.create(request());

		assertThat(response.bookingId()).isEqualTo(105L);
		assertThat(response.serviceName()).isEqualTo("Scolarité");
		assertThat(response.date()).isEqualTo(FUTURE_DAY);
		assertThat(response.startTime()).isEqualTo(START);
		assertThat(response.endTime()).isEqualTo(END);
		assertThat(response.status()).isEqualTo("CONFIRMED");
		assertThat(response.confirmationCode()).isEqualTo(CODE);

		ArgumentCaptor<Booking> saved = ArgumentCaptor.forClass(Booking.class);
		verify(bookingRepository).saveAndFlush(saved.capture());
		Booking booking = saved.getValue();
		assertThat(booking.getConfirmationCodeHash()).isEqualTo(hasher.hash(CODE));
		assertThat(booking.getConfirmationCodeHash()).isNotEqualTo(CODE);
		assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
		assertThat(booking.getCreatedAt()).isEqualTo(NOW);
		assertThat(booking.getCancelledAt()).isNull();
		assertThat(Arrays.asList(booking.getConfirmationCodeHash(), booking.getClientName(),
				booking.getClientEmail())).noneMatch(value -> value.contains(CODE));
		verify(slotRepository).findByIdForUpdate(SLOT_ID);
	}

	@Test
	void shouldRejectPastSlotWith409SlotInPast() {
		when(slotRepository.findByIdForUpdate(SLOT_ID))
				.thenReturn(Optional.of(slot(LocalDate.of(2020, 1, 1), true, true)));

		assertConflict(() -> service.create(request()), ErrorCode.SLOT_IN_PAST);
		verify(bookingRepository, never()).saveAndFlush(any(Booking.class));
	}

	@Test
	void shouldRejectInactiveSlotWith409SlotInactive() {
		when(slotRepository.findByIdForUpdate(SLOT_ID)).thenReturn(Optional.of(slot(FUTURE_DAY, false, true)));

		assertConflict(() -> service.create(request()), ErrorCode.SLOT_INACTIVE);
		verify(bookingRepository, never()).saveAndFlush(any(Booking.class));
	}

	@Test
	void shouldRejectSlotOfInactiveServiceWith409SlotInactive() {
		when(slotRepository.findByIdForUpdate(SLOT_ID)).thenReturn(Optional.of(slot(FUTURE_DAY, true, false)));

		assertConflict(() -> service.create(request()), ErrorCode.SLOT_INACTIVE);
		verify(bookingRepository, never()).saveAndFlush(any(Booking.class));
	}

	@Test
	void shouldRejectAlreadyConfirmedSlotWith409SlotAlreadyBooked() {
		when(slotRepository.findByIdForUpdate(SLOT_ID)).thenReturn(Optional.of(activeSlot()));
		when(bookingRepository.existsBySlotIdAndStatus(SLOT_ID, BookingStatus.CONFIRMED)).thenReturn(true);

		assertConflict(() -> service.create(request()), ErrorCode.SLOT_ALREADY_BOOKED);
		verify(bookingRepository, never()).saveAndFlush(any(Booking.class));
	}

	@Test
	void shouldReturn404SlotNotFoundWhenSlotIsMissing() {
		when(slotRepository.findByIdForUpdate(SLOT_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.create(request()))
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(exception.getCode()).isEqualTo(ErrorCode.SLOT_NOT_FOUND);
				});
		verify(bookingRepository, never()).saveAndFlush(any(Booking.class));
	}

	@Test
	void shouldMapPartialUniqueIndexViolationTo409SlotAlreadyBooked() {
		String hash = hasher.hash(CODE);
		when(slotRepository.findByIdForUpdate(SLOT_ID)).thenReturn(Optional.of(activeSlot()));
		when(bookingRepository.existsBySlotIdAndStatus(SLOT_ID, BookingStatus.CONFIRMED)).thenReturn(false);
		when(codeGenerator.generate()).thenReturn(CODE);
		when(bookingRepository.saveAndFlush(any(Booking.class))).thenThrow(new DataIntegrityViolationException(
				"could not execute statement: duplicate key uq_booking_active_slot; hash=" + hash));

		assertConflict(() -> service.create(request()), ErrorCode.SLOT_ALREADY_BOOKED);
		verify(bookingRepository).saveAndFlush(any(Booking.class));
	}

	private void assertConflict(Runnable call, ErrorCode expected) {
		assertThatThrownBy(call::run)
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(exception.getCode()).isEqualTo(expected);
				});
	}

	private Slot activeSlot() {
		return slot(FUTURE_DAY, true, true);
	}

	private Slot slot(LocalDate date, boolean slotActive, boolean serviceActive) {
		ServiceType serviceType = new ServiceType("Scolarité", "Description", "Africa/Casablanca");
		if (!serviceActive) {
			serviceType.deactivate();
		}
		Slot slot = new Slot(serviceType, date, START, END);
		if (!slotActive) {
			slot.deactivate();
		}
		ReflectionTestUtils.setField(slot, "id", SLOT_ID);
		return slot;
	}

	private CreateBookingRequest request() {
		return new CreateBookingRequest(SLOT_ID, "Alice", "alice@example.com");
	}
}
