package jobtracker.document.dto;

import jobtracker.document.validation.ValidKey;

public record PresignRequest(@ValidKey String key) {

}
