package jobtracker.core.projects;

import java.util.UUID;

/**
 * Pubblicato (sincrono, nella transazione del gate) prima di cancellare le righe del progetto: i moduli che hanno
 * dati collegati, come i file dei documenti, reagiscono senza che projects dipenda da loro.
 */
public record ProjectDeleted(UUID projectId) {
}
