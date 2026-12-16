package jobtracker.core.overview;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ProjectSummary(UUID id, String name, String status, String priority, int doneObjectives,
		int totalObjectives, int percentDone, Instant lastActivityAt, boolean stale,
		LocalDate dueDate) {
}
