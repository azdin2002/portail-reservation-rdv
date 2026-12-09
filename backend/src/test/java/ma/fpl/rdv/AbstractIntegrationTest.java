package ma.fpl.rdv;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Base for integration tests that need the real PostgreSQL 16 schema.
 * The container is a single static instance, started once by {@link ServiceConnection}
 * and shared by every subclass through the cached Spring context.
 */
@SpringBootTest
public abstract class AbstractIntegrationTest {

	@ServiceConnection
	protected static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16.16-alpine");

	@DynamicPropertySource
	static void datasourcePlaceholders(DynamicPropertyRegistry registry) {
		// application.yml has ${DB_URL}/${DB_USERNAME}/${DB_PASSWORD} with no default.
		// @ServiceConnection supplies the real spring.datasource.* values from the
		// running container; these test-only dummies only let the YAML resolve when
		// no host environment variables are set. They are not credentials.
		registry.add("DB_URL", () -> "jdbc:postgresql://placeholder:5432/placeholder");
		registry.add("DB_USERNAME", () -> "placeholder");
		registry.add("DB_PASSWORD", () -> "placeholder");
	}

}
