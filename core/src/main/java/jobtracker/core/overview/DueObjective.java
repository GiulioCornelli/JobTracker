package jobtracker.core.overview;

import java.time.LocalDate;
import java.util.UUID;

public record DueObjective(UUID objectiveId, String title, String priority, LocalDate dueDate, UUID projectId,
		String projectName) {
}
