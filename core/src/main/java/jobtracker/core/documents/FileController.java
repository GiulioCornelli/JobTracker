package jobtracker.core.documents;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jobtracker.core.documents.DocumentViews.DocumentView;
import jobtracker.core.documents.FileService.DownloadResult;
import jobtracker.core.documents.FileService.PendingFile;
import jobtracker.core.documents.FileService.UploadResult;
import jobtracker.core.governance.GateResponse;
import jobtracker.core.identity.CurrentActor;

@RestController
@RequestMapping("/api/projects/{projectId}/files")
class FileController {

	// stessi limiti del document-service: 5 GiB (PUT singolo S3), tipo MIME
	record UploadRequest(@NotBlank @Size(max = 200) String fileName, @Positive @Max(5_368_709_120L) long size,
			@NotBlank @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$", message = "contentType must be a MIME type") String contentType) {
	}

	private final FileService files;

	FileController(FileService files) {
		this.files = files;
	}

	/** 201 con il link; per un'AI in ON_APPROVAL 202 con la proposta. */
	@PostMapping
	ResponseEntity<Object> upload(@PathVariable UUID projectId, @Valid @RequestBody UploadRequest r) {
		return GateResponse.of(
				files.upload(CurrentActor.get(), projectId, r.fileName(), r.size(), r.contentType()),
				HttpStatus.CREATED);
	}

	@GetMapping("/pending")
	List<PendingFile> pending(@PathVariable UUID projectId) {
		return files.pending(CurrentActor.get(), projectId);
	}

	@PostMapping("/{documentId}/upload-url")
	UploadResult uploadUrl(@PathVariable UUID projectId, @PathVariable UUID documentId) {
		return files.uploadUrl(CurrentActor.get(), projectId, documentId);
	}

	@PostMapping("/{documentId}/confirm")
	DocumentView confirm(@PathVariable UUID projectId, @PathVariable UUID documentId) {
		return files.confirm(CurrentActor.get(), projectId, documentId);
	}

	@GetMapping("/{documentId}/download-url")
	DownloadResult downloadUrl(@PathVariable UUID projectId, @PathVariable UUID documentId) {
		return files.downloadUrl(projectId, documentId);
	}
}
