package ma.fpl.rdv.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import ma.fpl.rdv.entity.AdminUser;
import ma.fpl.rdv.repository.AdminUserRepository;

@ExtendWith(MockitoExtension.class)
final class AdminBootstrapTest {

	@Mock
	private AdminUserRepository adminUserRepository;

	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	@Test
	void shouldNotCreateAdminWhenBootstrapVariablesAreMissing() throws Exception {
		new AdminBootstrap(adminUserRepository, passwordEncoder, "", "").run(null);
		new AdminBootstrap(adminUserRepository, passwordEncoder, "it-admin", "").run(null);

		verifyNoInteractions(adminUserRepository);
	}

	@Test
	void shouldRefuseBootstrapUsernameThatCouldNeverLogIn() {
		String password = "it-password-" + UUID.randomUUID();

		assertThatThrownBy(() -> new AdminBootstrap(adminUserRepository, passwordEncoder, "zz", password))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("APP_ADMIN_BOOTSTRAP_USERNAME")
				.hasMessageNotContaining(password);

		verifyNoInteractions(adminUserRepository);
	}

	@Test
	void shouldRefuseBootstrapPasswordLongerThanTheLoginLimit() {
		String password = "x".repeat(256);

		assertThatThrownBy(() -> new AdminBootstrap(adminUserRepository, passwordEncoder, "it-admin", password))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("APP_ADMIN_BOOTSTRAP_PASSWORD")
				.hasMessageNotContaining(password);

		verifyNoInteractions(adminUserRepository);
	}

	@Test
	void shouldCreateExactlyOneBcryptHashedAdminWhenBothVariablesAreSet() throws Exception {
		String username = "it-admin-" + UUID.randomUUID();
		String password = "it-password-" + UUID.randomUUID();
		when(adminUserRepository.count()).thenReturn(0L);
		when(adminUserRepository.saveAndFlush(any(AdminUser.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		new AdminBootstrap(adminUserRepository, passwordEncoder, username, password).run(null);

		ArgumentCaptor<AdminUser> saved = ArgumentCaptor.forClass(AdminUser.class);
		verify(adminUserRepository).saveAndFlush(saved.capture());
		AdminUser admin = saved.getValue();
		assertThat(admin.getUsername()).isEqualTo(username);
		assertThat(admin.isEnabled()).isTrue();
		assertThat(admin.getPasswordHash()).isNotEqualTo(password).startsWith("$2");
		assertThat(passwordEncoder.matches(password, admin.getPasswordHash())).isTrue();
	}

	@Test
	void shouldNotCreateSecondAdminWhenOneAlreadyExists() throws Exception {
		when(adminUserRepository.count()).thenReturn(1L);

		new AdminBootstrap(adminUserRepository, passwordEncoder, "it-admin-" + UUID.randomUUID(),
				"it-password-" + UUID.randomUUID()).run(null);

		verify(adminUserRepository, never()).saveAndFlush(any(AdminUser.class));
	}

}
