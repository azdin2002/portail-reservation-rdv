package ma.fpl.rdv.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

final class TimeConfigTest {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
			.withUserConfiguration(TimeConfig.class);

	@Test
	void shouldExposeASingleClockInTheAfricaCasablancaZone() {
		contextRunner.run(context -> {
			assertThat(context).hasSingleBean(Clock.class);
			assertThat(context.getBean(Clock.class).getZone()).isEqualTo(TimeConfig.ZONE);
			assertThat(TimeConfig.ZONE.getId()).isEqualTo("Africa/Casablanca");
		});
	}

}
