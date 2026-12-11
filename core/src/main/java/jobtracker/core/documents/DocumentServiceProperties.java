package jobtracker.core.documents;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code jobtracker.document-service.url}: indirizzo interno del document-service. */
@ConfigurationProperties("jobtracker.document-service")
record DocumentServiceProperties(String url) {
}
