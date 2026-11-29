package ma.fpl.rdv.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

final class SecureRandomConfirmationCodeGeneratorTest {

	private static final String CROCKFORD_ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

	private final SecureRandomConfirmationCodeGenerator generator = new SecureRandomConfirmationCodeGenerator();

	@Test
	void shouldGenerateCodesInSixFiveFiveFiveFiveGroups() {
		String code = generator.generate();

		assertThat(code).matches("[0-9A-Z]{6}-[0-9A-Z]{5}-[0-9A-Z]{5}-[0-9A-Z]{5}-[0-9A-Z]{5}");
		assertThat(code.split("-", -1)).hasSize(5);
		assertThat(code.replace("-", "")).hasSize(26);
		assertThat(code).hasSize(30);
	}

	@Test
	void shouldOnlyUseTheCrockfordAlphabet() {
		String data = generator.generate().replace("-", "");

		assertThat(data.chars().allMatch(character -> CROCKFORD_ALPHABET.indexOf(character) >= 0)).isTrue();
		assertThat(data).doesNotContain("I", "L", "O", "U");
	}

	@Test
	void shouldGenerateOneThousandDistinctCodes() {
		Set<String> codes = IntStream.range(0, 1000)
				.mapToObj(index -> generator.generate())
				.collect(Collectors.toSet());

		assertThat(codes).hasSize(1000);
	}
}
