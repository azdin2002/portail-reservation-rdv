package ma.fpl.rdv.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;

final class ConfirmationCodeHasherTest {

	private final ConfirmationCodeHasher hasher = new ConfirmationCodeHasher();

	@Test
	void shouldNormaliseCaseDashesAndWhitespaceBeforeHashing() {
		String code = "ABCDEF-GHJKL-MNPQR-STVWX-YZ012";
		String expected = hasher.hash(code);

		assertThat(hasher.hash(code.toLowerCase(Locale.ROOT))).isEqualTo(expected);
		assertThat(hasher.hash(code.replace("-", ""))).isEqualTo(expected);
		assertThat(hasher.hash("  " + code.replace("-", " ") + "  ")).isEqualTo(expected);
		assertThat(hasher.hash(code.replace("-", "").toLowerCase(Locale.ROOT))).isEqualTo(expected);
	}

	@Test
	void shouldReturn64LowercaseHexCharacters() {
		assertThat(hasher.hash("ABCDEF-GHJKL-MNPQR-STVWX-YZ012"))
				.matches("[0-9a-f]{64}");
	}

	@Test
	void shouldReturnDifferentHashesForDifferentCodes() {
		assertThat(hasher.hash("ABCDEF-GHJKL-MNPQR-STVWX-YZ012"))
				.isNotEqualTo(hasher.hash("ABCDEF-GHJKL-MNPQR-STVWX-YZ013"));
	}
}
