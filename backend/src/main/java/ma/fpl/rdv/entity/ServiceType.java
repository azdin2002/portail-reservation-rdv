package ma.fpl.rdv.entity;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A bookable service. Physical deletes are forbidden once slots exist; use
 * {@link #deactivate()} instead.
 */
@Entity
@Table(name = "service")
public class ServiceType {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false, updatable = false)
	private Long id;

	@Column(name = "name", nullable = false, length = 100, unique = true)
	private String name;

	@Column(name = "description", length = 255)
	private String description;

	@Column(name = "timezone", nullable = false, length = 64)
	private String timezone;

	@Column(name = "active", nullable = false)
	private boolean active;

	protected ServiceType() {
		// JPA only.
	}

	public ServiceType(String name, String description, String timezone) {
		this.name = Objects.requireNonNull(name, "name");
		this.description = description;
		this.timezone = Objects.requireNonNull(timezone, "timezone");
		this.active = true;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public String getTimezone() {
		return timezone;
	}

	public boolean isActive() {
		return active;
	}

	public void update(String newName, String newDescription, String newTimezone) {
		this.name = Objects.requireNonNull(newName, "name");
		this.description = newDescription;
		this.timezone = Objects.requireNonNull(newTimezone, "timezone");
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
		if (!(other instanceof ServiceType that)) {
			return false;
		}
		return id != null && id.equals(that.getId());
	}

	@Override
	public int hashCode() {
		// Constant keeps the hash stable for Hibernate proxies.
		return ServiceType.class.hashCode();
	}
}
