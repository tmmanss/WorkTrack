package kz.worktrack.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SecretKeyTests {

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "0123456789012345678901234567890", "change_me_to_a_long_random_string" })
	void weakSecretIsRefused(String secret) {
		assertThatIllegalStateException().isThrownBy(() -> SecurityConfig.secretKey(secret))
			.withMessageContaining("JWT_SECRET");
	}

	@Test
	void secretOf32BytesIsAccepted() {
		assertThat(SecurityConfig.secretKey("01234567890123456789012345678901").getEncoded()).hasSize(32);
	}

}
