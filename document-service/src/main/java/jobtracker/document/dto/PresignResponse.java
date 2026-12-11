package jobtracker.document.dto;

public record PresignResponse(String key, String url, long expiresInSeconds) {

}
