package jobtracker.document.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jobtracker.document.validation.ValidKey;

public record PartPresignRequest(
        @ValidKey String key,
        @NotBlank String uploadId,
        @Min(1) @Max(10000) int partNumber) {
}
