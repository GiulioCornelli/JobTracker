package jobtracker.core.notes;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import jobtracker.core.identity.ActorDirectory;
import jobtracker.core.identity.ActorDirectory.Info;

@Component
class NoteViews {

	record NoteView(UUID id, UUID projectId, String text, Info author, Instant createdAt, long version) {
	}

	private final ActorDirectory actors;

	NoteViews(ActorDirectory actors) {
		this.actors = actors;
	}

	NoteView note(Note n) {
		return notes(List.of(n)).get(0);
	}

	List<NoteView> notes(Collection<Note> list) {
		var a = actors.infos(list.stream().map(Note::getAuthorId).distinct().toList());
		return list.stream().map(n -> new NoteView(n.getId(), n.getProjectId(), n.getText(), a.get(n.getAuthorId()),
				n.getCreatedAt(), n.getVersion())).toList();
	}
}
