package ma.fpl.rdv.mapper;

import org.springframework.stereotype.Component;

import ma.fpl.rdv.dto.response.ServiceResponse;
import ma.fpl.rdv.dto.response.SlotDetailResponse;
import ma.fpl.rdv.dto.response.SlotResponse;
import ma.fpl.rdv.entity.ServiceType;
import ma.fpl.rdv.entity.Slot;

@Component
public class CatalogMapper {

	public ServiceResponse toServiceResponse(ServiceType service) {
		return new ServiceResponse(service.getId(), service.getName(), service.getDescription(), service.getTimezone());
	}

	public SlotResponse toSlotResponse(Slot slot) {
		return new SlotResponse(slot.getId(), slot.getDate(), slot.getStartTime(), slot.getEndTime());
	}

	public SlotDetailResponse toSlotDetailResponse(Slot slot) {
		ServiceType service = slot.getService();
		return new SlotDetailResponse(slot.getId(), service.getId(), service.getName(), service.getTimezone(),
				slot.getDate(), slot.getStartTime(), slot.getEndTime());
	}

}
