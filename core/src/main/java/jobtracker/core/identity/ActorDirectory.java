package jobtracker.core.identity;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.common.NotFoundException;

/** API pubblica di sola lettura di identity per gli altri moduli: nomi degli attori e id dell'utente. */
@Service
public class ActorDirectory {

	/** Rappresentazione JSON dell'autore usata ovunque: {id, name, kind}. */
	public record Info(UUID id, String name, ActorKind kind) {
	}

	private final ActorRepository actors;

	ActorDirectory(ActorRepository actors) {
		this.actors = actors;
	}

	@Transactional(readOnly = true)
	public Map<UUID, Info> infos(Collection<UUID> ids) {
		return actors.findAllById(ids).stream().map(a -> new Info(a.getId(), a.getName(), a.getKind()))
				.collect(Collectors.toMap(Info::id, Function.identity()));
	}

	@Transactional(readOnly = true)
	public Info info(UUID id) {
		Info i = infos(java.util.List.of(id)).get(id);
		if (i == null) {
			throw new NotFoundException("Attore non trovato");
		}
		return i;
	}

	/** L'unico attore USER: proprietario dei progetti, anche di quelli creati da un'AI. */
	@Transactional(readOnly = true)
	public UUID userId() {
		return actors.findFirstByKind(ActorKind.USER).orElseThrow(() -> new IllegalStateException("Utente assente"))
				.getId();
	}
}
