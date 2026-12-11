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
import jobtracker.core.projects.ProjectCatalog;

/** Handler dei comandi sulle note. Una nota di un altro progetto e' come inesistente (404). */
final class NoteHandlers {

	static final String TYPE = "NOTE";

	private NoteHandlers() {
	}

	static Note load(NoteRepository notes, UUID projectId, UUID id) {
		return notes.findByIdAndProjectId(id, projectId).orElseThrow(() -> new NotFoundException("Nota non trovata"));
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
		public Object currentState(CreateNote c) { projects.requireExists(c.projectId()); return null; }

		public Outcome execute(CreateNote c, ActorRef actor) {
			projects.requireExists(c.projectId());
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
}
