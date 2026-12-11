package jobtracker.core.identity;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/actors")
class ActorController {

	private final IdentityService identity;

	ActorController(IdentityService identity) {
		this.identity = identity;
	}

	@GetMapping
	List<IdentityService.ActorView> list() {
		return identity.allActors();
	}
}
