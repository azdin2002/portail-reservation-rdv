package ma.fpl.rdv.repository;

import java.util.List;
import java.util.Optional;

import ma.fpl.rdv.entity.ServiceType;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence of bookable services.
 */
public interface ServiceTypeRepository extends JpaRepository<ServiceType, Long> {

	List<ServiceType> findAllByOrderByNameAsc();

	List<ServiceType> findAllByActiveTrueOrderByNameAsc();

	Optional<ServiceType> findByName(String name);

	boolean existsByName(String name);
}
