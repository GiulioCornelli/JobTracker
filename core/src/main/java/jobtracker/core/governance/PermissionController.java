package jobtracker.core.governance;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** PUT riservato all'utente: regola in identity/SecurityConfig (ROLE_USER). */
@RestController
@RequestMapping("/api/permissions")
class PermissionController {

	record LevelRequest(@NotNull PermissionLevel level) {
	}

	private final PermissionService service;

	PermissionController(PermissionService service) {
		this.service = service;
	}

	@GetMapping
	List<PermissionService.PermissionView> list() {
		return service.all();
	}

	@PutMapping("/{action}")
	PermissionService.PermissionView set(@PathVariable String action, @Valid @RequestBody LevelRequest r) {
		Action a;
		try {
			a = Action.valueOf(action);
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Azione sconosciuta");
		}
		return service.set(a, r.level());
	}
}
