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
@Table(name = "proposal")
class Proposal {

	@Id
	private UUID id;
	@Column(name = "actor_id")
	private UUID actorId;
	@Enumerated(EnumType.STRING)
	private Action action;
	@Column(name = "project_id")
	private UUID projectId;
	@Column(name = "target_type")
	private String targetType;
	@Column(name = "target_id")
	private UUID targetId;
	@Column(name = "target_version")
	private Long targetVersion;
	@Column(name = "command_type")
	private String commandType;
	@JdbcTypeCode(SqlTypes.JSON)
	private String command;
	@JdbcTypeCode(SqlTypes.JSON)
	private String before;
	@Enumerated(EnumType.STRING)
	private ProposalStatus status;
	@Column(name = "created_at")
	private Instant createdAt;
	@Column(name = "decided_at")
	private Instant decidedAt;
	@Column(name = "decided_by")
	private UUID decidedBy;

	protected Proposal() {
	}

	Proposal(UUID actorId, Action action, Target target, String commandType, String command, String before,
			Instant createdAt) {
		this.id = UUID.randomUUID();
		this.actorId = actorId;
		this.action = action;
		this.projectId = target.projectId();
		this.targetType = target.type();
		this.targetId = target.id();
		this.targetVersion = target.expectedVersion();
		this.commandType = commandType;
		this.command = command;
		this.before = before;
		this.status = ProposalStatus.PENDING;
		this.createdAt = createdAt;
	}

	void decide(ProposalStatus status, UUID by, Instant at) {
		this.status = status;
		this.decidedBy = by;
		this.decidedAt = at;
	}

	UUID getId() { return id; }
	UUID getActorId() { return actorId; }
	Action getAction() { return action; }
	UUID getProjectId() { return projectId; }
	String getTargetType() { return targetType; }
	UUID getTargetId() { return targetId; }
	String getCommandType() { return commandType; }
	String getCommand() { return command; }
	String getBefore() { return before; }
	ProposalStatus getStatus() { return status; }
	Instant getCreatedAt() { return createdAt; }
}
