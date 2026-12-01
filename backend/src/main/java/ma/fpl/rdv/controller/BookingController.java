package ma.fpl.rdv.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.fpl.rdv.dto.request.BookingLookupRequest;
import ma.fpl.rdv.dto.request.CancelBookingRequest;
import ma.fpl.rdv.dto.request.CreateBookingRequest;
import ma.fpl.rdv.dto.response.BookingCreatedResponse;
import ma.fpl.rdv.dto.response.BookingDetailsResponse;
import ma.fpl.rdv.service.BookingService;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

	private final BookingService bookingService;

	public BookingController(BookingService bookingService) {
		this.bookingService = bookingService;
	}

	@PostMapping
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Réservation créée"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable"),
			@ApiResponse(responseCode = "409", description = "Conflit métier"),
			@ApiResponse(responseCode = "429", description = "Limite de requêtes dépassée (Nginx)")
	})
	@Operation(summary = "Créer une réservation")
	public ResponseEntity<BookingCreatedResponse> create(@Valid @RequestBody CreateBookingRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.create(request));
	}

	@PostMapping("/lookup")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Réservation trouvée"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable"),
			@ApiResponse(responseCode = "429", description = "Limite de requêtes dépassée (Nginx)")
	})
	@Operation(summary = "Consulter une réservation par code")
	public BookingDetailsResponse lookup(@Valid @RequestBody BookingLookupRequest request) {
		return bookingService.lookup(request.confirmationCode());
	}

	@PostMapping("/cancel")
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Réservation annulée"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "404", description = "Ressource introuvable"),
			@ApiResponse(responseCode = "409", description = "Conflit métier"),
			@ApiResponse(responseCode = "429", description = "Limite de requêtes dépassée (Nginx)")
	})
	@Operation(summary = "Annuler une réservation par code")
	public ResponseEntity<Void> cancel(@Valid @RequestBody CancelBookingRequest request) {
		bookingService.cancel(request.confirmationCode());
		return ResponseEntity.noContent().build();
	}

}
