package jobtracker.core.notes;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "note")
class Note {

	@Id
	private UUID id;
	@Column(name = "project_id")
	private UUID projectId;
	private String text;
	@Column(name = "author_id")
	private UUID authorId;
	@Column(name = "created_at")
	private Instant createdAt;
	@Version
	private Long version;

	protected Note() {
	}

	Note(UUID projectId, String text, UUID authorId, Instant createdAt) {
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.text = text;
		this.authorId = authorId;
		this.createdAt = createdAt;
	}

	void setProjectId(UUID projectId) { this.projectId = projectId; }
	void setText(String text) { this.text = text; }

	UUID getId() { return id; }
	UUID getProjectId() { return projectId; }
	String getText() { return text; }
	UUID getAuthorId() { return authorId; }
	Instant getCreatedAt() { return createdAt; }
	long getVersion() { return version; }
}
