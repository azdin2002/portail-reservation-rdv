package ma.fpl.rdv.entity;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A time slot belonging to a {@link ServiceType}. Slots with history are
 * deactivated, never physically removed.
 */
@Entity
@Table(name = "slot")
public class Slot {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false, updatable = false)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "service_id", nullable = false)
	private ServiceType service;

	@Column(name = "slot_date", nullable = false)
	private LocalDate date;

	@Column(name = "start_time", nullable = false)
	private LocalTime startTime;

	@Column(name = "end_time", nullable = false)
	private LocalTime endTime;

	@Column(name = "active", nullable = false)
	private boolean active;

	protected Slot() {
		// JPA only.
	}

	public Slot(ServiceType service, LocalDate date, LocalTime startTime, LocalTime endTime) {
		this.service = Objects.requireNonNull(service, "service");
		this.date = Objects.requireNonNull(date, "date");
		this.startTime = Objects.requireNonNull(startTime, "startTime");
		this.endTime = Objects.requireNonNull(endTime, "endTime");
		this.active = true;
	}

	public Long getId() {
		return id;
	}

	public ServiceType getService() {
		return service;
	}

	public LocalDate getDate() {
		return date;
	}

	public LocalTime getStartTime() {
		return startTime;
	}

	public LocalTime getEndTime() {
		return endTime;
	}

	public boolean isActive() {
		return active;
	}

	public void reschedule(LocalDate newDate, LocalTime newStart, LocalTime newEnd) {
		this.date = Objects.requireNonNull(newDate, "date");
		this.startTime = Objects.requireNonNull(newStart, "startTime");
		this.endTime = Objects.requireNonNull(newEnd, "endTime");
	}

	public void activate() {
		this.active = true;
	}

	public void deactivate() {
		this.active = false;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof Slot that)) {
			return false;
		}
		return id != null && id.equals(that.getId());
	}

	@Override
	public int hashCode() {
		// Constant keeps the hash stable for Hibernate proxies.
		return Slot.class.hashCode();
	}
}
