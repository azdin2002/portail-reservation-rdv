package ma.fpl.rdv.entity;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Administrator account with a BCrypt password hash (never a plain password).
 */
@Entity
@Table(name = "admin_user")
public class AdminUser {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false, updatable = false)
	private Long id;

	@Column(name = "username", nullable = false, length = 80, unique = true)
	private String username;

	@Column(name = "password_hash", nullable = false, length = 100)
	private String passwordHash;

	@Column(name = "enabled", nullable = false)
	private boolean enabled;

	protected AdminUser() {
		// JPA only.
	}

	public AdminUser(String username, String passwordHash) {
		this.username = Objects.requireNonNull(username, "username");
		this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
		this.enabled = true;
	}

	public Long getId() {
		return id;
	}

	public String getUsername() {
		return username;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void enable() {
		this.enabled = true;
	}

	public void disable() {
		this.enabled = false;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof AdminUser that)) {
			return false;
		}
		return id != null && id.equals(that.getId());
	}

	@Override
	public int hashCode() {
		// Constant keeps the hash stable for Hibernate proxies.
		return AdminUser.class.hashCode();
	}
}
