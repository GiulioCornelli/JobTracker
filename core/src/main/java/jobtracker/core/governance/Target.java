package jobtracker.core.governance;

import java.util.UUID;

/** Elemento colpito da un comando; id e expectedVersion sono null per le creazioni (projectId anche per i progetti). */
public record Target(UUID projectId, String type, UUID id, Long expectedVersion) {
}
