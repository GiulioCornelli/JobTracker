package jobtracker.core.projects;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import jobtracker.core.identity.ActorDirectory;
import jobtracker.core.identity.ActorDirectory.Info;

/** Viste JSON di progetti e obiettivi (anche before/after dello storico). Autori come {id, name, kind}. */
@Component
class Views {

	record ProjectView(UUID id, String name, String description, ProjectStatus status, Priority priority, LocalDate dueDate,
			Info owner, Info createdBy, Instant createdAt, long version) {
	}

	record ObjectiveView(UUID id, UUID projectId, String title, String description, Priority priority, boolean done,
			LocalDate dueDate, Info author, Instant createdAt, long version) {
	}

	private final ActorDirectory actors;

	Views(ActorDirectory actors) {
		this.actors = actors;
	}

	ProjectView project(Project p) {
		var a = actors.infos(List.of(p.getOwnerId(), p.getCreatedBy()));
		return new ProjectView(p.getId(), p.getName(), p.getDescription(), p.getStatus(), p.getPriority(), p.getDueDate(),
				a.get(p.getOwnerId()), a.get(p.getCreatedBy()), p.getCreatedAt(), p.getVersion());
	}

	ObjectiveView objective(Objective o) {
		return objectives(List.of(o)).get(0);
	}

	List<ObjectiveView> objectives(Collection<Objective> list) {
		var a = actors.infos(list.stream().map(Objective::getAuthorId).distinct().toList());
		return list.stream().map(o -> new ObjectiveView(o.getId(), o.getProjectId(), o.getTitle(), o.getDescription(),
				o.getPriority(), o.isDone(), o.getDueDate(), a.get(o.getAuthorId()), o.getCreatedAt(), o.getVersion())).toList();
	}
}
