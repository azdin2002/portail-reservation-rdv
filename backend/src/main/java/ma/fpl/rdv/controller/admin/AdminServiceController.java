package ma.fpl.rdv.controller.admin;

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
public final class AdminServiceController {

	private final AdminServiceService service;

	public AdminServiceController(AdminServiceService service) {
		this.service = service;
	}

	@GetMapping
	public List<AdminServiceResponse> list() {
		return service.list();
	}

	@GetMapping("/{id}")
	public AdminServiceResponse detail(@PathVariable Long id) {
		return service.detail(id);
	}

	@PostMapping
	public ResponseEntity<AdminServiceResponse> create(@Valid @RequestBody CreateServiceRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
	}

	@PatchMapping("/{id}")
	public AdminServiceResponse update(@PathVariable Long id, @Valid @RequestBody UpdateServiceRequest request) {
		return service.update(id, request);
	}

}
