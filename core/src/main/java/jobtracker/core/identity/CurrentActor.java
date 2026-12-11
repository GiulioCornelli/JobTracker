package jobtracker.core.identity;

import java.util.UUID;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** L'attore autenticato della richiesta corrente, letto dal JWT gia' verificato. */
public final class CurrentActor {

	private CurrentActor() {
	}

	public static ActorRef get() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
			throw new AuthenticationCredentialsNotFoundException("Nessun attore autenticato");
		}
		return new ActorRef(UUID.fromString(jwt.getSubject()), ActorKind.valueOf(jwt.getClaimAsString("kind")));
	}
}
