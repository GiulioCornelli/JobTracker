package jobtracker.document.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jobtracker.document.config.S3Properties;
import jobtracker.document.dto.MultipartPlanResponse;

class StorageServicePlanTest {

    private static final long MIB = 1024L * 1024;
    private final StorageService service = new StorageService(null, null,
            new S3Properties("http://s3", null, "garage", "bucket", "a", "s", null, null, null));

    @Test
    void upTo100MiB_isSinglePut() {
        assertFalse(service.planMultipart(100 * MIB).multipart());
    }

    @Test
    void justOver100MiB_usesMultipart() {
        MultipartPlanResponse plan = service.planMultipart(100 * MIB + 1);
        assertTrue(plan.multipart());
        assertEquals(16 * MIB, plan.partSize());
        assertEquals(7, plan.partCount());
    }

    @Test
    void hugeFile_capsAt10000Parts() {
        MultipartPlanResponse plan = service.planMultipart(5_497_558_138_880L);
        assertEquals(10_000, plan.partCount());
        assertTrue(plan.partSize() >= 5 * MIB);
    }
}
