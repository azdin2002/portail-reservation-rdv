package ma.fpl.rdv.repository;

import java.util.List;
import java.util.Optional;

import ma.fpl.rdv.entity.ServiceType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

/**
 * Persistence of bookable services.
 */
public interface ServiceTypeRepository extends JpaRepository<ServiceType, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from ServiceType s where s.id = :id")
	Optional<ServiceType> findByIdForUpdate(@Param("id") Long id);

	List<ServiceType> findAllByOrderByNameAsc();

	List<ServiceType> findAllByActiveTrueOrderByNameAsc();

	Optional<ServiceType> findByName(String name);

	boolean existsByName(String name);
}
