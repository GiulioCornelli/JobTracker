package jobtracker.core.identity;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.common.ConflictException;
import jobtracker.core.common.NotFoundException;

@Service
class IdentityService {

	record ActorView(UUID id, String name, ActorKind kind) {
	}

	record AiClientView(UUID id, String name, Instant tokenExpiresAt, boolean revoked) {
	}

	record AiClientToken(UUID id, String name, String token, Instant expiresAt) {
	}

	private final ActorRepository actors;
	private final AiTokenRepository tokens;
	private final TokenService tokenService;
	private final PasswordEncoder encoder;
	private final Clock clock;
	// hash fittizio: anche con utente inesistente si esegue un confronto bcrypt (tempi simili)
	private final String dummyHash;

	IdentityService(ActorRepository actors, AiTokenRepository tokens, TokenService tokenService,
			PasswordEncoder encoder, Clock clock) {
		this.actors = actors;
		this.tokens = tokens;
		this.tokenService = tokenService;
		this.encoder = encoder;
		this.clock = clock;
		this.dummyHash = encoder.encode("password-fittizia");
	}

	/** Token dell'utente se le credenziali sono giuste; vuoto altrimenti (senza distinguere il motivo). */
	@Transactional(readOnly = true)
	Optional<TokenService.Issued> login(String username, String password) {
		Optional<Actor> user = actors.findByName(username)
				.filter(a -> a.getKind() == ActorKind.USER && a.getPasswordHash() != null);
		boolean ok = encoder.matches(password, user.map(Actor::getPasswordHash).orElse(dummyHash));
		return ok ? user.map(a -> tokenService.issue(a.getId(), ActorKind.USER)) : Optional.empty();
	}

	@Transactional(readOnly = true)
	Optional<ActorView> actor(UUID id) {
		return actors.findById(id).map(IdentityService::view);
	}

	@Transactional(readOnly = true)
	List<ActorView> allActors() {
		return actors.findAllByOrderByNameAsc().stream().map(IdentityService::view).toList();
	}

	@Transactional
	AiClientToken createAiClient(String name) {
		if (actors.findByName(name).isPresent()) {
			throw new ConflictException("Esiste gia' un attore con questo nome");
		}
		Actor a = actors.save(new Actor(ActorKind.AI, name, null, clock.instant()));
		return issueAiToken(a);
	}

	@Transactional(readOnly = true)
	List<AiClientView> aiClients() {
		return actors.findAllByKindOrderByNameAsc(ActorKind.AI).stream().map(a -> tokens
				.findFirstByActorIdOrderByExpiresAtDesc(a.getId())
				.map(t -> new AiClientView(a.getId(), a.getName(), t.getExpiresAt(), t.getRevokedAt() != null))
				.orElse(new AiClientView(a.getId(), a.getName(), null, true))).toList();
	}

	/** Nuovo token: i precedenti vengono revocati. */
	@Transactional
	AiClientToken rotate(UUID actorId) {
		Actor a = aiActor(actorId);
		tokens.revokeAll(a.getId(), clock.instant());
		return issueAiToken(a);
	}

	@Transactional
	void revoke(UUID actorId) {
		tokens.revokeAll(aiActor(actorId).getId(), clock.instant());
	}

	/** Crea l'utente se manca, altrimenti ne aggiorna nome e hash (cosi' il .env serve a cambiare la password). */
	@Transactional
	void upsertUser(String name, String password) {
		Optional<Actor> existing = actors.findFirstByKind(ActorKind.USER);
		if (existing.isEmpty()) {
			actors.save(new Actor(ActorKind.USER, name, encoder.encode(password), clock.instant()));
			return;
		}
		Actor u = existing.get();
		boolean samePassword = u.getPasswordHash() != null && encoder.matches(password, u.getPasswordHash());
		if (!u.getName().equals(name) || !samePassword) {
			u.update(name, samePassword ? u.getPasswordHash() : encoder.encode(password));
		}
	}

	private Actor aiActor(UUID id) {
		return actors.findByIdAndKind(id, ActorKind.AI).orElseThrow(() -> new NotFoundException("Client AI non trovato"));
	}

	private AiClientToken issueAiToken(Actor a) {
		TokenService.Issued t = tokenService.issue(a.getId(), ActorKind.AI);
		tokens.save(new AiToken(t.jti(), a.getId(), t.expiresAt()));
		return new AiClientToken(a.getId(), a.getName(), t.token(), t.expiresAt());
	}

	private static ActorView view(Actor a) {
		return new ActorView(a.getId(), a.getName(), a.getKind());
	}
}
