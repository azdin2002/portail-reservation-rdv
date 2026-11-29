package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

final class FlywayMigrationIT extends AbstractIntegrationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void shouldApplyExactlyTwoSuccessfulFlywayMigrations() {
		List<String> versions = jdbcTemplate.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success = TRUE ORDER BY installed_rank",
				String.class);
		assertThat(versions).containsExactly("1", "2");

		List<String> descriptions = jdbcTemplate.queryForList(
				"SELECT description FROM flyway_schema_history WHERE success = TRUE ORDER BY installed_rank",
				String.class);
		assertThat(descriptions).containsExactly("init", "spring session");

		Integer failed = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM flyway_schema_history WHERE success = FALSE", Integer.class);
		assertThat(failed).isZero();
	}

	@Test
	void shouldCreateServiceSlotBookingAdminUserAndSpringSessionTables() {
		for (String table : List.of("service", "slot", "booking", "admin_user", "spring_session")) {
			Boolean exists = jdbcTemplate.queryForObject("""
					SELECT EXISTS (
					  SELECT 1 FROM information_schema.tables
					  WHERE table_schema = 'public' AND table_name = ?
					)
					""", Boolean.class, table);
			assertThat(exists).as("table %s exists", table).isTrue();
		}
	}

	@Test
	void shouldCreatePartialUniqueIndexesForActiveSlotsAndConfirmedBookings() {
		String slotIndex = indexDefinition("uq_slot_active_start");
		assertThat(slotIndex)
				.contains("CREATE UNIQUE INDEX")
				.contains("ON public.slot")
				.contains("(service_id, slot_date, start_time)")
				.contains("WHERE active");

		String bookingIndex = indexDefinition("uq_booking_active_slot");
		assertThat(bookingIndex)
				.contains("CREATE UNIQUE INDEX")
				.contains("ON public.booking")
				.contains("(slot_id)")
				.containsPattern("WHERE\\s+.*CONFIRMED");
	}

	@Test
	void shouldAllowAnIdenticalSlotOnlyAfterTheFirstOneIsDeactivated() {
		String serviceName = "partial-index-" + UUID.randomUUID();
		jdbcTemplate.update("INSERT INTO service(name) VALUES (?)", serviceName);
		Long serviceId = jdbcTemplate.queryForObject("SELECT id FROM service WHERE name = ?", Long.class, serviceName);
		Date day = Date.valueOf(LocalDate.of(2030, 1, 15));
		Time start = Time.valueOf(LocalTime.of(10, 0));
		Time end = Time.valueOf(LocalTime.of(10, 30));

		jdbcTemplate.update("INSERT INTO slot(service_id, slot_date, start_time, end_time) VALUES (?, ?, ?, ?)",
				serviceId, day, start, end);
		Long slotId = jdbcTemplate.queryForObject("""
				SELECT id FROM slot WHERE service_id = ? AND slot_date = ? AND start_time = ?
				""", Long.class, serviceId, day, start);

		assertThatThrownBy(() -> jdbcTemplate.update(
				"INSERT INTO slot(service_id, slot_date, start_time, end_time) VALUES (?, ?, ?, ?)",
				serviceId, day, start, end))
				.isInstanceOf(DataIntegrityViolationException.class);

		jdbcTemplate.update("UPDATE slot SET active = FALSE WHERE id = ?", slotId);
		jdbcTemplate.update("INSERT INTO slot(service_id, slot_date, start_time, end_time) VALUES (?, ?, ?, ?)",
				serviceId, day, start, end);

		Integer activeCount = jdbcTemplate.queryForObject("""
				SELECT COUNT(*) FROM slot
				WHERE service_id = ? AND slot_date = ? AND start_time = ? AND active
				""", Integer.class, serviceId, day, start);
		assertThat(activeCount).isEqualTo(1);
	}

	@Test
	void shouldCreateSlotLookupAndBookingSlotIndexes() {
		assertThat(indexDefinition("ix_slot_lookup"))
				.contains("ON public.slot")
				.contains("(service_id, slot_date, active)")
				.doesNotContain("UNIQUE");

		assertThat(indexDefinition("ix_booking_slot"))
				.contains("ON public.booking")
				.contains("(slot_id)")
				.doesNotContain("UNIQUE");
	}

	private String indexDefinition(String name) {
		String definition = jdbcTemplate.queryForObject("""
				SELECT indexdef FROM pg_indexes
				WHERE schemaname = 'public' AND indexname = ?
				""", String.class, name);
		assertThat(definition).as("index %s exists", name).isNotNull();
		return definition;
	}

}
