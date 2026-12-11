package jobtracker.core.identity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ai_token")
class AiToken {

	@Id
	private UUID jti;
	@Column(name = "actor_id")
	private UUID actorId;
	@Column(name = "expires_at")
	private Instant expiresAt;
	@Column(name = "revoked_at")
	private Instant revokedAt;

	protected AiToken() {
	}

	AiToken(UUID jti, UUID actorId, Instant expiresAt) {
		this.jti = jti;
		this.actorId = actorId;
		this.expiresAt = expiresAt;
	}

	UUID getJti() {
		return jti;
	}

	UUID getActorId() {
		return actorId;
	}

	Instant getExpiresAt() {
		return expiresAt;
	}

	Instant getRevokedAt() {
		return revokedAt;
	}
}
