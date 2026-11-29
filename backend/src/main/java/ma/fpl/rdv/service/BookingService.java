package ma.fpl.rdv.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.fpl.rdv.dto.request.CreateBookingRequest;
import ma.fpl.rdv.dto.response.BookingCreatedResponse;
import ma.fpl.rdv.dto.response.BookingDetailsResponse;
import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.SlotRepository;

@Service
public class BookingService {

	private final SlotRepository slotRepository;
	private final BookingRepository bookingRepository;
	private final ConfirmationCodeGenerator codeGenerator;
	private final ConfirmationCodeHasher hasher;
	private final Clock clock;

	public BookingService(SlotRepository slotRepository, BookingRepository bookingRepository,
			ConfirmationCodeGenerator codeGenerator, ConfirmationCodeHasher hasher, Clock clock) {
		this.slotRepository = slotRepository;
		this.bookingRepository = bookingRepository;
		this.codeGenerator = codeGenerator;
		this.hasher = hasher;
		this.clock = clock;
	}

	@Transactional
	public BookingCreatedResponse create(CreateBookingRequest request) {
		Slot slot = slotRepository.findByIdForUpdate(request.slotId()).orElseThrow(this::slotNotFound);
		ServiceType service = slot.getService();
		if (!slot.isActive() || !service.isActive()) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.SLOT_INACTIVE, "Ce créneau est désactivé.");
		}

		Instant now = clock.instant();
		LocalDateTime start = LocalDateTime.of(slot.getDate(), slot.getStartTime());
		LocalDateTime nowInServiceZone = LocalDateTime.ofInstant(now, ZoneId.of(service.getTimezone()));
		if (start.isBefore(nowInServiceZone)) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.SLOT_IN_PAST, "Ce créneau est passé.");
		}
		if (bookingRepository.existsBySlotIdAndStatus(slot.getId(), BookingStatus.CONFIRMED)) {
			throw alreadyBooked();
		}

		String code = codeGenerator.generate();
		String hash = hasher.hash(code);
		Booking booking = new Booking(slot, request.name(), request.email(), hash, now);
		try {
			// The partial unique index is the last barrier; never log its exception:
			// its message can contain SQL parameters, including the hash.
			bookingRepository.saveAndFlush(booking);
		}
		catch (DataIntegrityViolationException exception) {
			Throwable cause = exception.getMostSpecificCause();
			String detail = cause.getMessage();
			if (detail != null && detail.contains("uq_booking_active_slot")) {
				throw alreadyBooked();
			}
			throw exception;
		}

		return new BookingCreatedResponse(booking.getId(), service.getName(), slot.getDate(),
				slot.getStartTime(), slot.getEndTime(), BookingStatus.CONFIRMED.name(), code);
	}

	@Transactional(readOnly = true)
	public BookingDetailsResponse lookup(String confirmationCode) {
		Booking booking = bookingRepository.findByConfirmationCodeHash(hasher.hash(confirmationCode))
				.orElseThrow(this::bookingNotFound);
		return details(booking);
	}

	@Transactional
	public void cancel(String confirmationCode) {
		Booking booking = bookingRepository.findByConfirmationCodeHashForUpdate(hasher.hash(confirmationCode))
				.orElseThrow(this::bookingNotFound);
		if (booking.getStatus() != BookingStatus.CONFIRMED) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.BOOKING_ALREADY_CANCELLED,
					"Cette réservation est déjà annulée.");
		}
		Slot slot = booking.getSlot();
		Instant now = clock.instant();
		LocalDateTime start = LocalDateTime.of(slot.getDate(), slot.getStartTime());
		LocalDateTime nowInServiceZone = LocalDateTime.ofInstant(now,
				ZoneId.of(slot.getService().getTimezone()));
		if (!start.isAfter(nowInServiceZone)) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.CANCELLATION_DEADLINE_PASSED,
					"Le délai d'annulation est dépassé.");
		}
		booking.cancel(now);
	}

	private BookingDetailsResponse details(Booking booking) {
		Slot slot = booking.getSlot();
		return new BookingDetailsResponse(slot.getService().getName(), slot.getDate(),
				slot.getStartTime(), slot.getEndTime(), booking.getStatus().name());
	}

	private ApiException bookingNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.BOOKING_NOT_FOUND,
				"Réservation introuvable.");
	}

	private ApiException slotNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.SLOT_NOT_FOUND, "Créneau introuvable.");
	}

	private ApiException alreadyBooked() {
		return new ApiException(HttpStatus.CONFLICT, ErrorCode.SLOT_ALREADY_BOOKED,
				"Ce créneau n'est plus disponible.");
	}

}
