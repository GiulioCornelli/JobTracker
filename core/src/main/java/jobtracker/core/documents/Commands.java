package jobtracker.core.documents;

import java.util.UUID;

/** Comandi del modulo (JSON-serializzabili). Campi null in modifica = invariati. */
public final class Commands {

	private Commands() {
	}

	public record CreateDocument(UUID projectId, DocumentType type, String title, String content, String url) {
	}

	/** Caricamento di un file: la chiave UUID la genera il core (FileService), non il client HTTP. */
	public record UploadFile(UUID projectId, String fileName, long size, String contentType, UUID fileKey) {
	}

	public record EditDocument(UUID projectId, UUID documentId, long version, String title, String content,
			String url) {
	}

	public record DeleteDocument(UUID projectId, UUID documentId, long version) {
	}
}
