package jobtracker.core.projects;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
import jobtracker.core.projects.Commands.CreateProject;
import jobtracker.core.projects.Commands.DeleteProject;
import jobtracker.core.projects.Commands.EditProject;
import jobtracker.core.projects.Views.ProjectView;

@RestController
@RequestMapping("/api/projects")
class ProjectController {

	record CreateRequest(@NotBlank @Size(max = 200) String name, @Size(max = 20000) String description,
			@NotNull ProjectStatus status, @NotNull Priority priority, LocalDate dueDate) {
	}

	record EditRequest(@NotNull Long version, @Size(min = 1, max = 200) String name,
			@Size(max = 20000) String description, ProjectStatus status, Priority priority,
			String dueDate) {
	}

	private final ActionGate gate;
	private final ProjectQueries queries;

	ProjectController(ActionGate gate, ProjectQueries queries) {
		this.gate = gate;
		this.queries = queries;
	}

	@PostMapping
	ResponseEntity<Object> create(@Valid @RequestBody CreateRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(),
				new CreateProject(r.name(), r.description(), r.status(), r.priority(), r.dueDate())), HttpStatus.CREATED);
	}

	@GetMapping("/{id}")
	ProjectView get(@PathVariable UUID id) {
		return queries.project(id);
	}

	@PatchMapping("/{id}")
	ResponseEntity<Object> edit(@PathVariable UUID id, @Valid @RequestBody EditRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(),
				new EditProject(id, r.version(), r.name(), r.description(), r.status(), r.priority(), DueDates.check(r.dueDate()))), HttpStatus.OK);
	}

	@DeleteMapping("/{id}")
	ResponseEntity<Object> delete(@PathVariable UUID id, @RequestParam long version) {
		return GateResponse.of(gate.submit(CurrentActor.get(), new DeleteProject(id, version)), HttpStatus.OK);
	}
}
