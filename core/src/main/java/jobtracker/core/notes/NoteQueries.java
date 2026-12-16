package jobtracker.core.notes;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.notes.NoteViews.NoteView;
import jobtracker.core.projects.ProjectCatalog;

/** Letture (le scritture passano da ActionGate). */
@Service
class NoteQueries {

	private final NoteRepository notes;
	private final ProjectCatalog projects;
	private final NoteViews views;

	NoteQueries(NoteRepository notes, ProjectCatalog projects, NoteViews views) {
		this.notes = notes;
		this.projects = projects;
		this.views = views;
	}

	/** Piu' recente prima. */
	@Transactional(readOnly = true)
	List<NoteView> list(UUID projectId) {
		projects.requireExists(projectId);
		return views.notes(notes.findByProjectIdOrderByCreatedAtDesc(projectId));
	}

	@Transactional(readOnly = true)
	List<NoteView> listGeneral() {
		return views.notes(notes.findByProjectIdIsNullOrderByCreatedAtDesc());
	}
}
