package ma.fpl.rdv.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateServiceRequest(
		@NotBlank @Size(max = 100) String name,
		@Size(max = 255) String description,
		@NotBlank @Size(max = 64) String timezone) {
}
