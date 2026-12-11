package jobtracker.document;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HealthEndpointTest {

	@Autowired
	MockMvc mockMvc;

	@Test
	void actuatorHealthIsUp() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void oldHealthCheckIsGone() throws Exception {
		mockMvc.perform(get("/healthCheck")).andExpect(status().isNotFound());
	}

	// Endpoint rimossi: 404 o 405 a seconda del routing, l'importante è che non siano serviti.
	@Test
	void presignDelete_isGone() throws Exception {
		mockMvc.perform(post("/api/presign/delete")).andExpect(status().is4xxClientError());
	}

	@Test
	void directUpload_isGone() throws Exception {
		mockMvc.perform(post("/api/upload")).andExpect(status().is4xxClientError());
	}
}
