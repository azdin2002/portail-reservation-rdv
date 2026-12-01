package ma.fpl.rdv.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import ma.fpl.rdv.entity.AdminUser;
import ma.fpl.rdv.repository.AdminUserRepository;

@Component
public class AdminBootstrap implements ApplicationRunner {

	/** Mirrors {@code LoginRequest}: a shorter or longer username could never authenticate. */
	private static final int USERNAME_MIN_LENGTH = 3;
	private static final int USERNAME_MAX_LENGTH = 80;
	private static final int PASSWORD_MAX_LENGTH = 255;

	private final AdminUserRepository adminUserRepository;
	private final PasswordEncoder passwordEncoder;
	private final String username;
	private final String password;

	public AdminBootstrap(AdminUserRepository adminUserRepository, PasswordEncoder passwordEncoder,
			@Value("${APP_ADMIN_BOOTSTRAP_USERNAME:}") String username,
			@Value("${APP_ADMIN_BOOTSTRAP_PASSWORD:}") String password) {
		requireUsableCredentials(username, password);
		this.adminUserRepository = adminUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.username = username;
		this.password = password;
	}

	/**
	 * Fails fast instead of inserting an account that could never log in: the
	 * bootstrap only runs while no admin exists, so a bad value would otherwise
	 * lock the instance out for good. The value itself is never part of the message.
	 */
	private static void requireUsableCredentials(String username, String password) {
		if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
			return;
		}
		if (username.length() < USERNAME_MIN_LENGTH || username.length() > USERNAME_MAX_LENGTH) {
			throw new IllegalStateException(
					"APP_ADMIN_BOOTSTRAP_USERNAME doit contenir entre 3 et 80 caractères.");
		}
		if (password.length() > PASSWORD_MAX_LENGTH) {
			throw new IllegalStateException(
					"APP_ADMIN_BOOTSTRAP_PASSWORD ne doit pas dépasser 255 caractères.");
		}
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
			return;
		}
		if (adminUserRepository.count() > 0) {
			return;
		}
		// The password is hashed and never logged. A concurrent replica may win the
		// insert; that race is a harmless no-op.
		try {
			adminUserRepository.saveAndFlush(new AdminUser(username, passwordEncoder.encode(password)));
		}
		catch (DataIntegrityViolationException exception) {
			// Another replica already created the first admin.
		}
	}

}
