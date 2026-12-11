package jobtracker.core.documents;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jobtracker.core.documents.DocumentViews.DocumentView;
import jobtracker.core.projects.ProjectCatalog;

/** Letture (le scritture passano da ActionGate). */
@Service
class DocumentQueries {

	private final DocumentRepository documents;
	private final ProjectCatalog projects;
	private final DocumentViews views;

	DocumentQueries(DocumentRepository documents, ProjectCatalog projects, DocumentViews views) {
		this.documents = documents;
		this.projects = projects;
		this.views = views;
	}

	/** Piu' recente prima, senza il contenuto Markdown. */
	@Transactional(readOnly = true)
	List<DocumentView> list(UUID projectId) {
		projects.requireExists(projectId);
		return views.documents(documents.findByProjectIdOrderByCreatedAtDesc(projectId), false);
	}

	@Transactional(readOnly = true)
	DocumentView get(UUID projectId, UUID id) {
		return views.document(DocumentHandlers.load(documents, projectId, id));
	}
}
