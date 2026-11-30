package ma.fpl.rdv.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import ma.fpl.rdv.dto.request.LoginRequest;

final class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@Test
	void shouldMapApiExceptionToProblemDetailWithItsCode() {
		ResponseEntity<ProblemDetail> response = handler.handleApiException(
				new ApiException(HttpStatus.NOT_FOUND, ErrorCode.SLOT_NOT_FOUND, "Ce créneau n'est plus disponible."));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(response.getBody()).satisfies(body -> {
			assertThat(body.getDetail()).isEqualTo("Ce créneau n'est plus disponible.");
			assertThat(body.getTitle()).isEqualTo("Ressource introuvable");
			assertThat(body.getProperties().get("code")).isEqualTo("SLOT_NOT_FOUND");
		});
	}

	@Test
	void shouldMapMissingAndInvalidParametersToValidationErrors() {
		ResponseEntity<ProblemDetail> missing = handler.handleMissingParameter(
				new MissingServletRequestParameterException("serviceId", "Long"));
		ResponseEntity<ProblemDetail> invalid = handler.handleInvalidParameter(
				new MethodArgumentTypeMismatchException("abc", Long.class, "serviceId", null,
						new IllegalArgumentException()));

		assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(missing.getBody().getProperties().get("code")).isEqualTo("VALIDATION_ERROR");
		assertThat(missing.getBody().getDetail()).contains("serviceId");
		assertThat(invalid.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(invalid.getBody().getProperties().get("code")).isEqualTo("VALIDATION_ERROR");
		assertThat(invalid.getBody().getDetail()).contains("serviceId");

		assertValidationError(missing.getBody(), "serviceId", "obligatoire");
		assertValidationError(invalid.getBody(), "serviceId", "invalide");
	}

	@Test
	void shouldMapUnreadableAndInvalidBodiesToValidationErrors() throws Exception {
		ResponseEntity<ProblemDetail> unreadable = handler.handleUnreadableBody(
				new HttpMessageNotReadableException("JSON invalide"));

		BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "request");
		binding.addError(new FieldError("request", "email", "doit être valide"));
		MethodParameter parameter = new MethodParameter(
				GlobalExceptionHandlerTest.class.getDeclaredMethod("sample", String.class), 0);
		ResponseEntity<ProblemDetail> invalid = handler.handleInvalidBody(
				new MethodArgumentNotValidException(parameter, binding));

		assertThat(unreadable.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertValidationError(unreadable.getBody(), "body", "invalide");
		assertThat(invalid.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertValidationError(invalid.getBody(), "email", "doit être valide");
	}

	@Test
	void shouldMapConstraintViolationsToValidationErrors() {
		Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
		Set<ConstraintViolation<LoginRequest>> violations = validator.validate(new LoginRequest("", "secret"));
		ResponseEntity<ProblemDetail> response = handler.handleConstraintViolation(
				new ConstraintViolationException(violations));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(response.getBody().getProperties().get("code")).isEqualTo("VALIDATION_ERROR");
		List<?> errors = (List<?>) response.getBody().getProperties().get("errors");
		assertThat(errors).isNotEmpty();
	}

	@Test
	void shouldMapUnknownRouteTo404AndUnsupportedMethodTo405() {
		ResponseEntity<ProblemDetail> notFound = handler.handleUnknownRoute(
				new NoResourceFoundException(HttpMethod.GET, "/api/inconnu"));
		ResponseEntity<ProblemDetail> method = handler.handleUnsupportedMethod(
				new HttpRequestMethodNotSupportedException("DELETE"));

		assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(notFound.getBody().getProperties().get("code")).isEqualTo("RESOURCE_NOT_FOUND");
		assertThat(method.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
		assertThat(method.getBody().getProperties().get("code")).isEqualTo("METHOD_NOT_ALLOWED");
	}

	@Test
	void shouldMapDatabaseFailureTo503WithoutLeakingItsMessage() {
		ResponseEntity<ProblemDetail> response = handler.handleDataAccessFailure(
				new DataAccessResourceFailureException("secret connection detail"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(response.getBody().getDetail()).doesNotContain("secret");
		assertThat(response.getBody().getProperties().get("code")).isEqualTo("SERVICE_UNAVAILABLE");
	}

	private void sample(String value) {
		// Dummy method used only to build a MethodParameter for the validation test.
	}

	private void assertValidationError(ProblemDetail body, String field, String messagePart) {
		assertThat(body.getProperties().get("code")).isEqualTo("VALIDATION_ERROR");
		List<?> errors = (List<?>) body.getProperties().get("errors");
		assertThat(errors).singleElement().satisfies(error -> {
			Map<?, ?> entry = (Map<?, ?>) error;
			assertThat(entry.get("field")).isEqualTo(field);
			assertThat((String) entry.get("message")).contains(messagePart);
		});
	}

	@Test
	void shouldReturnGeneric500WithoutLeakingTheOriginalMessage() {
		ResponseEntity<ProblemDetail> response = handler.handleUnexpectedException(
				new IllegalStateException("secret database detail"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(response.getBody().getDetail()).doesNotContain("secret");
		assertThat(response.getBody().getProperties().get("code")).isEqualTo("INTERNAL_ERROR");
	}

}
