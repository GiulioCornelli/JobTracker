package jobtracker.core.governance;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.common.NotFoundException;
import jobtracker.core.identity.ActorDirectory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
class HistoryService {

	/** actor / approvedBy: {id, name, kind}; actorId duplica actor.id per comodita'. */
	record HistoryView(UUID id, UUID actorId, ActorDirectory.Info actor, ActorDirectory.Info approvedBy, Action action,
			String targetType, UUID targetId, JsonNode before, JsonNode after, Instant createdAt) {
	}

	private final HistoryRepository history;
	private final ActorDirectory actors;
	private final JsonMapper json;

	HistoryService(HistoryRepository history, ActorDirectory actors, JsonMapper json) {
		this.history = history;
		this.actors = actors;
		this.json = json;
	}

	@Transactional(readOnly = true)
	List<HistoryView> list(UUID projectId, int limit) {
		List<HistoryEntry> rows = history.findByProjectIdOrderByCreatedAtDescIdDesc(projectId,
				Limit.of(Math.clamp(limit, 1, 200)));
		// ogni progetto esistente ha almeno la riga di creazione: nessuna riga = progetto inesistente
		if (rows.isEmpty() && !history.existsByProjectId(projectId)) {
			throw new NotFoundException("Progetto non trovato");
		}
		var infos = actors.infos(rows.stream().flatMap(r -> Stream.of(r.getActorId(), r.getApprovedBy()))
				.filter(Objects::nonNull).distinct().toList());
		return rows.stream().map(r -> new HistoryView(r.getId(), r.getActorId(), infos.get(r.getActorId()),
				r.getApprovedBy() == null ? null : infos.get(r.getApprovedBy()), r.getAction(), r.getTargetType(),
				r.getTargetId(), parse(r.getBefore()), parse(r.getAfter()), r.getCreatedAt())).toList();
	}

	private JsonNode parse(String s) {
		return s == null ? null : json.readTree(s);
	}
}
