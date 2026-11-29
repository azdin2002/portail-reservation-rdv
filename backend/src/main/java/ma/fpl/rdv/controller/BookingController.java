package ma.fpl.rdv.controller;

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
	public ResponseEntity<BookingCreatedResponse> create(@Valid @RequestBody CreateBookingRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.create(request));
	}

	@PostMapping("/lookup")
	public BookingDetailsResponse lookup(@Valid @RequestBody BookingLookupRequest request) {
		return bookingService.lookup(request.confirmationCode());
	}

	@PostMapping("/cancel")
	public ResponseEntity<Void> cancel(@Valid @RequestBody CancelBookingRequest request) {
		bookingService.cancel(request.confirmationCode());
		return ResponseEntity.noContent().build();
	}

}
