package jobtracker.core.documents;

import java.util.List;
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
import jobtracker.core.documents.Commands.CreateDocument;
import jobtracker.core.documents.Commands.DeleteDocument;
import jobtracker.core.documents.Commands.EditDocument;
import jobtracker.core.documents.DocumentViews.DocumentView;
import jobtracker.core.governance.ActionGate;
import jobtracker.core.governance.GateResponse;
import jobtracker.core.identity.CurrentActor;

@RestController
@RequestMapping("/api/projects/{projectId}/documents")
class DocumentController {

	record CreateRequest(@NotNull DocumentType type, @NotBlank @Size(max = 200) String title, String content,
			@Size(max = 2048) String url) {
	}

	record EditRequest(@NotNull Long version, @Size(min = 1, max = 200) String title, String content,
			@Size(max = 2048) String url) {
	}

	private final ActionGate gate;
	private final DocumentQueries queries;

	DocumentController(ActionGate gate, DocumentQueries queries) {
		this.gate = gate;
		this.queries = queries;
	}

	@GetMapping
	List<DocumentView> list(@PathVariable UUID projectId) {
		return queries.list(projectId);
	}

	@GetMapping("/{documentId}")
	DocumentView get(@PathVariable UUID projectId, @PathVariable UUID documentId) {
		return queries.get(projectId, documentId);
	}

	@PostMapping
	ResponseEntity<Object> create(@PathVariable UUID projectId, @Valid @RequestBody CreateRequest r) {
		switch (r.type()) {
			case MARKDOWN -> {
				if (r.content() == null || r.url() != null) DocumentRules.bad("Markdown: serve solo content");
				DocumentRules.checkContent(r.content());
			}
			case LINK -> {
				if (r.url() == null || r.content() != null) DocumentRules.bad("Link: serve solo url");
				DocumentRules.checkUrl(r.url());
			}
			case FILE -> DocumentRules.bad("I file si caricano da un'altra rotta");
		}
		return GateResponse.of(gate.submit(CurrentActor.get(),
				new CreateDocument(projectId, r.type(), r.title(), r.content(), r.url())), HttpStatus.CREATED);
	}

	@PatchMapping("/{documentId}")
	ResponseEntity<Object> edit(@PathVariable UUID projectId, @PathVariable UUID documentId,
			@Valid @RequestBody EditRequest r) {
		DocumentRules.checkContent(r.content());
		if (r.url() != null) DocumentRules.checkUrl(r.url());
		return GateResponse.of(gate.submit(CurrentActor.get(),
				new EditDocument(projectId, documentId, r.version(), r.title(), r.content(), r.url())),
				HttpStatus.OK);
	}

	@DeleteMapping("/{documentId}")
	ResponseEntity<Object> delete(@PathVariable UUID projectId, @PathVariable UUID documentId,
			@RequestParam long version) {
		return GateResponse.of(gate.submit(CurrentActor.get(), new DeleteDocument(projectId, documentId, version)),
				HttpStatus.OK);
	}
}
