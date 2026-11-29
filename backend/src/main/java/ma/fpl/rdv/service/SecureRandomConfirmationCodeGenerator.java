package ma.fpl.rdv.service;

import java.math.BigInteger;
import java.security.SecureRandom;

import org.springframework.stereotype.Component;

/**
 * Generates a readable confirmation code from 128 bits of {@link SecureRandom}
 * entropy, encoded with the Crockford Base32 alphabet and split into groups.
 */
@Component
public final class SecureRandomConfirmationCodeGenerator implements ConfirmationCodeGenerator {

	private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
	private static final int BYTE_COUNT = 16;
	private static final int CODE_LENGTH = 26;

	private final SecureRandom random = new SecureRandom();

	@Override
	public String generate() {
		byte[] entropy = new byte[BYTE_COUNT];
		random.nextBytes(entropy);
		BigInteger value = new BigInteger(1, entropy);
		StringBuilder encoded = new StringBuilder(CODE_LENGTH);
		for (int position = CODE_LENGTH - 1; position >= 0; position--) {
			int index = value.shiftRight(position * 5).and(BigInteger.valueOf(31)).intValue();
			encoded.append(ALPHABET.charAt(index));
		}
		return group(encoded.toString());
	}

	private String group(String code) {
		return code.substring(0, 6) + "-" + code.substring(6, 11) + "-" + code.substring(11, 16)
				+ "-" + code.substring(16, 21) + "-" + code.substring(21);
	}

}
