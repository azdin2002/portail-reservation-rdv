package ma.fpl.rdv.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
		@NotBlank @Size(min = 3, max = 80) String username,
		@NotBlank @Size(min = 1, max = 255) @Schema(format = "password", writeOnly = true) String password) {
}
