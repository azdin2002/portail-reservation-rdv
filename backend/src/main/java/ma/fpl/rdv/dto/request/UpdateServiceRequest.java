package ma.fpl.rdv.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

@Schema(minProperties = 1)
public record UpdateServiceRequest(
		@Size(min = 1, max = 100) String name,
		@Size(max = 255) String description,
		@Size(max = 64) String timezone,
		Boolean active) {

	@JsonIgnore
	@Schema(hidden = true)
	@AssertTrue(message = "Au moins un champ doit être fourni.")
	public boolean isNotEmpty() {
		return name != null || description != null || timezone != null || active != null;
	}

}
