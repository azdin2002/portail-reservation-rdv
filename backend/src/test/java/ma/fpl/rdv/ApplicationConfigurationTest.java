package ma.fpl.rdv;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

final class ApplicationConfigurationTest {

	private final YamlPropertySourceLoader loader = new YamlPropertySourceLoader();

	@Test
	void shouldUseFlywayValidationAndJdbcSessionsByDefault() throws IOException {
		StandardEnvironment environment = environment("application.yml");

		assertThat(raw(environment, "spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
		assertThat(raw(environment, "spring.jpa.open-in-view")).isEqualTo("false");
		assertThat(raw(environment, "spring.flyway.enabled")).isEqualTo("true");
		assertThat(raw(environment, "spring.session.jdbc.initialize-schema")).isEqualTo("never");
		assertThat(raw(environment, "spring.jackson.time-zone")).isEqualTo("Africa/Casablanca");
		assertThat(raw(environment, "springdoc.swagger-ui.enabled")).isEqualTo("false");
		assertThat(raw(environment, "server.servlet.session.cookie.http-only")).isEqualTo("true");
		assertThat(raw(environment, "server.servlet.session.cookie.same-site")).isEqualTo("lax");
		assertThat(raw(environment, "management.endpoints.web.exposure.include")).isEqualTo("health,info");
		assertThat(raw(environment, "management.endpoint.health.probes.enabled")).isEqualTo("true");
	}

	@Test
	void shouldReadAllSecretsFromEnvironmentVariables() throws IOException {
		StandardEnvironment environment = environment("application.yml");

		assertThat(raw(environment, "spring.datasource.url")).isEqualTo("${DB_URL}");
		assertThat(raw(environment, "spring.datasource.username")).isEqualTo("${DB_USERNAME}");
		assertThat(raw(environment, "spring.datasource.password")).isEqualTo("${DB_PASSWORD}");
		assertThat(raw(environment, "server.servlet.session.cookie.secure")).isEqualTo("${SESSION_COOKIE_SECURE:true}");
		assertThat(raw(environment, "server.port")).isEqualTo("${SERVER_PORT:8080}");
	}

	@Test
	void shouldOverrideSecureCookieAndSwaggerForLocalProfile() throws IOException {
		StandardEnvironment environment = environment("application.yml", "application-local.yml");

		assertThat(raw(environment, "server.servlet.session.cookie.secure")).isEqualTo("false");
		assertThat(raw(environment, "springdoc.swagger-ui.enabled")).isEqualTo("true");
		assertThat(raw(environment, "spring.datasource.url")).contains("localhost:5432");
	}

	private String raw(StandardEnvironment environment, String key) {
		for (PropertySource<?> source : environment.getPropertySources()) {
			Object value = source.getProperty(key);
			if (value != null) {
				return value.toString();
			}
		}
		return null;
	}

	private StandardEnvironment environment(String... names) throws IOException {
		StandardEnvironment environment = new StandardEnvironment();
		for (String name : names) {
			List<PropertySource<?>> sources = loader.load(name, new ClassPathResource(name));
			sources.forEach(environment.getPropertySources()::addFirst);
		}
		return environment;
	}

}
