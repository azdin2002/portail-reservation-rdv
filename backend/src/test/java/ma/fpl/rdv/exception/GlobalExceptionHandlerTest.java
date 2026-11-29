package ma.fpl.rdv.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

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
