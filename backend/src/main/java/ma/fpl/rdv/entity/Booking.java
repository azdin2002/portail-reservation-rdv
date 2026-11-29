package ma.fpl.rdv.entity;

import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A client booking. Cancelling keeps the row and records the cancellation time.
 */
@Entity
@Table(name = "booking")
public class Booking {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false, updatable = false)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "slot_id", nullable = false)
	private Slot slot;

	@Column(name = "client_name", nullable = false, length = 100)
	private String clientName;

	@Column(name = "client_email", nullable = false, length = 254)
	private String clientEmail;

	@Column(name = "confirmation_code_hash", nullable = false, length = 64, unique = true)
	private String confirmationCodeHash;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 12)
	private BookingStatus status;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "cancelled_at")
	private Instant cancelledAt;

	protected Booking() {
		// JPA only.
	}

	public Booking(Slot slot, String clientName, String clientEmail, String confirmationCodeHash, Instant createdAt) {
		this.slot = Objects.requireNonNull(slot, "slot");
		this.clientName = Objects.requireNonNull(clientName, "clientName");
		this.clientEmail = Objects.requireNonNull(clientEmail, "clientEmail");
		this.confirmationCodeHash = Objects.requireNonNull(confirmationCodeHash, "confirmationCodeHash");
		this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
		this.status = BookingStatus.CONFIRMED;
		this.cancelledAt = null;
	}

	public Long getId() {
		return id;
	}

	public Slot getSlot() {
		return slot;
	}

	public String getClientName() {
		return clientName;
	}

	public String getClientEmail() {
		return clientEmail;
	}

	public String getConfirmationCodeHash() {
		return confirmationCodeHash;
	}

	public BookingStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getCancelledAt() {
		return cancelledAt;
	}

	/**
	 * Moves a confirmed booking to {@link BookingStatus#CANCELLED} and stamps the
	 * cancellation instant. A cancelled booking can never be cancelled twice.
	 *
	 * @param now cancellation instant, supplied by the caller's {@code Clock}
	 * @throws IllegalStateException if the booking is not confirmed
	 */
	public void cancel(Instant now) {
		Objects.requireNonNull(now, "now");
		if (status == BookingStatus.CANCELLED) {
			throw new IllegalStateException("La réservation est déjà annulée.");
		}
		if (status != BookingStatus.CONFIRMED) {
			throw new IllegalStateException("Seule une réservation confirmée peut être annulée.");
		}
		this.status = BookingStatus.CANCELLED;
		this.cancelledAt = now;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof Booking that)) {
			return false;
		}
		return id != null && id.equals(that.getId());
	}

	@Override
	public int hashCode() {
		// Constant keeps the hash stable for Hibernate proxies.
		return Booking.class.hashCode();
	}
}
