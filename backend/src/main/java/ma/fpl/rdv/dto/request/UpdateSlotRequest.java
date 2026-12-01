package ma.fpl.rdv.dto.request;

import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;

@Schema(minProperties = 1)
public record UpdateSlotRequest(LocalDate date, LocalTime startTime, LocalTime endTime, Boolean active) {

	@JsonIgnore
	@Schema(hidden = true)
	@AssertTrue(message = "Au moins un champ doit être fourni.")
	public boolean isNotEmpty() {
		return date != null || startTime != null || endTime != null || active != null;
	}

}
