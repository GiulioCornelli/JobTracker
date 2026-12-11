package jobtracker.core.governance;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;

/** La modifica e la sua riga di storico stanno nella stessa transazione: se lo storico fallisce, nulla cambia. */
@IntegrationTest
class HistoryAtomicityTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;
	@MockitoSpyBean
	HistoryRepository history;

	@Test
	void historyFailure_rollsBackTheEdit() throws Exception {
		String body = mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Intatto\",\"status\":\"IDEA\",\"priority\":\"LOW\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		String id = JsonPath.read(body, "$.id");

		doThrow(new IllegalStateException("storico non disponibile")).when(history).save(any());
		var request = auth.asUser(patch("/api/projects/{id}", id).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"name\":\"Cambiato\"}"));
		assertThatThrownBy(() -> mvc.perform(request)).hasRootCauseMessage("storico non disponibile");

		mvc.perform(auth.asUser(get("/api/projects/{id}", id)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Intatto"))
				.andExpect(jsonPath("$.version").value(0));
	}
}
