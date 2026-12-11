package jobtracker.document.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jobtracker.s3")
public record S3Properties(
        String endpoint,
        String publicEndpoint,
        String region,
        String bucket,
        String accessKey,
        String secretKey,
        Duration presignTtl,
        Duration multipartMaxAge,
        List<String> corsAllowedOrigins) {

    public S3Properties{
        if (publicEndpoint == null || publicEndpoint.isBlank())publicEndpoint = endpoint;
        if (corsAllowedOrigins == null) corsAllowedOrigins = List.of();
    }

}

