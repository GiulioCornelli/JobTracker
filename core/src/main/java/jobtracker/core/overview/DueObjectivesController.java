package jobtracker.core.overview;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/objectives")
class DueObjectivesController {

	private final OverviewService service;

	DueObjectivesController(OverviewService service) {
		this.service = service;
	}

	@GetMapping("/due")
	List<DueObjective> due(@RequestParam(defaultValue = "3") @Min(1) @Max(30) int withinDays) {
		return service.dueObjectives(withinDays);
	}
}
