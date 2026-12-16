package jobtracker.core.projects;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "objective")
class Objective {

	@Id
	private UUID id;
	@Column(name = "project_id")
	private UUID projectId;
	private String title;
	private String description;
	@Enumerated(EnumType.STRING)
	private Priority priority;
	private boolean done;
	@Column(name = "due_date")
	private LocalDate dueDate;
	@Column(name = "author_id")
	private UUID authorId;
	@Column(name = "created_at")
	private Instant createdAt;
	@Version
	private Long version;

	protected Objective() {
	}

	Objective(UUID projectId, String title, String description, Priority priority, LocalDate dueDate, UUID authorId,
			Instant createdAt) {
		this.dueDate = dueDate;
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.title = title;
		this.description = description;
		this.priority = priority;
		this.authorId = authorId;
		this.createdAt = createdAt;
	}

	void update(String title, String description, Priority priority, String dueDate) {
		this.dueDate = DueDates.apply(this.dueDate, dueDate);
		if (title != null) this.title = title;
		if (description != null) this.description = description.isEmpty() ? null : description;
		if (priority != null) this.priority = priority;
	}

	void setDone(boolean done) { this.done = done; }

	UUID getId() { return id; }
	UUID getProjectId() { return projectId; }
	String getTitle() { return title; }
	String getDescription() { return description; }
	Priority getPriority() { return priority; }
	LocalDate getDueDate() { return dueDate; }
	boolean isDone() { return done; }
	UUID getAuthorId() { return authorId; }
	Instant getCreatedAt() { return createdAt; }
	long getVersion() { return version; }
}
