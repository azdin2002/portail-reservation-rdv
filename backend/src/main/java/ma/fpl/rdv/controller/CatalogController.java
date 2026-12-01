package ma.fpl.rdv.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Liste des services actifs"),
			@ApiResponse(responseCode = "500", description = "Erreur interne du serveur")
	})
	@Operation(summary = "Lister les services publics actifs")
	public List<ServiceResponse> services() {
		return catalogService.listActiveServices();
	}

	@GetMapping("/slots")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Créneaux disponibles"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable")
	})
	@Operation(summary = "Lister les créneaux disponibles")
	public List<SlotResponse> slots(
			@RequestParam Long serviceId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return catalogService.listAvailableSlots(serviceId, date);
	}

	@GetMapping("/slots/{id}")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Détail du créneau"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable")
	})
	@Operation(summary = "Détail d'un créneau réservable")
	public SlotDetailResponse slot(@PathVariable Long id) {
		return catalogService.findSlotDetail(id);
	}

}
