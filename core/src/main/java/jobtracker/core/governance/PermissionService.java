package jobtracker.core.governance;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PermissionService {

	record PermissionView(Action action, PermissionLevel level) {
	}

	private final PermissionRepository permissions;

	PermissionService(PermissionRepository permissions) {
		this.permissions = permissions;
	}

	/** Azione senza riga = ON_APPROVAL: il default non puo' mai concedere piu' di una proposta. */
	@Transactional(readOnly = true)
	PermissionLevel level(Action action) {
		return permissions.findById(action).map(Permission::getLevel).orElse(PermissionLevel.ON_APPROVAL);
	}

	@Transactional(readOnly = true)
	List<PermissionView> all() {
		Map<Action, PermissionLevel> set = new EnumMap<>(Action.class);
		permissions.findAll().forEach(p -> set.put(p.getAction(), p.getLevel()));
		return Arrays.stream(Action.values())
				.map(a -> new PermissionView(a, set.getOrDefault(a, PermissionLevel.ON_APPROVAL))).toList();
	}

	@Transactional
	PermissionView set(Action action, PermissionLevel level) {
		Permission p = permissions.findById(action).orElseGet(() -> new Permission(action, level));
		p.setLevel(level);
		permissions.save(p);
		return new PermissionView(action, level);
	}
}
