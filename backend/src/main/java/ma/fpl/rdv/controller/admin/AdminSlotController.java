package ma.fpl.rdv.controller.admin;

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
public final class AdminSlotController {

	private final AdminSlotService service;

	public AdminSlotController(AdminSlotService service) {
		this.service = service;
	}

	@GetMapping("/services/{serviceId}/slots")
	public List<AdminSlotResponse> list(@PathVariable Long serviceId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return service.list(serviceId, date);
	}

	@GetMapping("/slots/{id}")
	public AdminSlotResponse detail(@PathVariable Long id) {
		return service.detail(id);
	}

	@PostMapping("/slots")
	public ResponseEntity<AdminSlotResponse> create(@Valid @RequestBody CreateSlotRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
	}

	@PatchMapping("/slots/{id}")
	public AdminSlotResponse update(@PathVariable Long id, @Valid @RequestBody UpdateSlotRequest request) {
		return service.update(id, request);
	}

}
