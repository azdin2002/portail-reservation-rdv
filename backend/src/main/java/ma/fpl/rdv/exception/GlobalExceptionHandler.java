package ma.fpl.rdv.exception;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ProblemDetail> handleApiException(ApiException exception) {
		return problem(exception.getStatus(), exception.getCode(), exception.getMessage());
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	public ResponseEntity<ProblemDetail> handleMissingParameter(MissingServletRequestParameterException exception) {
		return validationProblem(exception.getParameterName(),
				"Le paramètre '" + exception.getParameterName() + "' est obligatoire.");
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ProblemDetail> handleInvalidParameter(MethodArgumentTypeMismatchException exception) {
		return validationProblem(exception.getName(),
				"La valeur du paramètre '" + exception.getName() + "' est invalide.");
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ProblemDetail> handleUnreadableBody(HttpMessageNotReadableException exception) {
		return validationProblem("body", "Le corps de la requête est invalide.");
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ProblemDetail> handleInvalidBody(MethodArgumentNotValidException exception) {
		List<Map<String, String>> errors = exception.getBindingResult().getFieldErrors().stream()
				.map(this::fieldError)
				.toList();
		return validationProblem(errors, "La requête contient des champs invalides.");
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException exception) {
		List<Map<String, String>> errors = exception.getConstraintViolations().stream()
				.map(this::fieldError)
				.toList();
		return validationProblem(errors, "La requête contient des champs invalides.");
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ProblemDetail> handleUnknownRoute(NoResourceFoundException exception) {
		return problem(HttpStatus.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND, "Ressource introuvable.");
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ProblemDetail> handleUnsupportedMethod(HttpRequestMethodNotSupportedException exception) {
		return problem(HttpStatus.METHOD_NOT_ALLOWED, ErrorCode.METHOD_NOT_ALLOWED,
				"Méthode HTTP non autorisée.");
	}

	@ExceptionHandler(DataAccessResourceFailureException.class)
	public ResponseEntity<ProblemDetail> handleDataAccessFailure(DataAccessResourceFailureException exception) {
		LOG.error("Database dependency unavailable ({})", exception.getClass().getSimpleName());
		return problem(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE,
				"La base de données est momentanément indisponible.");
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ProblemDetail> handleUnexpectedException(Exception exception) {
		// Neither the message nor the stack trace is logged: they may contain secrets.
		LOG.error("Unexpected error of type {}", exception.getClass().getSimpleName());
		return problem(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
				"Une erreur inattendue s'est produite.");
	}

	private Map<String, String> fieldError(ConstraintViolation<?> violation) {
		String field = violation.getPropertyPath() == null ? "request" : violation.getPropertyPath().toString();
		return Map.of("field", field, "message",
				violation.getMessage() == null ? "Valeur invalide" : violation.getMessage());
	}

	private Map<String, String> fieldError(FieldError error) {
		String message = error.getDefaultMessage() == null ? "Valeur invalide" : error.getDefaultMessage();
		return Map.of("field", error.getField(), "message", message);
	}

	private ResponseEntity<ProblemDetail> validationProblem(String field, String detail) {
		return validationProblem(List.of(Map.of("field", field, "message", detail)), detail);
	}

	private ResponseEntity<ProblemDetail> validationProblem(List<Map<String, String>> errors, String detail) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
		body.setTitle("Requête invalide");
		body.setProperty("code", ErrorCode.VALIDATION_ERROR.name());
		body.setProperty("errors", errors);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
	}

	private ResponseEntity<ProblemDetail> problem(HttpStatus status, ErrorCode code, String detail) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
		body.setTitle(title(status));
		body.setProperty("code", code.name());
		return ResponseEntity.status(status).body(body);
	}

	private String title(HttpStatus status) {
		return switch (status) {
			case BAD_REQUEST -> "Requête invalide";
			case NOT_FOUND -> "Ressource introuvable";
			case CONFLICT -> "Conflit métier";
			case UNAUTHORIZED -> "Authentification requise";
			case FORBIDDEN -> "Accès interdit";
			case SERVICE_UNAVAILABLE -> "Service indisponible";
			case METHOD_NOT_ALLOWED -> "Méthode non autorisée";
			case PAYLOAD_TOO_LARGE -> "Requête trop volumineuse";
			default -> "Erreur interne";
		};
	}

}
