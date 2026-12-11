package jobtracker.core.governance;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "history_entry")
class HistoryEntry {

	@Id
	private UUID id;
	@Column(name = "project_id")
	private UUID projectId;
	@Column(name = "actor_id")
	private UUID actorId;
	@Column(name = "approved_by")
	private UUID approvedBy;
	@Enumerated(EnumType.STRING)
	private Action action;
	@Column(name = "target_type")
	private String targetType;
	@Column(name = "target_id")
	private UUID targetId;
	@JdbcTypeCode(SqlTypes.JSON)
	private String before;
	@JdbcTypeCode(SqlTypes.JSON)
	private String after;
	@Column(name = "created_at")
	private Instant createdAt;

	protected HistoryEntry() {
	}

	HistoryEntry(UUID projectId, UUID actorId, UUID approvedBy, Action action, String targetType, UUID targetId,
			String before, String after, Instant createdAt) {
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.actorId = actorId;
		this.approvedBy = approvedBy;
		this.action = action;
		this.targetType = targetType;
		this.targetId = targetId;
		this.before = before;
		this.after = after;
		this.createdAt = createdAt;
	}

	UUID getId() { return id; }
	UUID getProjectId() { return projectId; }
	UUID getActorId() { return actorId; }
	UUID getApprovedBy() { return approvedBy; }
	Action getAction() { return action; }
	String getTargetType() { return targetType; }
	UUID getTargetId() { return targetId; }
	String getBefore() { return before; }
	String getAfter() { return after; }
	Instant getCreatedAt() { return createdAt; }
}
