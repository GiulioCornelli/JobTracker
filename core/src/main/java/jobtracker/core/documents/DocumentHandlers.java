package jobtracker.core.documents;

import java.time.Clock;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import jobtracker.core.common.ConflictException;
import jobtracker.core.common.NotFoundException;
import jobtracker.core.documents.Commands.ConfirmFile;
import jobtracker.core.documents.Commands.CreateDocument;
import jobtracker.core.documents.Commands.DeleteDocument;
import jobtracker.core.documents.Commands.EditDocument;
import jobtracker.core.documents.Commands.UploadFile;
import jobtracker.core.governance.Action;
import jobtracker.core.governance.ActionHandler;
import jobtracker.core.governance.Outcome;
import jobtracker.core.governance.Target;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;
import jobtracker.core.projects.ProjectCatalog;

/** Handler dei comandi sui documenti. Un documento di un altro progetto e' come inesistente (404). */
final class DocumentHandlers {

	static final String TYPE = "DOCUMENT";

	private DocumentHandlers() {
	}

	static Document load(DocumentRepository documents, UUID projectId, UUID id) {
		return documents.findByIdAndProjectId(id, projectId)
				.orElseThrow(() -> new NotFoundException("Documento non trovato"));
	}

	/** FILE creato da chi chiama; qualunque altro documento e' come inesistente (404). */
	static Document loadOwnFile(DocumentRepository documents, UUID projectId, UUID id, ActorRef actor) {
		Document d = load(documents, projectId, id);
		if (d.getType() != DocumentType.FILE || !d.getAuthorId().equals(actor.id())) {
			throw new NotFoundException("Documento non trovato");
		}
		return d;
	}

	static void checkVersion(long current, long expected) {
		if (current != expected) {
			throw new ConflictException("Versione superata: ricarica l'elemento");
		}
	}

	@Component
	static class Create implements ActionHandler<CreateDocument> {
		private final DocumentRepository documents;
		private final ProjectCatalog projects;
		private final DocumentViews views;
		private final Clock clock;

		Create(DocumentRepository documents, ProjectCatalog projects, DocumentViews views, Clock clock) {
			this.documents = documents;
			this.projects = projects;
			this.views = views;
			this.clock = clock;
		}

		public Class<CreateDocument> commandType() { return CreateDocument.class; }

		public Action classify(CreateDocument c, ActorRef actor) { return Action.DOCUMENT_CREATE; }

		public Target target(CreateDocument c) { return new Target(c.projectId(), TYPE, null, null); }

		// il controllo sta qui (prima che il gate decida) perche' una proposta su un progetto inesistente non e' approvabile
		public Object currentState(CreateDocument c) { projects.requireExists(c.projectId()); return null; }

		public Outcome execute(CreateDocument c, ActorRef actor) {
			projects.requireExists(c.projectId());
			Document d = documents.saveAndFlush(new Document(c.projectId(), c.type(), c.title(), c.content(),
					c.url(), actor.id(), clock.instant()));
			var view = views.document(d);
			return new Outcome(d.getProjectId(), TYPE, d.getId(), null, view, view);
		}
	}

	@Component
	static class Upload implements ActionHandler<UploadFile> {
		private final DocumentRepository documents;
		private final ProjectCatalog projects;
		private final DocumentViews views;
		private final Clock clock;

		Upload(DocumentRepository documents, ProjectCatalog projects, DocumentViews views, Clock clock) {
			this.documents = documents;
			this.projects = projects;
			this.views = views;
			this.clock = clock;
		}

		public Class<UploadFile> commandType() { return UploadFile.class; }

		public Action classify(UploadFile c, ActorRef actor) { return Action.FILE_UPLOAD; }

		public Target target(UploadFile c) { return new Target(c.projectId(), TYPE, null, null); }

		// il controllo sta qui (prima che il gate decida) perche' una proposta su un progetto inesistente non e' approvabile
		public Object currentState(UploadFile c) { projects.requireExists(c.projectId()); return null; }

		public Outcome execute(UploadFile c, ActorRef actor) {
			projects.requireExists(c.projectId());
			Document d = documents.saveAndFlush(Document.pendingFile(c.projectId(), c.fileName(), c.fileKey(), c.size(),
					c.contentType(), actor.id(), clock.instant()));
			var view = views.document(d);
			return new Outcome(d.getProjectId(), TYPE, d.getId(), null, view, view);
		}
	}

