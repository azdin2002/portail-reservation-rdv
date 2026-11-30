package ma.fpl.rdv.security;

import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	private final boolean swaggerEnabled;

	public SecurityConfig(@Value("${springdoc.swagger-ui.enabled:false}") boolean swaggerEnabled) {
		this.swaggerEnabled = swaggerEnabled;
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	@Bean
	public org.springframework.security.authentication.AuthenticationManager authenticationManager(
			AuthenticationConfiguration configuration) throws Exception {
		return configuration.getAuthenticationManager();
	}

	@Bean
	public CsrfTokenRepository csrfTokenRepository() {
		return CookieCsrfTokenRepository.withHttpOnlyFalse();
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http, ApiAuthenticationEntryPoint entryPoint,
			ApiAccessDeniedHandler accessDeniedHandler, CsrfTokenRepository csrfTokenRepository) throws Exception {
		http
				.csrf(csrf -> csrf
						.csrfTokenRepository(csrfTokenRepository)
						.csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
						// Public anonymous endpoints are exempt; /api/admin/** (including login) is not.
						.ignoringRequestMatchers(request -> !request.getServletPath().startsWith("/api/admin/")))
				.addFilterAfter(new CsrfCookieFilter(csrfTokenRepository), CsrfFilter.class)
				.authorizeHttpRequests(requests -> {
					requests.requestMatchers("/api/admin/login").permitAll();
					requests.requestMatchers("/api/admin/**").hasRole("ADMIN");
					if (swaggerEnabled) {
						requests.requestMatchers("/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/**",
								"/swagger-ui/**", "/swagger-ui.html").permitAll();
					}
					// Actuator is internal-only (not exposed by Nginx); disabled endpoints
					// return 404 from the management layer rather than a security 401.
					requests.requestMatchers("/actuator/**", "/api/**").permitAll();
					requests.anyRequest().denyAll();
				})
				.sessionManagement(session -> session
						.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
						.sessionFixation().migrateSession())
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(entryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable);
		return http.build();
	}

	/** SPA pattern: the token is read from the X-XSRF-TOKEN header sent by the frontend. */
	static final class SpaCsrfTokenRequestHandler extends CsrfTokenRequestAttributeHandler {

		private final CsrfTokenRequestAttributeHandler delegate = new CsrfTokenRequestAttributeHandler();

		@Override
		public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
			delegate.handle(request, response, csrfToken);
		}

		@Override
		public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
			String header = request.getHeader("X-XSRF-TOKEN");
			return StringUtils.hasText(header) ? header : delegate.resolveCsrfTokenValue(request, csrfToken);
		}

	}

}
