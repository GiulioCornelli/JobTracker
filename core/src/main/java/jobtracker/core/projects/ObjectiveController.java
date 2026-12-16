package jobtracker.core.projects;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jobtracker.core.governance.ActionGate;
import jobtracker.core.governance.GateResponse;
import jobtracker.core.identity.CurrentActor;
import jobtracker.core.projects.Commands.CreateObjective;
import jobtracker.core.projects.Commands.DeleteObjective;
import jobtracker.core.projects.Commands.EditObjective;
import jobtracker.core.projects.Commands.ToggleObjective;
import jobtracker.core.projects.Views.ObjectiveView;

@RestController
@RequestMapping("/api/projects/{projectId}/objectives")
class ObjectiveController {

	record CreateRequest(@NotBlank @Size(max = 200) String title, @Size(max = 20000) String description,
			@NotNull Priority priority, LocalDate dueDate) {
	}

	record EditRequest(@NotNull Long version, @Size(min = 1, max = 200) String title,
			@Size(max = 20000) String description, Priority priority,
			String dueDate) {
	}

	record DoneRequest(@NotNull Long version, @NotNull Boolean done) {
	}

	private final ActionGate gate;
	private final ProjectQueries queries;

	ObjectiveController(ActionGate gate, ProjectQueries queries) {
		this.gate = gate;
		this.queries = queries;
	}

	@GetMapping
	List<ObjectiveView> list(@PathVariable UUID projectId) {
		return queries.objectives(projectId);
	}

	@PostMapping
	ResponseEntity<Object> create(@PathVariable UUID projectId, @Valid @RequestBody CreateRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(),
				new CreateObjective(projectId, r.title(), r.description(), r.priority(), r.dueDate())), HttpStatus.CREATED);
	}

	@PatchMapping("/{objectiveId}")
	ResponseEntity<Object> edit(@PathVariable UUID projectId, @PathVariable UUID objectiveId,
			@Valid @RequestBody EditRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(),
				new EditObjective(projectId, objectiveId, r.version(), r.title(), r.description(), r.priority(), DueDates.check(r.dueDate()))),
				HttpStatus.OK);
	}

	@PutMapping("/{objectiveId}/done")
	ResponseEntity<Object> done(@PathVariable UUID projectId, @PathVariable UUID objectiveId,
			@Valid @RequestBody DoneRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(),
				new ToggleObjective(projectId, objectiveId, r.version(), r.done())), HttpStatus.OK);
	}

	@DeleteMapping("/{objectiveId}")
	ResponseEntity<Object> delete(@PathVariable UUID projectId, @PathVariable UUID objectiveId,
			@RequestParam long version) {
		return GateResponse.of(gate.submit(CurrentActor.get(), new DeleteObjective(projectId, objectiveId, version)),
				HttpStatus.OK);
	}
}
