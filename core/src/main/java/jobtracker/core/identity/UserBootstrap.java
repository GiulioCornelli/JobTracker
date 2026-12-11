package jobtracker.core.identity;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class UserBootstrap implements ApplicationRunner {

	static final int MIN_PASSWORD_LENGTH = 12;

	private final UserProperties props;
	private final IdentityService identity;

	UserBootstrap(UserProperties props, IdentityService identity) {
		this.props = props;
		this.identity = identity;
	}

	@Override
	public void run(ApplicationArguments args) {
		// i messaggi non riportano mai la password
		if (props.name() == null || props.name().isBlank()) {
			throw new IllegalStateException("JOBTRACKER_USER_NAME mancante");
		}
		if (props.password() == null || props.password().length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalStateException(
					"JOBTRACKER_USER_PASSWORD mancante o piu' corta di " + MIN_PASSWORD_LENGTH + " caratteri");
		}
		identity.upsertUser(props.name().trim(), props.password());
	}
}
