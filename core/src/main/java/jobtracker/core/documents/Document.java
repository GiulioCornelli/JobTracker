package jobtracker.core.documents;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Documento di progetto: MARKDOWN (content), LINK (url) o FILE (colonne file_*, mappate dal Task 2.6). */
@Entity
@Table(name = "document")
class Document {

	@Id
	private UUID id;
	@Column(name = "project_id")
	private UUID projectId;
	@Enumerated(EnumType.STRING)
	private DocumentType type;
	private String title;
	private String content;
	private String url;
	@Column(name = "author_id")
	private UUID authorId;
	@Column(name = "created_at")
	private Instant createdAt;
	@Version
	private Long version;

	protected Document() {
	}

	Document(UUID projectId, DocumentType type, String title, String content, String url, UUID authorId,
			Instant createdAt) {
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.type = type;
		this.title = title;
		this.content = content;
		this.url = url;
		this.authorId = authorId;
		this.createdAt = createdAt;
	}

	void setTitle(String title) { this.title = title; }
	void setContent(String content) { this.content = content; }
	void setUrl(String url) { this.url = url; }

	UUID getId() { return id; }
	UUID getProjectId() { return projectId; }
	DocumentType getType() { return type; }
	String getTitle() { return title; }
	String getContent() { return content; }
	String getUrl() { return url; }
	UUID getAuthorId() { return authorId; }
	Instant getCreatedAt() { return createdAt; }
	long getVersion() { return version; }
}
