package jobtracker.core.notes;

import java.util.UUID;

/** Comandi del modulo: record JSON-serializzabili (finiscono nelle proposte). */
public final class Commands {

	private Commands() {
	}

	public record CreateNote(UUID projectId, String text) {
	}

	public record EditNote(UUID projectId, UUID noteId, long version, String text) {
	}

	public record DeleteNote(UUID projectId, UUID noteId, long version) {
	}
}
