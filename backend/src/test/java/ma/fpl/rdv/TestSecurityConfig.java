package ma.fpl.rdv;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * TEST ONLY — lives under {@code src/test} and is imported explicitly by the
 * concurrency test. Step 7 owns the real security rules; until then a real HTTP
 * client cannot reach the public booking route because Boot's default chain
 * requires authentication and CSRF. This bean backs that default chain off.
 */
@TestConfiguration
public class TestSecurityConfig {

	@Bean
	SecurityFilterChain permitAllForTest(HttpSecurity http) throws Exception {
		return http
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
				.build();
	}
}
