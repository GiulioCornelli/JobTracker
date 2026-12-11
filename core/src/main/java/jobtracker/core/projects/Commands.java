package jobtracker.core.projects;

import java.util.UUID;

/** Comandi del modulo: record JSON-serializzabili (finiscono nelle proposte). Campi null = invariati. */
public final class Commands {

	private Commands() {
	}

	public record CreateProject(String name, String description, ProjectStatus status, Priority priority) {
	}

	public record EditProject(UUID projectId, long version, String name, String description, ProjectStatus status,
			Priority priority) {
	}

	public record DeleteProject(UUID projectId, long version) {
	}

	public record CreateObjective(UUID projectId, String title, String description, Priority priority) {
	}

	public record EditObjective(UUID projectId, UUID objectiveId, long version, String title, String description,
			Priority priority) {
	}

	public record ToggleObjective(UUID projectId, UUID objectiveId, long version, boolean done) {
	}

	public record DeleteObjective(UUID projectId, UUID objectiveId, long version) {
	}
}
