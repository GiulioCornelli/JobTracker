package jobtracker.document.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import jobtracker.document.config.S3Properties;
import jobtracker.document.dto.UploadPresignResponse;
import jobtracker.document.exception.GlobalExceptionHandler;
import jobtracker.document.service.StorageService;

@WebMvcTest(PresignController.class)
@Import({ GlobalExceptionHandler.class, PresignControllerTest.Props.class })
class PresignControllerTest {

    private static final String K = "3f2b8c1e-9a4d-4e2f-8b6a-1c2d3e4f5a6b";

    @TestConfiguration
    static class Props {
        @Bean
        S3Properties s3Properties() {
            return new S3Properties("http://s3", null, "garage", "bucket", "a", "s", Duration.ofMinutes(10),
                    Duration.ofHours(24), null);
        }
    }

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    StorageService storageService;

    private String body(long size, String contentType) {
        return "{\"key\":\"%s\",\"size\":%d,\"contentType\":\"%s\"}".formatted(K, size, contentType);
    }

    @Test
    void upload_tooLarge_returns400() throws Exception {
        mockMvc.perform(post("/api/presign/upload").contentType(MediaType.APPLICATION_JSON)
                .content(body(5_368_709_121L, "text/plain")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void upload_badContentType_returns400() throws Exception {
        mockMvc.perform(post("/api/presign/upload").contentType(MediaType.APPLICATION_JSON)
                .content(body(5, "pdf")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void upload_ok_returnsUrl() throws Exception {
        when(storageService.presignUpload(eq(K), anyLong(), any(), any()))
                .thenReturn(new UploadPresignResponse(K, "http://x/u", 600, Map.of()));
        mockMvc.perform(post("/api/presign/upload").contentType(MediaType.APPLICATION_JSON)
                .content(body(5, "text/plain")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("http://x/u"))
                .andExpect(jsonPath("$.expiresInSeconds").value(600));
    }

    // Endpoint rimossi: 404 o 405 a seconda del routing, l'importante è che non siano serviti.
    @Test
    void presignDelete_isGone() throws Exception {
        mockMvc.perform(post("/api/presign/delete").contentType(MediaType.APPLICATION_JSON)
                .content("{\"key\":\"" + K + "\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void directUpload_isGone() throws Exception {
        mockMvc.perform(post("/api/upload")).andExpect(status().is4xxClientError());
    }
}
