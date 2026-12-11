package jobtracker.core.overview;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
class OverviewController {

	private final OverviewService service;

	OverviewController(OverviewService service) {
		this.service = service;
	}

	@GetMapping
	List<ProjectSummary> list() {
		return service.overview();
	}
}
