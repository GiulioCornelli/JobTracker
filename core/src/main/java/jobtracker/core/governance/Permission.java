package jobtracker.core.governance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "permission")
class Permission {

	@Id
	@Enumerated(EnumType.STRING)
	private Action action;
	@Enumerated(EnumType.STRING)
	@Column(name = "level")
	private PermissionLevel level;

	protected Permission() {
	}

	Permission(Action action, PermissionLevel level) {
		this.action = action;
		this.level = level;
	}

	Action getAction() { return action; }
	PermissionLevel getLevel() { return level; }
	void setLevel(PermissionLevel level) { this.level = level; }
}
