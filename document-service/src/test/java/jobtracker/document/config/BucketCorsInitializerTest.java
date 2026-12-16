package jobtracker.document.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CORSRule;
import software.amazon.awssdk.services.s3.model.PutBucketCorsRequest;

class BucketCorsInitializerTest {

    private final S3Client s3 = mock(S3Client.class);

    private S3Properties props(List<String> origins) {
        return new S3Properties("http://s3", null, "garage", "bucket", "a", "s", null, null, origins);
    }

    @Test
    void appliesCors() {
        new BucketCorsInitializer(s3, props(List.of("http://localhost:5173"))).run(null);

        ArgumentCaptor<PutBucketCorsRequest> captor = ArgumentCaptor.forClass(PutBucketCorsRequest.class);
        verify(s3).putBucketCors(captor.capture());
        PutBucketCorsRequest req = captor.getValue();
        assertThat(req.bucket()).isEqualTo("bucket");
        CORSRule rule = req.corsConfiguration().corsRules().get(0);
        assertThat(rule.allowedOrigins()).containsExactly("http://localhost:5173");
        assertThat(rule.allowedMethods()).contains("GET", "PUT", "HEAD");
        assertThat(rule.allowedHeaders()).containsExactly("*");
        assertThat(rule.exposeHeaders()).contains("ETag");
    }

    @Test
    void multipleOrigins_oneRulePerOrigin() {
        new BucketCorsInitializer(s3, props(List.of("http://localhost", "http://localhost:5173"))).run(null);

        ArgumentCaptor<PutBucketCorsRequest> captor = ArgumentCaptor.forClass(PutBucketCorsRequest.class);
        verify(s3).putBucketCors(captor.capture());
        List<CORSRule> rules = captor.getValue().corsConfiguration().corsRules();
        assertThat(rules).hasSize(2);
        assertThat(rules.get(0).allowedOrigins()).containsExactly("http://localhost");
        assertThat(rules.get(1).allowedOrigins()).containsExactly("http://localhost:5173");
        assertThat(rules).allSatisfy(rule -> {
            assertThat(rule.allowedMethods()).containsExactly("GET", "PUT", "HEAD");
            assertThat(rule.exposeHeaders()).containsExactly("ETag");
        });
    }

    @Test
    void noOrigins_skips() {
        new BucketCorsInitializer(s3, props(List.of())).run(null);
        verifyNoInteractions(s3);
    }

    @Test
    void storageDown_doesNotFailStartup() {
        when(s3.putBucketCors(any(PutBucketCorsRequest.class))).thenThrow(SdkClientException.create("down"));
        assertThatCode(() -> new BucketCorsInitializer(s3, props(List.of("http://x"))).run(null))
                .doesNotThrowAnyException();
    }
}
