package ma.fpl.rdv.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import ma.fpl.rdv.config.DemoProperties;
import ma.fpl.rdv.dto.response.DemoResponse;
import ma.fpl.rdv.exception.ApiException;
import ma.fpl.rdv.exception.ErrorCode;

@Service
@EnableConfigurationProperties(DemoProperties.class)
public final class DemoService {

	private static final int MAX_MS = 2000;

	private final DemoProperties properties;

	public DemoService(DemoProperties properties) {
		this.properties = properties;
	}

	public DemoResponse burn(int ms, String token) {
		if (!properties.enabled()) {
			throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND,
					"L'endpoint de démonstration est désactivé.");
		}
		if (!constantTimeEquals(token, properties.token())) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
					"Jeton de démonstration invalide.");
		}
		long durationMs = Math.min(MAX_MS, Math.max(1, ms));
		long start = System.nanoTime();
		long deadline = start + TimeUnit.MILLISECONDS.toNanos(durationMs);
		long accumulator = 0;
		while (System.nanoTime() < deadline) {
			accumulator = accumulator * 31 + (accumulator >>> 3) + 7;
		}
		// Keep the loop observable without ever exposing it in a response or log.
		if (accumulator == Long.MIN_VALUE) {
			throw new IllegalStateException("Unreachable CPU guard");
		}
		return new DemoResponse(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
	}

	private boolean constantTimeEquals(String provided, String expected) {
		if (provided == null || expected == null || expected.isBlank()) {
			return false;
		}
		return MessageDigest.isEqual(provided.getBytes(StandardCharsets.UTF_8),
				expected.getBytes(StandardCharsets.UTF_8));
	}

}
