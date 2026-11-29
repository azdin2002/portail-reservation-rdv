package ma.fpl.rdv.repository;

import java.util.Optional;

import ma.fpl.rdv.entity.AdminUser;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence of administrator accounts.
 */
public interface AdminUserRepository extends JpaRepository<AdminUser, Long> {

	Optional<AdminUser> findByUsername(String username);
}
