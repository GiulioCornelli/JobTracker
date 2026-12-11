package jobtracker.core.governance;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/history")
class HistoryController {

	private final HistoryService service;

	HistoryController(HistoryService service) {
		this.service = service;
	}

	@GetMapping
	List<HistoryService.HistoryView> list(@PathVariable UUID projectId, @RequestParam(defaultValue = "50") int limit) {
		return service.list(projectId, limit);
	}
}
