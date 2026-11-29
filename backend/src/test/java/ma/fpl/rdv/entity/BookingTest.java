package ma.fpl.rdv.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

final class BookingTest {

	private static final Instant CREATED_AT = Instant.parse("2030-06-14T10:00:00Z");
	private static final Instant CANCELLED_AT = Instant.parse("2030-06-14T10:15:00Z");

	@Test
	void shouldCreateAConfirmedBookingWithoutCancellationTimestamp() {
		Booking booking = newBooking();

		assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
		assertThat(booking.getCreatedAt()).isEqualTo(CREATED_AT);
		assertThat(booking.getCancelledAt()).isNull();
	}

	@Test
	void shouldSetCancelledStatusAndTimestampWhenCancelled() {
		Booking booking = newBooking();

		booking.cancel(CANCELLED_AT);

		assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
		assertThat(booking.getCancelledAt()).isEqualTo(CANCELLED_AT);
		assertThat(booking.getCreatedAt()).isEqualTo(CREATED_AT);
	}

	@Test
	void shouldRejectCancellingTheSameBookingTwice() {
		Booking booking = newBooking();
		booking.cancel(CANCELLED_AT);

		assertThatThrownBy(() -> booking.cancel(CANCELLED_AT.plusSeconds(1)))
				.isInstanceOf(IllegalStateException.class);
		assertThat(booking.getCancelledAt()).isEqualTo(CANCELLED_AT);
	}

	private Booking newBooking() {
		ServiceType service = new ServiceType("Test service", null, "Africa/Casablanca");
		Slot slot = new Slot(service, LocalDate.of(2030, 6, 15), LocalTime.of(9, 0), LocalTime.of(9, 30));
		return new Booking(slot, "Alice", "alice@example.com", "a".repeat(64), CREATED_AT);
	}
}
