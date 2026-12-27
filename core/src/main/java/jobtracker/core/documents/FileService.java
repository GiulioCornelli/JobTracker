package jobtracker.core.documents;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import jobtracker.core.common.ConflictException;
import jobtracker.core.governance.Action;
import jobtracker.core.common.NotFoundException;
import jobtracker.core.documents.Commands.ConfirmFile;
import jobtracker.core.documents.Commands.UploadFile;
import jobtracker.core.documents.DocumentViews.DocumentView;
import jobtracker.core.governance.ActionGate;
import jobtracker.core.governance.GateResult;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;
import jobtracker.core.projects.ProjectCatalog;

/**
 * Flusso dei file. Volutamente senza @Transactional: ogni passo con il database e' una transazione propria
 * (gate, repository) e le chiamate al document-service stanno fuori da qualunque transazione.
 */
@Service
class FileService {

	record UploadResult(UUID documentId, String uploadUrl, Map<String, String> headers, long expiresInSeconds) {
	}

	/** Senza fileKey: la chiave su Garage resta interna. */
	record PendingFile(UUID id, String fileName, long size, String contentType, Instant createdAt) {
	}

	record DownloadResult(String url, long expiresInSeconds) {
	}

	private final ActionGate gate;
	private final DocumentRepository documents;
	private final DocumentServiceClient client;
	private final DocumentViews views;
	private final ProjectCatalog projects;

	FileService(ActionGate gate, DocumentRepository documents, DocumentServiceClient client, DocumentViews views,
			ProjectCatalog projects) {
		this.projects = projects;
		this.gate = gate;
		this.documents = documents;
		this.client = client;
		this.views = views;
	}

	/** (tx) documento PENDING dal gate -> (fuori tx) URL firmato. Per un'AI puo' essere solo una proposta. */
	GateResult upload(ActorRef actor, UUID projectId, String fileName, long size, String contentType) {
		UUID key = UUID.randomUUID();
		var result = gate.submit(actor, new UploadFile(projectId, fileName, size, contentType, key));
		if (!(result instanceof GateResult.Executed e)) {
			return result;
		}
		var document = (DocumentView) e.result();
		// shortcut: se il presign fallisce (503) il PENDING resta nel DB e resta anche la riga di storico FILE_UPLOAD
		// (che aggiorna lastActivityAt per un file mai esistito); pulizia periodica quando serve
		return new GateResult.Executed(presign(document.id(), key, size, contentType));
	}

	/** Un nuovo link per un file ancora da caricare, firmato con i dati salvati nel documento. */
	UploadResult uploadUrl(ActorRef actor, UUID projectId, UUID documentId) {
		gate.requireNotForbidden(actor, Action.FILE_UPLOAD);
		Document d = DocumentHandlers.loadOwnFile(documents, projectId, documentId, actor);
		if (d.getFileStatus() != FileStatus.PENDING) {
			throw new ConflictException("File already uploaded");
		}
		return presign(d.getId(), d.getFileKey(), d.getFileSize(), d.getContentType());
	}

	private UploadResult presign(UUID documentId, UUID key, long size, String contentType) {
		var presign = client.presignUpload(key, size, contentType);
		return new UploadResult(documentId, presign.url(), presign.headers(), presign.expiresInSeconds());
	}

	/** I caricamenti in sospeso di chi chiama. */
	List<PendingFile> pending(ActorRef actor, UUID projectId) {
		projects.requireExists(projectId);
		return documents
				.findByProjectIdAndAuthorIdAndFileStatusOrderByCreatedAtDesc(projectId, actor.id(), FileStatus.PENDING)
				.stream()
				.map(d -> new PendingFile(d.getId(), d.getTitle(), d.getFileSize(), d.getContentType(), d.getCreatedAt()))
				.toList();
	}

	/** (fuori tx) il file c'e' davvero? -> (tx del gate) READY, con storico. Ripetibile. */
	DocumentView confirm(ActorRef actor, UUID projectId, UUID documentId) {
		Document d;
		if (actor.kind() == ActorKind.AI) { // prima di ogni HEAD; il gate resta il controllo autorevole
			gate.requireNotForbidden(actor, Action.FILE_UPLOAD);
			d = DocumentHandlers.loadOwnFile(documents, projectId, documentId, actor);
		}
		else {
			d = loadFile(projectId, documentId);
		}
		if (d.getFileStatus() == FileStatus.READY) {
			return views.document(d);
		}
		if (client.head(d.getFileKey()).isEmpty()) {
			throw new ConflictException("Upload not completed");
		}
		var result = gate.submit(actor, new ConfirmFile(projectId, documentId));
		if (!(result instanceof GateResult.Executed e)) {
			throw new IllegalStateException("La conferma di un file non puo' essere una proposta");
		}
		return (DocumentView) e.result();
	}

	DownloadResult downloadUrl(UUID projectId, UUID documentId) {
		Document d = loadFile(projectId, documentId);
		if (d.getFileStatus() != FileStatus.READY) {
			throw new ConflictException("File not ready");
		}
		var presign = client.presignDownload(d.getFileKey());
		return new DownloadResult(presign.url(), presign.expiresInSeconds());
	}

	private Document loadFile(UUID projectId, UUID documentId) {
		Document d = DocumentHandlers.load(documents, projectId, documentId);
		if (d.getType() != DocumentType.FILE) {
			throw new NotFoundException("Documento non trovato");
		}
		return d;
	}
}
