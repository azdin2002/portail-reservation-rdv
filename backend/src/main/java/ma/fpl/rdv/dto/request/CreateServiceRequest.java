package ma.fpl.rdv.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateServiceRequest(
		@NotBlank @Size(min = 1, max = 100) String name,
		@Size(max = 255) String description,
		@NotBlank @Size(min = 1, max = 64) String timezone) {
}
