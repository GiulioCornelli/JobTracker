package jobtracker.core.governance;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jobtracker.core.identity.CurrentActor;

/** approve/reject riservati all'utente: regola in identity/SecurityConfig, ricontrollata nel service. */
@RestController
@RequestMapping("/api/proposals")
class ProposalController {

	private final ProposalService service;

	ProposalController(ProposalService service) {
		this.service = service;
	}

	@GetMapping
	List<ProposalService.ProposalView> list(@RequestParam(required = false) ProposalStatus status) {
		return service.list(status);
	}

	@PostMapping("/{id}/approve")
	ProposalService.Decision approve(@PathVariable UUID id) {
		return service.approve(id, CurrentActor.get());
	}

	@PostMapping("/{id}/reject")
	ProposalService.Decision reject(@PathVariable UUID id) {
		return service.reject(id, CurrentActor.get());
	}
}
