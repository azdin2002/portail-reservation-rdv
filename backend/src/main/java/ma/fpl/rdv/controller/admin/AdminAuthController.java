package ma.fpl.rdv.controller.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import ma.fpl.rdv.dto.request.LoginRequest;
import ma.fpl.rdv.dto.response.LoginResponse;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;

@RestController
@RequestMapping("/api/admin")
public final class AdminAuthController {

	private final AuthenticationManager authenticationManager;
	private final SecurityContextRepository securityContextRepository;

	public AdminAuthController(AuthenticationManager authenticationManager,
			SecurityContextRepository securityContextRepository) {
		this.authenticationManager = authenticationManager;
		this.securityContextRepository = securityContextRepository;
	}

	@PostMapping("/login")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Authentification réussie"),
			@ApiResponse(responseCode = "400", description = "Requête invalide"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "403", description = "Accès interdit"),
			@ApiResponse(responseCode = "429", description = "Limite de requêtes dépassée (Nginx)")
	})
	@Operation(summary = "Connexion administrateur")
	public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest,
			HttpServletResponse httpResponse) {
		try {
			Authentication authentication = authenticationManager.authenticate(
					new UsernamePasswordAuthenticationToken(request.username(), request.password()));
			// Rotate the session id on login (session-fixation protection).
			httpRequest.getSession(true);
			httpRequest.changeSessionId();
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(authentication);
			securityContextRepository.saveContext(context, httpRequest, httpResponse);
			return new LoginResponse(authentication.getName());
		}
		catch (AuthenticationException exception) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Identifiants invalides.");
		}
	}

	@PostMapping("/logout")
	@SecurityRequirement(name = "AdminSession")
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Déconnexion réussie"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "403", description = "Accès interdit")
	})
	@Operation(summary = "Déconnexion administrateur")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		if (request.getSession(false) != null) {
			request.getSession(false).invalidate();
		}
		SecurityContextHolder.clearContext();
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/me")
	@SecurityRequirement(name = "AdminSession")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Administrateur authentifié"),
			@ApiResponse(responseCode = "401", description = "Authentification requise"),
			@ApiResponse(responseCode = "403", description = "Accès interdit")
	})
	@Operation(summary = "Vérifier la session administrateur")
	public LoginResponse me() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Authentification requise.");
		}
		return new LoginResponse(authentication.getName());
	}

}
