package jobtracker.core.projects;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Component;

import jobtracker.core.common.NotFoundException;
import jobtracker.core.governance.Action;
import jobtracker.core.governance.ActionHandler;
import jobtracker.core.governance.Outcome;
import jobtracker.core.governance.Target;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;
import jobtracker.core.projects.Commands.CreateObjective;
import jobtracker.core.projects.Commands.DeleteObjective;
import jobtracker.core.projects.Commands.EditObjective;
import jobtracker.core.projects.Commands.ToggleObjective;

/** Handler dei comandi sugli obiettivi. Un obiettivo di un altro progetto e' come inesistente (404). */
final class ObjectiveHandlers {

	static final String TYPE = "OBJECTIVE";

	private ObjectiveHandlers() {
	}

	static Objective load(ObjectiveRepository objectives, UUID projectId, UUID id) {
		return objectives.findByIdAndProjectId(id, projectId)
				.orElseThrow(() -> new NotFoundException("Obiettivo non trovato"));
	}

	/** Base comune: modifica, toggle e cancellazione differiscono solo per azione e mutazione. */
	abstract static class Mutating<C> implements ActionHandler<C> {
		final ObjectiveRepository objectives;
		final Views views;

		Mutating(ObjectiveRepository objectives, Views views) {
			this.objectives = objectives;
			this.views = views;
		}

		abstract UUID projectId(C c);
		abstract UUID objectiveId(C c);
		abstract long version(C c);
		abstract void apply(C c, Objective o);
		boolean deletes() { return false; }

		public Target target(C c) { return new Target(projectId(c), TYPE, objectiveId(c), version(c)); }

		public Object currentState(C c) { return views.objective(load(objectives, projectId(c), objectiveId(c))); }

		public Outcome execute(C c, ActorRef actor) {
			Objective o = load(objectives, projectId(c), objectiveId(c));
			ProjectHandlers.checkVersion(o.getVersion(), version(c));
			var before = views.objective(o);
			if (deletes()) {
				objectives.delete(o);
				objectives.flush();
				return new Outcome(o.getProjectId(), TYPE, o.getId(), before, null, null);
			}
			apply(c, o);
			objectives.saveAndFlush(o);
			var after = views.objective(o);
			return new Outcome(o.getProjectId(), TYPE, o.getId(), before, after, after);
		}
	}

	@Component
	static class Create implements ActionHandler<CreateObjective> {
		private final ObjectiveRepository objectives;
		private final ProjectRepository projects;
		private final Views views;
		private final Clock clock;

		Create(ObjectiveRepository objectives, ProjectRepository projects, Views views, Clock clock) {
			this.objectives = objectives;
			this.projects = projects;
			this.views = views;
			this.clock = clock;
		}

		public Class<CreateObjective> commandType() { return CreateObjective.class; }

		public Action classify(CreateObjective c, ActorRef actor) { return Action.OBJECTIVE_CREATE; }

		public Target target(CreateObjective c) { return new Target(c.projectId(), TYPE, null, null); }

		// il controllo sta qui (prima che il gate decida) perche' una proposta su un progetto inesistente non e' approvabile
		public Object currentState(CreateObjective c) { ProjectHandlers.load(projects, c.projectId()); return null; }

		public Outcome execute(CreateObjective c, ActorRef actor) {
			ProjectHandlers.load(projects, c.projectId());
			Objective o = objectives.saveAndFlush(
					new Objective(c.projectId(), c.title(), c.description(), c.priority(), c.dueDate(), actor.id(), clock.instant()));
			var view = views.objective(o);
			return new Outcome(o.getProjectId(), TYPE, o.getId(), null, view, view);
		}
	}

	@Component
	static class Edit extends Mutating<EditObjective> {
		Edit(ObjectiveRepository objectives, Views views) { super(objectives, views); }

		public Class<EditObjective> commandType() { return EditObjective.class; }

		/** Propria = l'autore e' l'AI che agisce; qualunque altra (utente compreso) e' "altrui". */
		public Action classify(EditObjective c, ActorRef actor) {
			Objective o = load(objectives, c.projectId(), c.objectiveId());
			boolean own = actor.kind() == ActorKind.AI && o.getAuthorId().equals(actor.id());
			return own ? Action.OBJECTIVE_EDIT_OWN : Action.OBJECTIVE_EDIT_OTHERS;
		}

		UUID projectId(EditObjective c) { return c.projectId(); }
		UUID objectiveId(EditObjective c) { return c.objectiveId(); }
		long version(EditObjective c) { return c.version(); }
		void apply(EditObjective c, Objective o) { o.update(c.title(), c.description(), c.priority(), c.dueDate()); }
	}

	@Component
	static class Toggle extends Mutating<ToggleObjective> {
		Toggle(ObjectiveRepository objectives, Views views) { super(objectives, views); }

		public Class<ToggleObjective> commandType() { return ToggleObjective.class; }
		public Action classify(ToggleObjective c, ActorRef actor) { return Action.OBJECTIVE_TOGGLE; }
		UUID projectId(ToggleObjective c) { return c.projectId(); }
		UUID objectiveId(ToggleObjective c) { return c.objectiveId(); }
		long version(ToggleObjective c) { return c.version(); }
		void apply(ToggleObjective c, Objective o) { o.setDone(c.done()); }
	}

	@Component
	static class Delete extends Mutating<DeleteObjective> {
		Delete(ObjectiveRepository objectives, Views views) { super(objectives, views); }

		public Class<DeleteObjective> commandType() { return DeleteObjective.class; }
		public Action classify(DeleteObjective c, ActorRef actor) { return Action.OBJECTIVE_DELETE; }
		UUID projectId(DeleteObjective c) { return c.projectId(); }
		UUID objectiveId(DeleteObjective c) { return c.objectiveId(); }
		long version(DeleteObjective c) { return c.version(); }
		void apply(DeleteObjective c, Objective o) { }
		@Override boolean deletes() { return true; }
	}
}