	@Component
	static class Confirm implements ActionHandler<ConfirmFile> {
		private final DocumentRepository documents;
		private final DocumentViews views;

		Confirm(DocumentRepository documents, DocumentViews views) {
			this.documents = documents;
			this.views = views;
		}

		public Class<ConfirmFile> commandType() { return ConfirmFile.class; }

		/** Un'AI conferma solo i propri file: gli altri, a qualunque livello, sono come inesistenti. */
		public Action classify(ConfirmFile c, ActorRef actor) {
			if (actor.kind() == ActorKind.AI) {
				loadOwnFile(documents, c.projectId(), c.documentId(), actor);
			}
			return Action.FILE_UPLOAD;
		}

		/** Il consenso e' quello dato al caricamento: il documento dell'AI esiste solo se era permesso. */
		@Override
		public boolean alreadyApproved(ConfirmFile c, ActorRef actor) {
			loadOwnFile(documents, c.projectId(), c.documentId(), actor);
			return true;
		}

		public Target target(ConfirmFile c) { return new Target(c.projectId(), TYPE, c.documentId(), null); }

		public Object currentState(ConfirmFile c) {
			return views.document(load(documents, c.projectId(), c.documentId()));
		}

		public Outcome execute(ConfirmFile c, ActorRef actor) {
			Document d = load(documents, c.projectId(), c.documentId());
			var before = views.document(d);
			d.markReady();
			documents.saveAndFlush(d); // incrementa la version prima di costruire la vista
			var after = views.document(d);
			return new Outcome(d.getProjectId(), TYPE, d.getId(), before, after, after);
		}
	}

	@Component
	static class Edit implements ActionHandler<EditDocument> {
		private final DocumentRepository documents;
		private final DocumentViews views;

		Edit(DocumentRepository documents, DocumentViews views) {
			this.documents = documents;
			this.views = views;
		}

		public Class<EditDocument> commandType() { return EditDocument.class; }

		public Action classify(EditDocument c, ActorRef actor) { return Action.DOCUMENT_EDIT; }

		public Target target(EditDocument c) { return new Target(c.projectId(), TYPE, c.documentId(), c.version()); }

		public Object currentState(EditDocument c) {
			return views.document(load(documents, c.projectId(), c.documentId()));
		}

		public Outcome execute(EditDocument c, ActorRef actor) {
			Document d = load(documents, c.projectId(), c.documentId());
			checkVersion(d.getVersion(), c.version());
			if (c.content() != null && d.getType() != DocumentType.MARKDOWN
					|| c.url() != null && d.getType() != DocumentType.LINK) {
				DocumentRules.bad("Campo non modificabile per un documento " + d.getType());
			}
			var before = views.document(d);
			if (c.title() != null) d.setTitle(c.title());
			if (c.content() != null) d.setContent(c.content());
			if (c.url() != null) d.setUrl(c.url());
			documents.saveAndFlush(d); // incrementa la version prima di costruire la vista
			var after = views.document(d);
			return new Outcome(d.getProjectId(), TYPE, d.getId(), before, after, after);
		}
	}

	/** Per un FILE pubblica {@link FileDocumentDeleted}: il file lo toglie FileCleanupListener dopo il commit. */
	@Component
	static class Delete implements ActionHandler<DeleteDocument> {
		private final DocumentRepository documents;
		private final DocumentViews views;
		private final ApplicationEventPublisher events;

		Delete(DocumentRepository documents, DocumentViews views, ApplicationEventPublisher events) {
			this.documents = documents;
			this.views = views;
			this.events = events;
		}

		public Class<DeleteDocument> commandType() { return DeleteDocument.class; }

		public Action classify(DeleteDocument c, ActorRef actor) { return Action.DOCUMENT_DELETE; }

		public Target target(DeleteDocument c) { return new Target(c.projectId(), TYPE, c.documentId(), c.version()); }

		public Object currentState(DeleteDocument c) {
			return views.document(load(documents, c.projectId(), c.documentId()));
		}

		public Outcome execute(DeleteDocument c, ActorRef actor) {
			Document d = load(documents, c.projectId(), c.documentId());
			checkVersion(d.getVersion(), c.version());
			var before = views.document(d);
			documents.delete(d);
			documents.flush();
			if (d.getType() == DocumentType.FILE && d.getFileKey() != null) {
				events.publishEvent(new FileDocumentDeleted(d.getFileKey()));
			}
			return new Outcome(d.getProjectId(), TYPE, d.getId(), before, null, null);
		}
	}
}
