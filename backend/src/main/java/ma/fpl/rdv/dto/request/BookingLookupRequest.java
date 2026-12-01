package ma.fpl.rdv.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BookingLookupRequest(@NotBlank @Size(min = 1, max = 64) String confirmationCode) {
}
