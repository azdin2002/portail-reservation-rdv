package ma.fpl.rdv.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ma.fpl.rdv.dto.response.ServiceResponse;
import ma.fpl.rdv.dto.response.SlotDetailResponse;
import ma.fpl.rdv.dto.response.SlotResponse;
import ma.fpl.rdv.service.CatalogService;

@RestController
@RequestMapping("/api")
public class CatalogController {

	private final CatalogService catalogService;

	public CatalogController(CatalogService catalogService) {
		this.catalogService = catalogService;
	}

	@GetMapping("/services")
	public List<ServiceResponse> services() {
		return catalogService.listActiveServices();
	}

	@GetMapping("/slots")
	public List<SlotResponse> slots(
			@RequestParam Long serviceId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return catalogService.listAvailableSlots(serviceId, date);
	}

	@GetMapping("/slots/{id}")
	public SlotDetailResponse slot(@PathVariable Long id) {
		return catalogService.findSlotDetail(id);
	}

}
