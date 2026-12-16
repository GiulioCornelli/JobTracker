package jobtracker.core.notes;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.MutableClock;
import jobtracker.core.TestAuth;

@IntegrationTest
class GeneralNoteApiTest {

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

	static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
		return b.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	String createProject() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(json(post("/api/projects"),
				"{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}"))).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(), "$.id");
	}

	String createNote(String text) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(json(post("/api/notes"), "{\"text\":\"%s\"}".formatted(text))))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.projectId").doesNotExist())
				.andReturn().getResponse().getContentAsString(), "$.id");
	}

	@Test
	void userCrud_mostRecentFirst() throws Exception {
		String a = createNote("prima");
		clock.advance(Duration.ofSeconds(1));
		createNote("seconda");
		mvc.perform(auth.asUser(get("/api/notes"))).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].text").value("seconda")).andExpect(jsonPath("$[1].text").value("prima"));
		mvc.perform(auth.asUser(json(patch("/api/notes/{n}", a), "{\"version\":0,\"text\":\"nuova\"}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.text").value("nuova"))
				.andExpect(jsonPath("$.version").value(1));
		mvc.perform(auth.asUser(json(patch("/api/notes/{n}", a), "{\"version\":0,\"text\":\"x\"}")))
				.andExpect(status().isConflict());
		mvc.perform(auth.asUser(delete("/api/notes/{n}?version=1", a))).andExpect(status().isNoContent());
		mvc.perform(auth.asUser(get("/api/notes"))).andExpect(jsonPath("$[?(@.id=='%s')]".formatted(a)).isEmpty());
	}

	@Test
	void aiCreate_signedAi_aiEdit_isProposal_andApprovalWorks() throws Exception {
		String token = auth.createAiToken("ai-general");
		String id = JsonPath.read(mvc.perform(TestAuth.asAi(json(post("/api/notes"), "{\"text\":\"dall-ai\"}"), token))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.author.kind").value("AI"))
				.andReturn().getResponse().getContentAsString(), "$.id");
		String proposal = JsonPath.read(mvc.perform(TestAuth.asAi(
				json(patch("/api/notes/{n}", id), "{\"version\":0,\"text\":\"proposta\"}"), token))
				.andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString(), "$.proposalId");
		mvc.perform(auth.asUser(get("/api/proposals?status=PENDING")))
				.andExpect(jsonPath("$[?(@.id=='%s')].projectId".formatted(proposal)).value(
						org.hamcrest.Matchers.contains((Object) null)));
		mvc.perform(auth.asUser(post("/api/proposals/{id}/approve", proposal))).andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/notes"))).andExpect(jsonPath("$[?(@.id=='%s')].text".formatted(id))
				.value("proposta"));
	}

	@Test
	void move_toProject_appearsThere_andLeavesBoard_historyOnlyForProject() throws Exception {
		String p = createProject();
		String n = createNote("da spostare");
		mvc.perform(auth.asUser(get("/api/projects/{p}/history", p))).andExpect(jsonPath("$.length()").value(1));
		mvc.perform(auth.asUser(json(put("/api/notes/{n}/project", n),
				"{\"version\":0,\"projectId\":\"%s\"}".formatted(UUID.randomUUID())))).andExpect(status().isNotFound());
		mvc.perform(auth.asUser(json(put("/api/notes/{n}/project", n),
				"{\"version\":0,\"projectId\":\"%s\"}".formatted(p)))).andExpect(status().isOk())
				.andExpect(jsonPath("$.projectId").value(p));
		mvc.perform(auth.asUser(get("/api/projects/{p}/notes", p))).andExpect(jsonPath("$[0].id").value(n));
		mvc.perform(auth.asUser(get("/api/notes"))).andExpect(jsonPath("$[?(@.id=='%s')]".formatted(n)).isEmpty());
		// la creazione generale non e' nello storico del progetto; lo spostamento si'
		mvc.perform(auth.asUser(get("/api/projects/{p}/history", p))).andExpect(jsonPath("$.length()").value(2));
		// ora la nota e' di progetto: dagli URL generali e' 404
		mvc.perform(auth.asUser(delete("/api/notes/{n}?version=1", n))).andExpect(status().isNotFound());
	}

	@Test
	void generalAndProjectUrlsDoNotCross() throws Exception {
		String p = createProject();
		String general = createNote("g");
		String projectNote = JsonPath.read(mvc.perform(auth.asUser(json(post("/api/projects/{p}/notes", p),
				"{\"text\":\"pn\"}"))).andReturn().getResponse().getContentAsString(), "$.id");
		mvc.perform(auth.asUser(delete("/api/projects/{p}/notes/{n}?version=0", p, general)))
				.andExpect(status().isNotFound());
		mvc.perform(auth.asUser(delete("/api/notes/{n}?version=0", projectNote))).andExpect(status().isNotFound());
	}
}
