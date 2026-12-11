package jobtracker.document.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import jobtracker.document.dto.ObjectInfoResponse;
import jobtracker.document.exception.GlobalExceptionHandler;
import jobtracker.document.service.StorageService;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

@WebMvcTest(ObjectController.class)
@Import(GlobalExceptionHandler.class)
class ObjectControllerTest {

    private static final String K = "3f2b8c1e-9a4d-4e2f-8b6a-1c2d3e4f5a6b";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    StorageService storageService;

    @Test
    void head_returnsInfo() throws Exception {
        when(storageService.head(K)).thenReturn(new ObjectInfoResponse(K, 5, "text/plain"));
        mockMvc.perform(get("/api/objects/" + K))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(5));
    }

    @Test
    void head_invalidKey_returns400() throws Exception {
        mockMvc.perform(get("/api/objects/abc")).andExpect(status().isBadRequest());
        verifyNoInteractions(storageService);
    }

    @Test
    void head_missing_returns404() throws Exception {
        when(storageService.head(K)).thenThrow(NoSuchKeyException.builder().build());
        mockMvc.perform(get("/api/objects/" + K))
                .andExpect(status().isNotFound())
                .andExpect(content().string("File not found"));
    }

    @Test
    void head_storageDown_returns503() throws Exception {
        when(storageService.head(K)).thenThrow(SdkClientException.create("down"));
        mockMvc.perform(get("/api/objects/" + K))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().string("Storage unavailable"));
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/objects/" + K)).andExpect(status().isNoContent());
        verify(storageService).deleteFile(K);
    }

    @Test
    void delete_invalidKey_returns400() throws Exception {
        mockMvc.perform(delete("/api/objects/not-a-uuid")).andExpect(status().isBadRequest());
        verifyNoInteractions(storageService);
    }
}
