package ma.fpl.rdv.controller.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.fpl.rdv.dto.request.CreateServiceRequest;
import ma.fpl.rdv.dto.request.UpdateServiceRequest;
import ma.fpl.rdv.dto.response.AdminServiceResponse;
import ma.fpl.rdv.service.AdminServiceService;

@RestController
@RequestMapping("/api/admin/services")
@SecurityRequirement(name = "AdminSession")
public final class AdminServiceController {

	private final AdminServiceService service;

	public AdminServiceController(AdminServiceService service) {
		this.service = service;
	}

	@GetMapping
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Liste des services"),
			@ApiResponse(responseCode = "401", description = "Authentification requise")
	})
	@Operation(summary = "Lister les éléments d'administration")
	public List<AdminServiceResponse> list() {
		return service.list();
	}

	@GetMapping("/{id}")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Détail du service"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable")
	})
	@Operation(summary = "Détail d'un élément d'administration")
	public AdminServiceResponse detail(@PathVariable Long id) {
		return service.detail(id);
	}

	@PostMapping
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Service créé"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "403", description = "Accès interdit"),
			@ApiResponse(responseCode = "409", description = "Conflit métier")
	})
	@Operation(summary = "Créer une réservation")
	public ResponseEntity<AdminServiceResponse> create(@Valid @RequestBody CreateServiceRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
	}

	@PatchMapping("/{id}")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Service modifié"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "403", description = "Accès interdit"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable"),
			@ApiResponse(responseCode = "409", description = "Conflit métier")
	})
	@Operation(summary = "Modifier un élément d'administration")
	public AdminServiceResponse update(@PathVariable Long id, @Valid @RequestBody UpdateServiceRequest request) {
		return service.update(id, request);
	}

}
