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
@Table(name = "project")
class Project {

	@Id
	private UUID id;
	private String name;
	private String description;
	@Enumerated(EnumType.STRING)
	private ProjectStatus status;
	@Enumerated(EnumType.STRING)
	private Priority priority;
	@Column(name = "due_date")
	private LocalDate dueDate;
	@Column(name = "owner_id")
	private UUID ownerId;
	@Column(name = "created_by")
	private UUID createdBy;
	@Column(name = "created_at")
	private Instant createdAt;
	@Version
	private Long version; // wrapper: null = nuova, cosi' Spring Data fa persist e non merge

	protected Project() {
	}

	Project(String name, String description, ProjectStatus status, Priority priority, LocalDate dueDate, UUID ownerId,
			UUID createdBy, Instant createdAt) {
		this.dueDate = dueDate;
		this.id = UUID.randomUUID();
		this.name = name;
		this.description = description;
		this.status = status;
		this.priority = priority;
		this.ownerId = ownerId;
		this.createdBy = createdBy;
		this.createdAt = createdAt;
	}

	/** Campi null = invariati; description vuota = la svuota. */
	void update(String name, String description, ProjectStatus status, Priority priority, String dueDate) {
		this.dueDate = DueDates.apply(this.dueDate, dueDate);
		if (name != null) this.name = name;
		if (description != null) this.description = description.isEmpty() ? null : description;
		if (status != null) this.status = status;
		if (priority != null) this.priority = priority;
	}

	UUID getId() { return id; }
	String getName() { return name; }
	String getDescription() { return description; }
	ProjectStatus getStatus() { return status; }
	Priority getPriority() { return priority; }
	LocalDate getDueDate() { return dueDate; }
	UUID getOwnerId() { return ownerId; }
	UUID getCreatedBy() { return createdBy; }
	Instant getCreatedAt() { return createdAt; }
	long getVersion() { return version; }
}
