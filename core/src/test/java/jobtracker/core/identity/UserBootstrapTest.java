package jobtracker.core.identity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

class UserBootstrapTest {

	private UserBootstrap bootstrap(String password) {
		return new UserBootstrap(new UserProperties("giulio", password), mock(IdentityService.class));
	}

	@Test
	void password_over72Bytes_isRejected_countingUtf8Bytes() {
		assertThatCode(() -> bootstrap("a".repeat(72)).run(null)).doesNotThrowAnyException();
		assertThatThrownBy(() -> bootstrap("a".repeat(73)).run(null)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("72 byte");
		// 40 caratteri ma 80 byte
		assertThatThrownBy(() -> bootstrap("è".repeat(40)).run(null)).hasMessageContaining("72 byte");
	}
}
