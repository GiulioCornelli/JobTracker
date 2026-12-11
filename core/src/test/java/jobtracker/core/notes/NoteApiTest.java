package jobtracker.core.notes;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.MutableClock;
import jobtracker.core.TestAuth;

@IntegrationTest
class NoteApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;
	@Autowired
	MutableClock clock;

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	String createProject() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	String createNote(String p, String text) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects/{p}/notes", p)
				.contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"%s\"}".formatted(text))))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	@Test
	void list_mostRecentFirst() throws Exception {
		String p = createProject();
		createNote(p, "prima");
		clock.advance(Duration.ofSeconds(1));
		createNote(p, "seconda");
		mvc.perform(auth.asUser(get("/api/projects/{p}/notes", p))).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].text").value("seconda"))
				.andExpect(jsonPath("$[1].text").value("prima"))
				.andExpect(jsonPath("$[0].author.kind").value("USER"));
	}

	@Test
	void aiCreate_executedImmediately_signedWithAi() throws Exception {
		String p = createProject();
		var ai = auth.createAiClient("ai-note");
		mvc.perform(TestAuth.asAi(post("/api/projects/{p}/notes", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"text\":\"dall-ai\"}"), ai.token())).andExpect(status().isCreated())
				.andExpect(jsonPath("$.author.kind").value("AI"))
				.andExpect(jsonPath("$.author.name").value("ai-note"));
	}

	@Test
	void aiEdit_becomesProposal_andNothingChanges() throws Exception {
		String p = createProject();
		String n = createNote(p, "originale");
		String token = auth.createAiToken("ai-edit");
		mvc.perform(TestAuth.asAi(patch("/api/projects/{p}/notes/{n}", p, n).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"text\":\"cambiata\"}"), token))
				.andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PENDING"));
		mvc.perform(auth.asUser(get("/api/projects/{p}/notes", p)))
				.andExpect(jsonPath("$[0].text").value("originale"));
	}

	@Test
	void userEdit_bumpsVersion_staleVersionIs409() throws Exception {
		String p = createProject();
		String n = createNote(p, "a");
		mvc.perform(auth.asUser(patch("/api/projects/{p}/notes/{n}", p, n).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"text\":\"b\"}"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.text").value("b")).andExpect(jsonPath("$.version").value(1));
		mvc.perform(auth.asUser(patch("/api/projects/{p}/notes/{n}", p, n).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"text\":\"c\"}"))).andExpect(status().isConflict());
	}

	@Test
	void delete_andOtherProjectIs404() throws Exception {
		String p = createProject();
		String other = createProject();
		String n = createNote(p, "x");
		mvc.perform(auth.asUser(delete("/api/projects/{p}/notes/{n}?version=0", other, n)))
				.andExpect(status().isNotFound());
		mvc.perform(auth.asUser(delete("/api/projects/{p}/notes/{n}?version=0", p, n)))
				.andExpect(status().isNoContent());
		mvc.perform(auth.asUser(get("/api/projects/{p}/notes", p))).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void validation_andMissingProject() throws Exception {
		String p = createProject();
		mvc.perform(auth.asUser(post("/api/projects/{p}/notes", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"text\":\"" + "a".repeat(10001) + "\"}"))).andExpect(status().isBadRequest());
		mvc.perform(auth.asUser(post("/api/projects/{p}/notes", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"text\":\"\"}"))).andExpect(status().isBadRequest());
		mvc.perform(auth.asUser(get("/api/projects/{p}/notes", java.util.UUID.randomUUID())))
				.andExpect(status().isNotFound());
	}
}
