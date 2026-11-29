package ma.fpl.rdv;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * TEST ONLY — lives under {@code src/test} and is imported explicitly by the
 * booking and journey tests. Step 7 owns the real security rules; until then a
 * real HTTP client cannot reach the public booking routes because Boot's default
 * chain requires authentication and CSRF. This bean backs that default chain off,
 * and its order keeps it selected once step 7 adds the production chain.
 */
@TestConfiguration
public class TestSecurityConfig {

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	SecurityFilterChain permitAllForTest(HttpSecurity http) throws Exception {
		return http
				// Restrict the test-only chain so Spring Security's validator does not
				// see two "any request" chains once the production chain exists.
				.securityMatcher("/api/**")
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
				.build();
	}
}
