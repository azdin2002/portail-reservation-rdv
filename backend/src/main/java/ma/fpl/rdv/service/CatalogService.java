package ma.fpl.rdv.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.fpl.rdv.dto.response.ServiceResponse;
import ma.fpl.rdv.dto.response.SlotDetailResponse;
import ma.fpl.rdv.dto.response.SlotResponse;
import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;
import ma.fpl.rdv.mapper.CatalogMapper;
import ma.fpl.rdv.repository.BookingRepository;
import ma.fpl.rdv.repository.ServiceTypeRepository;
import ma.fpl.rdv.repository.SlotRepository;

@Service
@Transactional(readOnly = true)
public class CatalogService {

	private final ServiceTypeRepository serviceRepository;
	private final SlotRepository slotRepository;
	private final BookingRepository bookingRepository;
	private final CatalogMapper mapper;
	private final Clock clock;

	public CatalogService(ServiceTypeRepository serviceRepository, SlotRepository slotRepository,
			BookingRepository bookingRepository, CatalogMapper mapper, Clock clock) {
		this.serviceRepository = serviceRepository;
		this.slotRepository = slotRepository;
		this.bookingRepository = bookingRepository;
		this.mapper = mapper;
		this.clock = clock;
	}

	public List<ServiceResponse> listActiveServices() {
		return serviceRepository.findAllByActiveTrueOrderByNameAsc().stream()
				.map(mapper::toServiceResponse)
				.toList();
	}

	public List<SlotResponse> listAvailableSlots(Long serviceId, LocalDate date) {
		ServiceType service = serviceRepository.findById(serviceId).orElseThrow(this::serviceNotFound);
		if (!service.isActive()) {
			throw serviceNotFound();
		}
		LocalDateTime nowInServiceZone = LocalDateTime.ofInstant(clock.instant(), ZoneId.of(service.getTimezone()));
		return slotRepository.findAvailableSlots(serviceId, date, nowInServiceZone).stream()
				.map(mapper::toSlotResponse)
				.toList();
	}

	public SlotDetailResponse findSlotDetail(Long slotId) {
		Slot slot = slotRepository.findById(slotId).orElseThrow(this::slotNotFound);
		ServiceType service = slot.getService();
		if (!slot.isActive() || !service.isActive()
				|| bookingRepository.existsBySlotIdAndStatus(slotId, BookingStatus.CONFIRMED)) {
			throw slotNotFound();
		}
		LocalDateTime start = LocalDateTime.of(slot.getDate(), slot.getStartTime());
		LocalDateTime nowInServiceZone = LocalDateTime.ofInstant(clock.instant(), ZoneId.of(service.getTimezone()));
		if (start.isBefore(nowInServiceZone)) {
			throw slotNotFound();
		}
		return mapper.toSlotDetailResponse(slot);
	}

	private ApiException serviceNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.SERVICE_NOT_FOUND, "Service introuvable.");
	}

	private ApiException slotNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.SLOT_NOT_FOUND, "Ce créneau n'est plus disponible.");
	}

}
