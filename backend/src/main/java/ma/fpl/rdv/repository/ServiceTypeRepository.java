package ma.fpl.rdv.repository;

import java.util.Optional;

import ma.fpl.rdv.entity.ServiceType;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence of bookable services.
 */
public interface ServiceTypeRepository extends JpaRepository<ServiceType, Long> {

	Optional<ServiceType> findByName(String name);

	boolean existsByName(String name);
}
