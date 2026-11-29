package ma.fpl.rdv.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.fpl.rdv.entity.Booking;
import ma.fpl.rdv.entity.BookingStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

/**
 * Persistence of bookings, looked up by the hash of the confirmation code.
 */
public interface BookingRepository extends JpaRepository<Booking, Long> {

	Optional<Booking> findByConfirmationCodeHash(String confirmationCodeHash);

	boolean existsBySlotIdAndStatus(Long slotId, BookingStatus status);

	@Query("select b.slot.id, b.status from Booking b where b.slot.id in :slotIds")
	List<Object[]> findStatusesBySlotIds(@Param("slotIds") Collection<Long> slotIds);

	/**
	 * Locks the booking row while the cancellation rules are checked.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from Booking b where b.confirmationCodeHash = :hash")
	Optional<Booking> findByConfirmationCodeHashForUpdate(@Param("hash") String hash);
}
