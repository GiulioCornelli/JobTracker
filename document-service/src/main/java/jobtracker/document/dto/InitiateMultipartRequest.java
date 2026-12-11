package jobtracker.document.dto;

import jakarta.validation.constraints.NotBlank;
import jobtracker.document.validation.ValidKey;

public record InitiateMultipartRequest(
        @ValidKey String key,
        @NotBlank String contentType) {
}
