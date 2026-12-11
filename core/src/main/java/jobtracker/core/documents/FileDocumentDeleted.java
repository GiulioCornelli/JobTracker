package jobtracker.core.documents;

import java.util.UUID;

/** Pubblicato nella transazione che cancella un documento FILE: dopo il commit il file va tolto da Garage. */
public record FileDocumentDeleted(UUID fileKey) {
}
