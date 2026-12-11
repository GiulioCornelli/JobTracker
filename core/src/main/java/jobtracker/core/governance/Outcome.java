package jobtracker.core.governance;

import java.util.UUID;

/** Esito di un'esecuzione: before/after sono le viste dell'elemento (null alla creazione / cancellazione). */
public record Outcome(UUID projectId, String targetType, UUID targetId, Object before, Object after, Object result) {
}
