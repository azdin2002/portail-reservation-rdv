package ma.fpl.rdv.controller.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.fpl.rdv.dto.request.CreateSlotRequest;
import ma.fpl.rdv.dto.request.UpdateSlotRequest;
import ma.fpl.rdv.dto.response.AdminSlotResponse;
import ma.fpl.rdv.service.AdminSlotService;

@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "AdminSession")
public final class AdminSlotController {

	private final AdminSlotService service;

	public AdminSlotController(AdminSlotService service) {
		this.service = service;
	}

	@GetMapping("/services/{serviceId}/slots")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Créneaux du service pour la date demandée"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable")
	})
	@Operation(summary = "Lister les éléments d'administration")
	public List<AdminSlotResponse> list(@PathVariable Long serviceId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return service.list(serviceId, date);
	}

	@GetMapping("/slots/{id}")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Détail du créneau"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable")
	})
	@Operation(summary = "Détail d'un élément d'administration")
	public AdminSlotResponse detail(@PathVariable Long id) {
		return service.detail(id);
	}

	@PostMapping("/slots")
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Créneau créé"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "403", description = "Accès interdit"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable"),
			@ApiResponse(responseCode = "409", description = "Conflit métier")
	})
	@Operation(summary = "Créer une réservation")
	public ResponseEntity<AdminSlotResponse> create(@Valid @RequestBody CreateSlotRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
	}

	@PatchMapping("/slots/{id}")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Créneau modifié"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "403", description = "Accès interdit"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable"),
			@ApiResponse(responseCode = "409", description = "Conflit métier")
	})
	@Operation(summary = "Modifier un élément d'administration")
	public AdminSlotResponse update(@PathVariable Long id, @Valid @RequestBody UpdateSlotRequest request) {
		return service.update(id, request);
	}

}
