package jobtracker.core.identity;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Solo l'utente (vincolo in SecurityConfig: ROLE_USER). */
@RestController
@RequestMapping("/api/ai-clients")
class AiClientController {

	record CreateRequest(@NotBlank @Size(max = 100) String name) {
	}

	private final IdentityService identity;

	AiClientController(IdentityService identity) {
		this.identity = identity;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	IdentityService.AiClientToken create(@Valid @RequestBody CreateRequest req) {
		return identity.createAiClient(req.name().trim());
	}

	@GetMapping
	List<IdentityService.AiClientView> list() {
		return identity.aiClients();
	}

	@PostMapping("/{id}/token")
	IdentityService.AiClientToken rotate(@PathVariable UUID id) {
		return identity.rotate(id);
	}

	@DeleteMapping("/{id}/token")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void revoke(@PathVariable UUID id) {
		identity.revoke(id);
	}
}
