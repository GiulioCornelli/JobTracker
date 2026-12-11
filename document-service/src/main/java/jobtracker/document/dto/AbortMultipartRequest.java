package jobtracker.document.dto;

import jakarta.validation.constraints.NotBlank;
import jobtracker.document.validation.ValidKey;

public record AbortMultipartRequest(
        @ValidKey String key,
        @NotBlank String uploadId) {
}
