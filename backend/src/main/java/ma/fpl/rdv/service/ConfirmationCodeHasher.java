package ma.fpl.rdv.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

/**
 * Hashes confirmation codes with SHA-256. Case and separators are ignored so
 * users can type the displayed code loosely.
 */
@Component
public final class ConfirmationCodeHasher {

	public String hash(String code) {
		String normalised = code.toUpperCase(java.util.Locale.ROOT).replaceAll("[\\s-]", "");
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(normalised.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available", exception);
		}
	}

}
