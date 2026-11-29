package ma.fpl.rdv.dto.request;

import java.time.LocalDate;
import java.time.LocalTime;

public record UpdateSlotRequest(LocalDate date, LocalTime startTime, LocalTime endTime, Boolean active) {
}
