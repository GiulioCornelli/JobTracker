package jobtracker.document.dto;

public record ObjectInfoResponse(
        String key,
        long size,
        String contentType) {
}
