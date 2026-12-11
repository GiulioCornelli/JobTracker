package jobtracker.core.identity;

import java.time.Clock;
import java.util.UUID;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Controlli oltre firma, scadenza ed emittente: claim `sub` (UUID) e `kind` ben formati; per i token AI il jti
 * deve esistere, non essere revocato ne' scaduto e appartenere all'attore del `sub`.
 */
@Component
class AiTokenValidator implements OAuth2TokenValidator<Jwt> {

	private static final OAuth2TokenValidatorResult INVALID = OAuth2TokenValidatorResult
			.failure(new OAuth2Error("invalid_token", "Token non valido", null));

	private final AiTokenRepository tokens;
	private final Clock clock;

	AiTokenValidator(AiTokenRepository tokens, Clock clock) {
		this.tokens = tokens;
		this.clock = clock;
	}

	@Override
	public OAuth2TokenValidatorResult validate(Jwt jwt) {
		UUID actorId;
		ActorKind kind;
		try {
			actorId = UUID.fromString(jwt.getSubject());
			kind = ActorKind.valueOf(jwt.getClaimAsString("kind"));
		} catch (RuntimeException e) {
			return INVALID;
		}
		if (kind == ActorKind.USER) {
			return OAuth2TokenValidatorResult.success();
		}
		try {
			boolean ok = tokens.findById(UUID.fromString(jwt.getId()))
					.filter(t -> t.getActorId().equals(actorId) && t.getRevokedAt() == null
							&& t.getExpiresAt().isAfter(clock.instant()))
					.isPresent();
			return ok ? OAuth2TokenValidatorResult.success() : INVALID;
		} catch (RuntimeException e) { // jti assente o non UUID
			return INVALID;
		}
	}
}
