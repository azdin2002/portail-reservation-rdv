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

	private final AdminUserRepository adminUserRepository;
	private final PasswordEncoder passwordEncoder;
	private final String username;
	private final String password;

	public AdminBootstrap(AdminUserRepository adminUserRepository, PasswordEncoder passwordEncoder,
			@Value("${APP_ADMIN_BOOTSTRAP_USERNAME:}") String username,
			@Value("${APP_ADMIN_BOOTSTRAP_PASSWORD:}") String password) {
		this.adminUserRepository = adminUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.username = username;
		this.password = password;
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
