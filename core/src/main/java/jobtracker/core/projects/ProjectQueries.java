package jobtracker.core.projects;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.projects.Views.ObjectiveView;
import jobtracker.core.projects.Views.ProjectView;

/** Letture (le scritture passano da ActionGate). */
@Service
class ProjectQueries {

	private final ProjectRepository projects;
	private final ObjectiveRepository objectives;
	private final Views views;

	ProjectQueries(ProjectRepository projects, ObjectiveRepository objectives, Views views) {
		this.projects = projects;
		this.objectives = objectives;
		this.views = views;
	}

	@Transactional(readOnly = true)
	ProjectView project(UUID id) {
		return views.project(ProjectHandlers.load(projects, id));
	}

	/** Da fare prima, poi fatti; per priorita', poi per data di creazione. */
	@Transactional(readOnly = true)
	List<ObjectiveView> objectives(UUID projectId) {
		ProjectHandlers.load(projects, projectId);
		return views.objectives(objectives.findByProjectId(projectId).stream()
				.sorted(Comparator.comparing(Objective::isDone).thenComparing(Objective::getPriority)
						.thenComparing(Objective::getCreatedAt))
				.toList());
	}
}
