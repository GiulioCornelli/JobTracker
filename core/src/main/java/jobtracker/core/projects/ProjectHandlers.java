package jobtracker.core.projects;

import java.time.Clock;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import jobtracker.core.common.ConflictException;
import jobtracker.core.common.NotFoundException;
import jobtracker.core.governance.Action;
import jobtracker.core.governance.ActionHandler;
import jobtracker.core.governance.Outcome;
import jobtracker.core.governance.Target;
import jobtracker.core.identity.ActorDirectory;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;
import jobtracker.core.projects.Commands.CreateProject;
import jobtracker.core.projects.Commands.DeleteProject;
import jobtracker.core.projects.Commands.EditProject;

/** Handler dei comandi sui progetti. Girano nella transazione del gate. */
final class ProjectHandlers {

	static final String TYPE = "PROJECT";

	private ProjectHandlers() {
	}

	static Project load(ProjectRepository projects, UUID id) {
		return projects.findById(id).orElseThrow(() -> new NotFoundException("Progetto non trovato"));
	}

	static void checkVersion(long current, long expected) {
		if (current != expected) {
			throw new ConflictException("Versione superata: ricarica l'elemento");
		}
	}

	@Component
	static class Create implements ActionHandler<CreateProject> {
		private final ProjectRepository projects;
		private final ActorDirectory actors;
		private final Views views;
		private final Clock clock;

		Create(ProjectRepository projects, ActorDirectory actors, Views views, Clock clock) {
			this.projects = projects;
			this.actors = actors;
			this.views = views;
			this.clock = clock;
		}

		public Class<CreateProject> commandType() { return CreateProject.class; }

		public Action classify(CreateProject c, ActorRef actor) { return Action.PROJECT_CREATE; }

		public Target target(CreateProject c) { return new Target(null, TYPE, null, null); }

		public Object currentState(CreateProject c) { return null; }

		public Outcome execute(CreateProject c, ActorRef actor) {
			// il proprietario e' sempre l'utente, anche se crea l'AI
			UUID owner = actor.kind() == ActorKind.USER ? actor.id() : actors.userId();
			Project p = projects.saveAndFlush(new Project(c.name(), c.description(), c.status(), c.priority(), c.dueDate(), owner,
					actor.id(), clock.instant()));
			var view = views.project(p);
			return new Outcome(p.getId(), TYPE, p.getId(), null, view, view);
		}
	}

	@Component
	static class Edit implements ActionHandler<EditProject> {
		private final ProjectRepository projects;
		private final Views views;

		Edit(ProjectRepository projects, Views views) {
			this.projects = projects;
			this.views = views;
		}

		public Class<EditProject> commandType() { return EditProject.class; }

		public Action classify(EditProject c, ActorRef actor) { return Action.PROJECT_EDIT; }

		public Target target(EditProject c) { return new Target(c.projectId(), TYPE, c.projectId(), c.version()); }

		public Object currentState(EditProject c) { return views.project(load(projects, c.projectId())); }

		public Outcome execute(EditProject c, ActorRef actor) {
			Project p = load(projects, c.projectId());
			checkVersion(p.getVersion(), c.version());
			var before = views.project(p);
			p.update(c.name(), c.description(), c.status(), c.priority(), c.dueDate());
			projects.saveAndFlush(p); // incrementa la version prima di costruire la vista
			var after = views.project(p);
			return new Outcome(p.getId(), TYPE, p.getId(), before, after, after);
		}
	}

	@Component
	static class Delete implements ActionHandler<DeleteProject> {
		private final ProjectRepository projects;
		private final Views views;
		private final ApplicationEventPublisher events;

		Delete(ProjectRepository projects, Views views, ApplicationEventPublisher events) {
			this.projects = projects;
			this.views = views;
			this.events = events;
		}

		public Class<DeleteProject> commandType() { return DeleteProject.class; }

		public Action classify(DeleteProject c, ActorRef actor) { return Action.PROJECT_DELETE; }

		public Target target(DeleteProject c) { return new Target(c.projectId(), TYPE, c.projectId(), c.version()); }

		public Object currentState(DeleteProject c) { return views.project(load(projects, c.projectId())); }

		/** Gli obiettivi cadono con la FK in cascata; lo storico lo cancella il gate nella stessa transazione. */
		public Outcome execute(DeleteProject c, ActorRef actor) {
			Project p = load(projects, c.projectId());
			checkVersion(p.getVersion(), c.version());
			var before = views.project(p);
			events.publishEvent(new ProjectDeleted(p.getId())); // prima delle righe: i listener leggono ancora i dati
			projects.delete(p);
			projects.flush();
			return new Outcome(p.getId(), TYPE, p.getId(), before, null, null);
		}
	}
}
