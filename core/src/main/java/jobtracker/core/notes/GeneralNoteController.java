package jobtracker.core.notes;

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
import jobtracker.core.notes.Commands.CreateNote;
import jobtracker.core.notes.Commands.DeleteNote;
import jobtracker.core.notes.Commands.EditNote;
import jobtracker.core.notes.Commands.MoveNote;
import jobtracker.core.notes.NoteViews.NoteView;

/** Bacheca delle note senza progetto. */
@RestController
@RequestMapping("/api/notes")
class GeneralNoteController {

	record CreateRequest(@NotBlank @Size(max = 10000) String text) {
	}

	record EditRequest(@NotNull Long version, @NotBlank @Size(max = 10000) String text) {
	}

	record MoveRequest(@NotNull Long version, @NotNull UUID projectId) {
	}

	private final ActionGate gate;
	private final NoteQueries queries;

	GeneralNoteController(ActionGate gate, NoteQueries queries) {
		this.gate = gate;
		this.queries = queries;
	}

	/** Piu' recente prima. */
	@GetMapping
	List<NoteView> list() {
		return queries.listGeneral();
	}

	@PostMapping
	ResponseEntity<Object> create(@Valid @RequestBody CreateRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(), new CreateNote(null, r.text())), HttpStatus.CREATED);
	}

	@PatchMapping("/{noteId}")
	ResponseEntity<Object> edit(@PathVariable UUID noteId, @Valid @RequestBody EditRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(), new EditNote(null, noteId, r.version(), r.text())),
				HttpStatus.OK);
	}

	@DeleteMapping("/{noteId}")
	ResponseEntity<Object> delete(@PathVariable UUID noteId, @RequestParam long version) {
		return GateResponse.of(gate.submit(CurrentActor.get(), new DeleteNote(null, noteId, version)),
				HttpStatus.OK);
	}

	@PutMapping("/{noteId}/project")
	ResponseEntity<Object> move(@PathVariable UUID noteId, @Valid @RequestBody MoveRequest r) {
		return GateResponse.of(gate.submit(CurrentActor.get(), new MoveNote(noteId, r.version(), r.projectId())),
				HttpStatus.OK);
	}
}
