package ma.fpl.rdv.service;

import java.time.ZoneId;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.fpl.rdv.dto.request.CreateServiceRequest;
import ma.fpl.rdv.dto.request.UpdateServiceRequest;
import ma.fpl.rdv.dto.response.AdminServiceResponse;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;
import ma.fpl.rdv.repository.ServiceTypeRepository;

@Service
@Transactional(readOnly = true)
public class AdminServiceService {

	private final ServiceTypeRepository serviceRepository;

	public AdminServiceService(ServiceTypeRepository serviceRepository) {
		this.serviceRepository = serviceRepository;
	}

	public List<AdminServiceResponse> list() {
		return serviceRepository.findAllByOrderByNameAsc().stream().map(this::toResponse).toList();
	}

	public AdminServiceResponse detail(Long id) {
		return toResponse(find(id));
	}

	@Transactional
	public AdminServiceResponse create(CreateServiceRequest request) {
		validateTimezone(request.timezone());
		if (serviceRepository.existsByName(request.name())) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT,
					"Un service porte déjà ce nom.");
		}
		try {
			return toResponse(serviceRepository.saveAndFlush(
					new ServiceType(request.name(), request.description(), request.timezone())));
		}
		catch (DataIntegrityViolationException exception) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT,
					"Un service porte déjà ce nom.");
		}
	}

	@Transactional
	public AdminServiceResponse update(Long id, UpdateServiceRequest request) {
		ServiceType service = find(id);
		String name = request.name() == null ? service.getName() : request.name();
		String description = request.description() == null ? service.getDescription() : request.description();
		String timezone = request.timezone() == null ? service.getTimezone() : request.timezone();
		if (request.name() != null && request.name().isBlank()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
					"Le nom du service ne peut pas être vide.");
		}
		validateTimezone(timezone);
		if (!name.equals(service.getName()) && serviceRepository.existsByName(name)) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT,
					"Un service porte déjà ce nom.");
		}
		service.update(name, description, timezone);
		if (request.active() != null) {
			if (request.active()) {
				service.activate();
			}
			else {
				service.deactivate();
			}
		}
		try {
			return toResponse(serviceRepository.saveAndFlush(service));
		}
		catch (DataIntegrityViolationException exception) {
			throw new ApiException(HttpStatus.CONFLICT, ErrorCode.RESOURCE_CONFLICT,
					"Un service porte déjà ce nom.");
		}
	}

	private ServiceType find(Long id) {
		return serviceRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
				ErrorCode.SERVICE_NOT_FOUND, "Service introuvable."));
	}

	private void validateTimezone(String timezone) {
		if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
					"Le fuseau horaire n'est pas un identifiant IANA valide.");
		}
	}

	private AdminServiceResponse toResponse(ServiceType service) {
		return new AdminServiceResponse(service.getId(), service.getName(), service.getDescription(),
				service.getTimezone(), service.isActive());
	}

}
