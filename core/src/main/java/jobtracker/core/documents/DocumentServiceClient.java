package jobtracker.core.documents;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import jobtracker.core.common.DocumentServiceUnavailableException;

/**
 * Client del document-service (interno). Mai da dentro una transazione. I timeout (connessione 2 s, lettura 10 s)
 * sono in {@code spring.http.clients.*}. Rete e 5xx diventano {@link DocumentServiceUnavailableException}.
 */
@Component
@EnableConfigurationProperties(DocumentServiceProperties.class)
class DocumentServiceClient {

	record UploadPresign(UUID key, String url, long expiresInSeconds, Map<String, String> headers) {
	}

	record DownloadPresign(UUID key, String url, long expiresInSeconds) {
	}

	record ObjectInfo(UUID key, long size, String contentType) {
	}

	private record UploadRequest(UUID key, long size, String contentType) {
	}

	private record KeyRequest(UUID key) {
	}

	private final RestClient http;

	DocumentServiceClient(RestClient.Builder builder, DocumentServiceProperties props) {
		this.http = builder.baseUrl(props.url()).build();
	}

	UploadPresign presignUpload(UUID key, long size, String contentType) {
		return call(() -> http.post().uri("/api/presign/upload").body(new UploadRequest(key, size, contentType))
				.retrieve().body(UploadPresign.class));
	}

	DownloadPresign presignDownload(UUID key) {
		return call(() -> http.post().uri("/api/presign/download").body(new KeyRequest(key)).retrieve()
				.body(DownloadPresign.class));
	}

	/** Empty se l'oggetto non esiste (404). */
	Optional<ObjectInfo> head(UUID key) {
		return call(() -> {
			try {
				return Optional.ofNullable(http.get().uri("/api/objects/{key}", key).retrieve().body(ObjectInfo.class));
			} catch (HttpClientErrorException.NotFound e) {
				return Optional.empty();
			}
		});
	}

	/** Un oggetto gia' assente (404) conta come cancellato. */
	void delete(UUID key) {
		call(() -> {
			try {
				http.delete().uri("/api/objects/{key}", key).retrieve().toBodilessEntity();
			} catch (HttpClientErrorException.NotFound e) {
				// gia' cancellato
			}
			return null;
		});
	}

	private static <T> T call(Supplier<T> request) {
		try {
			return request.get();
		} catch (ResourceAccessException | HttpServerErrorException e) {
			throw new DocumentServiceUnavailableException("Document service unavailable", e);
		}
	}
}
