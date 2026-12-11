package jobtracker.core.identity;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Firma i JWT (RS256). Non scrive nel DB: la registrazione del jti dei token AI la fa IdentityService. */
@Service
class TokenService {

	record Issued(UUID jti, String token, Instant expiresAt) {
	}

	private final JwtEncoder encoder;
	private final JwtProperties props;
	private final Clock clock;

	TokenService(JwtEncoder encoder, JwtProperties props, Clock clock) {
		this.encoder = encoder;
		this.props = props;
		this.clock = clock;
	}

	Issued issue(UUID actorId, ActorKind kind) {
		Instant now = clock.instant();
		Instant exp = now.plus(kind == ActorKind.USER ? props.userTtl() : props.aiTtl());
		UUID jti = UUID.randomUUID();
		JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).subject(actorId.toString())
				.claim("kind", kind.name()).id(jti.toString()).issuedAt(now).expiresAt(exp).build();
		String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
				.getTokenValue();
		return new Issued(jti, token, exp);
	}
}
