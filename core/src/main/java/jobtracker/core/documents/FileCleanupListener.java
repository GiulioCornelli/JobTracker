package jobtracker.core.documents;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import jobtracker.core.projects.ProjectDeleted;

/**
 * Pulizia dei file su Garage. Il listener Modulith gira dopo il commit, in una transazione propria; se il
 * document-service e' giu' l'eccezione lascia l'evento nel registro, che lo ripubblica al riavvio.
 */
@Component
class FileCleanupListener {

	private final DocumentServiceClient client;
	private final DocumentRepository documents;
	private final ApplicationEventPublisher events;

	FileCleanupListener(DocumentServiceClient client, DocumentRepository documents, ApplicationEventPublisher events) {
		this.client = client;
		this.documents = documents;
		this.events = events;
	}

	/** Sincrono, nella transazione di cancellazione del progetto: un evento per ogni suo file. */
	@EventListener
	void on(ProjectDeleted e) {
		documents.findFileKeysByProjectId(e.projectId()).forEach(k -> events.publishEvent(new FileDocumentDeleted(k)));
	}

	@ApplicationModuleListener
	void on(FileDocumentDeleted e) {
		client.delete(e.fileKey());
	}
}
