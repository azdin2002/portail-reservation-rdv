package ma.fpl.rdv.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.fpl.rdv.dto.request.CreateSlotRequest;
import ma.fpl.rdv.dto.request.UpdateSlotRequest;
import ma.fpl.rdv.dto.response.AdminSlotResponse;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;

@Service
@Transactional(readOnly = true)
public class AdminSlotService {

	private final SlotRepository slotRepository;
	private final ServiceTypeRepository serviceRepository;
	private final BookingRepository bookingRepository;
	private final Clock clock;

	public AdminSlotService(SlotRepository slotRepository, ServiceTypeRepository serviceRepository,
			BookingRepository bookingRepository, Clock clock) {
		this.slotRepository = slotRepository;
		this.serviceRepository = serviceRepository;
		this.bookingRepository = bookingRepository;
		this.clock = clock;
	}

	public List<AdminSlotResponse> list(Long serviceId, LocalDate date) {
		serviceRepository.findById(serviceId).orElseThrow(this::serviceNotFound);
		List<Slot> slots = slotRepository.findByServiceIdAndDate(serviceId, date);
		Map<Long, Set<BookingStatus>> statuses = statusesOf(slots.stream().map(Slot::getId).toList());
		return slots.stream()
				.map(slot -> toResponse(slot, statuses.getOrDefault(slot.getId(), Set.of())))
				.toList();
	}

	public AdminSlotResponse detail(Long id) {
		return toResponse(findSlot(id));
	}

	@Transactional
	public AdminSlotResponse create(CreateSlotRequest request) {
		ServiceType service = serviceRepository.findById(request.serviceId()).orElseThrow(this::serviceNotFound);
		if (!service.isActive()) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT, "Service désactivé.");
		}
		checkTimes(request.date(), request.startTime(), request.endTime(), service);
		checkOverlap(request.serviceId(), request.date(), request.startTime(), request.endTime(), null);
		try {
			return toResponse(slotRepository.saveAndFlush(
					new Slot(service, request.date(), request.startTime(), request.endTime())));
		}
		catch (DataIntegrityViolationException exception) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT,
					"Un créneau actif commence déjà à cette heure.");
		}
	}

	@Transactional
	public AdminSlotResponse update(Long id, UpdateSlotRequest request) {
		Slot slot = findSlot(id);
		boolean changingSchedule = (request.date() != null && !request.date().equals(slot.getDate()))
				|| (request.startTime() != null && !request.startTime().equals(slot.getStartTime()))
				|| (request.endTime() != null && !request.endTime().equals(slot.getEndTime()));
		boolean deactivating = Boolean.FALSE.equals(request.active());
		if ((changingSchedule || deactivating)
				&& bookingRepository.existsBySlotIdAndStatus(id, BookingStatus.CONFIRMED)) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT,
					"Ce créneau possède une réservation confirmée.");
		}

		LocalDate date = request.date() == null ? slot.getDate() : request.date();
		LocalTime start = request.startTime() == null ? slot.getStartTime() : request.startTime();
		LocalTime end = request.endTime() == null ? slot.getEndTime() : request.endTime();
		if (changingSchedule) {
			checkTimes(date, start, end, slot.getService());
			checkOverlap(slot.getService().getId(), date, start, end, id);
			slot.reschedule(date, start, end);
		}
		if (Boolean.TRUE.equals(request.active()) && !slot.isActive() && !changingSchedule) {
			checkTimes(slot.getDate(), slot.getStartTime(), slot.getEndTime(), slot.getService());
			checkOverlap(slot.getService().getId(), slot.getDate(), slot.getStartTime(), slot.getEndTime(), id);
		}
		if (request.active() != null) {
			if (request.active()) {
				slot.activate();
			}
			else {
				slot.deactivate();
			}
		}
		try {
			return toResponse(slotRepository.saveAndFlush(slot));
		}
		catch (DataIntegrityViolationException exception) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT,
					"Un créneau actif commence déjà à cette heure.");
		}
	}

	/**
	 * Locks the service row so concurrent slot creations serialise, then rejects
	 * any active slot whose half-open interval intersects the requested one.
	 * Back-to-back slots are allowed; the same start time is an overlap.
	 */
	private void checkOverlap(Long serviceId, LocalDate date, LocalTime start, LocalTime end, Long excludedId) {
		serviceRepository.findByIdForUpdate(serviceId).orElseThrow(this::serviceNotFound);
		boolean overlap = slotRepository.findByServiceIdAndDateAndActiveTrue(serviceId, date).stream()
				.filter(slot -> !Objects.equals(slot.getId(), excludedId))
				.anyMatch(slot -> start.isBefore(slot.getEndTime()) && end.isAfter(slot.getStartTime()));
		if (overlap) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.SLOT_OVERLAP,
					"Ce créneau chevauche un créneau actif.");
		}
	}

	private void checkTimes(LocalDate date, LocalTime start, LocalTime end, ServiceType service) {
		if (!end.isAfter(start)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
					"L'heure de fin doit être postérieure à l'heure de début.");
		}
		LocalDateTime startAt = LocalDateTime.of(date, start);
		LocalDateTime nowInServiceZone = LocalDateTime.ofInstant(clock.instant(),
				ZoneId.of(service.getTimezone()));
		if (!startAt.isAfter(nowInServiceZone)) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.SLOT_IN_PAST, "Ce créneau est passé.");
		}
	}

	private Slot findSlot(Long id) {
		return slotRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
				ErrorCode.SLOT_NOT_FOUND, "Créneau introuvable."));
	}

	private ApiException serviceNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.SERVICE_NOT_FOUND, "Service introuvable.");
	}

	private Map<Long, Set<BookingStatus>> statusesOf(Collection<Long> slotIds) {
		Map<Long, Set<BookingStatus>> result = new HashMap<>();
		if (slotIds.isEmpty()) {
			return result;
		}
		for (Object[] row : bookingRepository.findStatusesBySlotIds(slotIds)) {
			result.computeIfAbsent((Long) row[0], key -> EnumSet.noneOf(BookingStatus.class))
					.add((BookingStatus) row[1]);
		}
		return result;
	}

	private AdminSlotResponse toResponse(Slot slot, Set<BookingStatus> statuses) {
		String status;
		if (statuses.contains(BookingStatus.CONFIRMED)) {
			status = "CONFIRMED";
		}
		else if (statuses.contains(BookingStatus.CANCELLED)) {
			status = "CANCELLED_HISTORY";
		}
		else {
			status = "FREE";
		}
		return new AdminSlotResponse(slot.getId(), slot.getService().getId(), slot.getDate(),
				slot.getStartTime(), slot.getEndTime(), slot.isActive(), status);
	}

	private AdminSlotResponse toResponse(Slot slot) {
		String status;
		if (bookingRepository.existsBySlotIdAndStatus(slot.getId(), BookingStatus.CONFIRMED)) {
			status = "CONFIRMED";
		}
		else if (bookingRepository.existsBySlotIdAndStatus(slot.getId(), BookingStatus.CANCELLED)) {
			status = "CANCELLED_HISTORY";
		}
		else {
			status = "FREE";
		}
		return new AdminSlotResponse(slot.getId(), slot.getService().getId(), slot.getDate(),
				slot.getStartTime(), slot.getEndTime(), slot.isActive(), status);
	}

}
