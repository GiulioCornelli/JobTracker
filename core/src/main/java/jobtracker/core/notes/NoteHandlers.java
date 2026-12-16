package jobtracker.core.notes;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Component;

import jobtracker.core.common.ConflictException;
import jobtracker.core.common.NotFoundException;
import jobtracker.core.governance.Action;
import jobtracker.core.governance.ActionHandler;
import jobtracker.core.governance.Outcome;
import jobtracker.core.governance.Target;
import jobtracker.core.identity.ActorRef;
import jobtracker.core.notes.Commands.CreateNote;
import jobtracker.core.notes.Commands.DeleteNote;
import jobtracker.core.notes.Commands.EditNote;
import jobtracker.core.notes.Commands.MoveNote;
import jobtracker.core.projects.ProjectCatalog;

/** Handler dei comandi sulle note. Una nota di un altro progetto e' come inesistente (404). */
final class NoteHandlers {

	static final String TYPE = "NOTE";

	private NoteHandlers() {
	}

	/** projectId null = nota generale (Spring Data lo traduce in IS NULL). */
	static Note load(NoteRepository notes, UUID projectId, UUID id) {
		return notes.findByIdAndProjectId(id, projectId).orElseThrow(() -> new NotFoundException("Nota non trovata"));
	}

	static void requireProject(ProjectCatalog projects, UUID projectId) {
		if (projectId != null) {
			projects.requireExists(projectId);
		}
	}

	@Component
	static class Create implements ActionHandler<CreateNote> {
		private final NoteRepository notes;
		private final ProjectCatalog projects;
		private final NoteViews views;
		private final Clock clock;

		Create(NoteRepository notes, ProjectCatalog projects, NoteViews views, Clock clock) {
			this.notes = notes;
			this.projects = projects;
			this.views = views;
			this.clock = clock;
		}

		public Class<CreateNote> commandType() { return CreateNote.class; }

		public Action classify(CreateNote c, ActorRef actor) { return Action.NOTE_CREATE; }

		public Target target(CreateNote c) { return new Target(c.projectId(), TYPE, null, null); }

		// il controllo sta qui (prima che il gate decida) perche' una proposta su un progetto inesistente non e' approvabile
		public Object currentState(CreateNote c) { requireProject(projects, c.projectId()); return null; }

		public Outcome execute(CreateNote c, ActorRef actor) {
			requireProject(projects, c.projectId());
			Note n = notes.saveAndFlush(new Note(c.projectId(), c.text(), actor.id(), clock.instant()));
			var view = views.note(n);
			return new Outcome(n.getProjectId(), TYPE, n.getId(), null, view, view);
		}
	}

	@Component
	static class Edit implements ActionHandler<EditNote> {
		private final NoteRepository notes;
		private final NoteViews views;

		Edit(NoteRepository notes, NoteViews views) {
			this.notes = notes;
			this.views = views;
		}

		public Class<EditNote> commandType() { return EditNote.class; }

		public Action classify(EditNote c, ActorRef actor) { return Action.NOTE_EDIT; }

		public Target target(EditNote c) { return new Target(c.projectId(), TYPE, c.noteId(), c.version()); }

		public Object currentState(EditNote c) { return views.note(load(notes, c.projectId(), c.noteId())); }

		public Outcome execute(EditNote c, ActorRef actor) {
			Note n = load(notes, c.projectId(), c.noteId());
			if (n.getVersion() != c.version()) {
				throw new ConflictException("Versione superata: ricarica l'elemento");
			}
			var before = views.note(n);
			n.setText(c.text());
			notes.saveAndFlush(n); // incrementa la version prima di costruire la vista
			var after = views.note(n);
			return new Outcome(n.getProjectId(), TYPE, n.getId(), before, after, after);
		}
	}

	@Component
	static class Delete implements ActionHandler<DeleteNote> {
		private final NoteRepository notes;
		private final NoteViews views;

		Delete(NoteRepository notes, NoteViews views) {
			this.notes = notes;
			this.views = views;
		}

		public Class<DeleteNote> commandType() { return DeleteNote.class; }

		public Action classify(DeleteNote c, ActorRef actor) { return Action.NOTE_DELETE; }

		public Target target(DeleteNote c) { return new Target(c.projectId(), TYPE, c.noteId(), c.version()); }

		public Object currentState(DeleteNote c) { return views.note(load(notes, c.projectId(), c.noteId())); }

		public Outcome execute(DeleteNote c, ActorRef actor) {
			Note n = load(notes, c.projectId(), c.noteId());
			if (n.getVersion() != c.version()) {
				throw new ConflictException("Versione superata: ricarica l'elemento");
			}
			var before = views.note(n);
			notes.delete(n);
			notes.flush();
			return new Outcome(n.getProjectId(), TYPE, n.getId(), before, null, null);
		}
	}

	@Component
	static class Move implements ActionHandler<MoveNote> {
		private final NoteRepository notes;
		private final ProjectCatalog projects;
		private final NoteViews views;

		Move(NoteRepository notes, ProjectCatalog projects, NoteViews views) {
			this.notes = notes;
			this.projects = projects;
			this.views = views;
		}

		public Class<MoveNote> commandType() { return MoveNote.class; }

		public Action classify(MoveNote c, ActorRef actor) { return Action.NOTE_EDIT; }

		public Target target(MoveNote c) { return new Target(null, TYPE, c.noteId(), c.version()); }

		public Object currentState(MoveNote c) {
			projects.requireExists(c.toProjectId());
			return views.note(load(notes, null, c.noteId()));
		}

		public Outcome execute(MoveNote c, ActorRef actor) {
			projects.requireExists(c.toProjectId());
			Note n = load(notes, null, c.noteId());
			if (n.getVersion() != c.version()) {
				throw new ConflictException("Versione superata: ricarica l'elemento");
			}
			var before = views.note(n);
			n.setProjectId(c.toProjectId());
			notes.saveAndFlush(n);
			var after = views.note(n);
			// lo storico va al progetto di destinazione
			return new Outcome(c.toProjectId(), TYPE, n.getId(), before, after, after);
		}
	}
}
