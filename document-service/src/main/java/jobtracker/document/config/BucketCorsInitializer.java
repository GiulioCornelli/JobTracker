package jobtracker.document.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CORSConfiguration;
import software.amazon.awssdk.services.s3.model.CORSRule;
import software.amazon.awssdk.services.s3.model.PutBucketCorsRequest;

/** Allows the browser to upload straight to the bucket; PutBucketCors overwrites, so it is idempotent. */
@Component
public class BucketCorsInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BucketCorsInitializer.class);

    private final S3Client s3Client;
    private final S3Properties props;

    public BucketCorsInitializer(S3Client s3Client, S3Properties props) {
        this.s3Client = s3Client;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (props.corsAllowedOrigins().isEmpty()) {
            return;
        }
        try {
            s3Client.putBucketCors(PutBucketCorsRequest.builder()
                    .bucket(props.bucket())
                    .corsConfiguration(CORSConfiguration.builder()
                            .corsRules(props.corsAllowedOrigins().stream()
                                    // one rule per origin: Garage joins multiple origins into one invalid header
                                    .map(origin -> CORSRule.builder()
                                            .allowedOrigins(origin)
                                            .allowedMethods("GET", "PUT", "HEAD")
                                            .allowedHeaders("*")
                                            .exposeHeaders("ETag")
                                            .build())
                                    .toList())
                            .build())
                    .build());
        } catch (SdkException e) {
            log.error("Impossibile configurare il CORS del bucket {}", props.bucket(), e);
        }
    }
}
