package ma.fpl.rdv.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import ma.fpl.rdv.entity.BookingStatus;
import ma.fpl.rdv.entity.Slot;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

/**
 * Persistence of slots, including the pessimistic lock used by the booking flow.
 */
public interface SlotRepository extends JpaRepository<Slot, Long> {

	/**
	 * SELECT ... FOR UPDATE form used by {@code BookingService.create} before it
	 * checks availability and inserts a booking.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from Slot s where s.id = :id")
	Optional<Slot> findByIdForUpdate(@Param("id") Long id);

	List<Slot> findByServiceIdAndDate(Long serviceId, LocalDate date);

	List<Slot> findByServiceIdAndDateAndActiveTrue(Long serviceId, LocalDate date);

	boolean existsByServiceIdAndDateAndStartTimeAndActiveTrue(Long serviceId, LocalDate date, LocalTime startTime);

	Optional<Slot> findByServiceIdAndDateAndStartTimeAndActiveTrue(Long serviceId, LocalDate date, LocalTime startTime);

	/**
	 * Free, active, future slots of an active service on {@code date}.
	 * {@code nowDate}/{@code nowTime} are the current date/time in the service's
	 * own time zone; a slot starting exactly at {@code nowTime} is still free.
	 */
	@Query("""
			select s from Slot s
			where s.service.id = :serviceId
			  and s.service.active = true
			  and s.active = true
			  and s.date = :date
			  and not exists (
			      select b.id from Booking b
			      where b.slot = s and b.status = :status
			  )
			  and (s.date > :nowDate or (s.date = :nowDate and s.startTime >= :nowTime))
			order by s.startTime, s.id
			""")
	List<Slot> findAvailableOnDate(@Param("serviceId") Long serviceId,
			@Param("date") LocalDate date,
			@Param("nowDate") LocalDate nowDate,
			@Param("nowTime") LocalTime nowTime,
			@Param("status") BookingStatus status);

	/**
	 * Clock-friendly entry point: pass {@code LocalDateTime.now(clock)} with a
	 * {@code Clock} in the service's zone (never the JVM default zone).
	 */
	default List<Slot> findAvailableSlots(Long serviceId, LocalDate date, LocalDateTime now) {
		return findAvailableOnDate(serviceId, date, now.toLocalDate(), now.toLocalTime(), BookingStatus.CONFIRMED);
	}
}
