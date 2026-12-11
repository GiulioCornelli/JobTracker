package jobtracker.core.identity;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Credenziali dell'utente (JOBTRACKER_USER_NAME / JOBTRACKER_USER_PASSWORD). Validate da UserBootstrap. */
@ConfigurationProperties("jobtracker.user")
record UserProperties(String name, String password) {
}
