package jobtracker.core.identity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "actor")
class Actor {

	@Id
	private UUID id;
	@Enumerated(EnumType.STRING)
	private ActorKind kind;
	private String name;
	@Column(name = "password_hash")
	private String passwordHash;
	@Column(name = "created_at")
	private Instant createdAt;

	protected Actor() {
	}

	Actor(ActorKind kind, String name, String passwordHash, Instant createdAt) {
		this.id = UUID.randomUUID();
		this.kind = kind;
		this.name = name;
		this.passwordHash = passwordHash;
		this.createdAt = createdAt;
	}

	UUID getId() {
		return id;
	}

	ActorKind getKind() {
		return kind;
	}

	String getName() {
		return name;
	}

	String getPasswordHash() {
		return passwordHash;
	}

	void update(String name, String passwordHash) {
		this.name = name;
		this.passwordHash = passwordHash;
	}
}
