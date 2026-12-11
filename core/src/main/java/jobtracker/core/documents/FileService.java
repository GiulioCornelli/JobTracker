package jobtracker.core.documents;

import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import jobtracker.core.common.ConflictException;
import jobtracker.core.common.ForbiddenActionException;
import jobtracker.core.common.NotFoundException;
import jobtracker.core.documents.Commands.ConfirmFile;
import jobtracker.core.documents.Commands.UploadFile;
import jobtracker.core.documents.DocumentViews.DocumentView;
import jobtracker.core.governance.ActionGate;
import jobtracker.core.governance.GateResult;
import jobtracker.core.identity.ActorKind;
import jobtracker.core.identity.ActorRef;

/**
 * Flusso dei file. Volutamente senza @Transactional: ogni passo con il database e' una transazione propria
 * (gate, repository) e le chiamate al document-service stanno fuori da qualunque transazione.
 */
@Service
class FileService {

	record UploadResult(UUID documentId, String uploadUrl, Map<String, String> headers, long expiresInSeconds) {
	}

	record DownloadResult(String url, long expiresInSeconds) {
	}

	private final ActionGate gate;
	private final DocumentRepository documents;
	private final DocumentServiceClient client;
	private final DocumentViews views;

	FileService(ActionGate gate, DocumentRepository documents, DocumentServiceClient client, DocumentViews views) {
		this.gate = gate;
		this.documents = documents;
		this.client = client;
		this.views = views;
	}

	/** (tx) documento PENDING dal gate -> (fuori tx) URL firmato. */
	UploadResult upload(ActorRef actor, UUID projectId, String fileName, long size, String contentType) {
		UUID key = UUID.randomUUID();
		var result = gate.submit(actor, new UploadFile(projectId, fileName, size, contentType, key));
		if (!(result instanceof GateResult.Executed e)) {
			throw new IllegalStateException("FILE_UPLOAD non puo' essere una proposta");
		}
		var document = (DocumentView) e.result();
		// shortcut: se il presign fallisce (503) il PENDING resta nel DB e resta anche la riga di storico FILE_UPLOAD
		// (che aggiorna lastActivityAt per un file mai esistito); pulizia periodica quando serve
		var presign = client.presignUpload(key, size, contentType);
		return new UploadResult(document.id(), presign.url(), presign.headers(), presign.expiresInSeconds());
	}

	/** (fuori tx) il file c'e' davvero? -> (tx del gate) READY, con storico. Ripetibile. */
	DocumentView confirm(ActorRef actor, UUID projectId, UUID documentId) {
		if (actor.kind() != ActorKind.USER) { // prima di ogni HEAD; il gate resta il controllo autorevole
			throw new ForbiddenActionException("File upload is not available to AI clients");
		}
		Document d = loadFile(projectId, documentId);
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
