package ma.fpl.rdv.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import ma.fpl.rdv.entity.AdminUser;
import ma.fpl.rdv.repository.AdminUserRepository;

@Service
public final class AdminUserDetailsService implements UserDetailsService {

	private final AdminUserRepository adminUserRepository;

	public AdminUserDetailsService(AdminUserRepository adminUserRepository) {
		this.adminUserRepository = adminUserRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		AdminUser admin = adminUserRepository.findByUsername(username)
				.orElseThrow(() -> new UsernameNotFoundException("Administrateur introuvable."));
		return User.withUsername(admin.getUsername())
				.password(admin.getPasswordHash())
				.roles("ADMIN")
				.disabled(!admin.isEnabled())
				.build();
	}

}
