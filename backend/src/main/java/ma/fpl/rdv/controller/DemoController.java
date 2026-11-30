package ma.fpl.rdv.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import ma.fpl.rdv.dto.response.DemoResponse;
import ma.fpl.rdv.service.DemoService;

@RestController
@RequestMapping("/api/demo")
public final class DemoController {

	private final DemoService demoService;

	public DemoController(DemoService demoService) {
		this.demoService = demoService;
	}

	@Operation(summary = "Charge CPU bornée pour la démonstration HPA")
	@GetMapping("/cpu")
	public DemoResponse cpu(
			@RequestParam(defaultValue = "500") int ms,
			@RequestHeader(value = "X-Demo-Token", required = false) String token) {
		return demoService.burn(ms, token);
	}

}
