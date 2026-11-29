package ma.fpl.rdv.dto.request;

import jakarta.validation.constraints.Size;

public record UpdateServiceRequest(
		@Size(max = 100) String name,
		@Size(max = 255) String description,
		@Size(max = 64) String timezone,
		Boolean active) {
}
