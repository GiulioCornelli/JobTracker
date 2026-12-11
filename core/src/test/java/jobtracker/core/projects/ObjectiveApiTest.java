package jobtracker.core.projects;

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
class ObjectiveApiTest {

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
		String body = mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	String createObjective(String projectId, String title, String priority) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects/{id}/objectives", projectId)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"%s\",\"priority\":\"%s\"}".formatted(title, priority))))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
		return b.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	@Test
	void list_todoFirstThenDone_byPriorityThenDate() throws Exception {
		String p = createProject();
		String doneHigh = createObjective(p, "fatto-alto", "HIGH");
		clock.advance(Duration.ofSeconds(1));
		createObjective(p, "da-fare-basso", "LOW");
		clock.advance(Duration.ofSeconds(1));
		createObjective(p, "da-fare-alto", "HIGH");
		clock.advance(Duration.ofSeconds(1));
		createObjective(p, "da-fare-alto-2", "HIGH");
		mvc.perform(auth.asUser(put("/api/projects/{p}/objectives/{o}/done", p, doneHigh)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"done\":true}")))
				.andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].title").value("da-fare-alto"))
				.andExpect(jsonPath("$[1].title").value("da-fare-alto-2"))
				.andExpect(jsonPath("$[2].title").value("da-fare-basso"))
				.andExpect(jsonPath("$[3].title").value("fatto-alto"));
	}

	@Test
	void toggleDone_setsDoneAndBumpsVersion() throws Exception {
		String p = createProject();
		String o = createObjective(p, "t", "LOW");
		mvc.perform(auth.asUser(put("/api/projects/{p}/objectives/{o}/done", p, o)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"done\":true}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.done").value(true))
				.andExpect(jsonPath("$.version").value(1));
	}

	@Test
	void objectiveOfAnotherProject_returns404() throws Exception {
		String p1 = createProject();
		String p2 = createProject();
		String o = createObjective(p1, "t", "LOW");
		mvc.perform(auth.asUser(patch("/api/projects/{p}/objectives/{o}", p2, o)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"title\":\"x\"}")))
				.andExpect(status().isNotFound());
		mvc.perform(auth.asUser(put("/api/projects/{p}/objectives/{o}/done", p2, o)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"done\":true}")))
				.andExpect(status().isNotFound());
		mvc.perform(auth.asUser(delete("/api/projects/{p}/objectives/{o}?version=0", p2, o)))
				.andExpect(status().isNotFound());
		mvc.perform(auth.asUser(post("/api/projects/{p}/objectives", UUID.randomUUID())
				.contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\",\"priority\":\"LOW\"}")))
				.andExpect(status().isNotFound());
		// niente e' cambiato
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p1)))
				.andExpect(jsonPath("$[0].title").value("t")).andExpect(jsonPath("$[0].version").value(0));
	}

	@Test
	void edit_andDelete_checkVersion() throws Exception {
		String p = createProject();
		String o = createObjective(p, "t", "LOW");
		mvc.perform(auth.asUser(patch("/api/projects/{p}/objectives/{o}", p, o)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":3,\"title\":\"x\"}")))
				.andExpect(status().isConflict());
		mvc.perform(auth.asUser(patch("/api/projects/{p}/objectives/{o}", p, o)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"title\":\"x\",\"priority\":\"HIGH\"}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.title").value("x"))
				.andExpect(jsonPath("$.priority").value("HIGH")).andExpect(jsonPath("$.version").value(1));
		mvc.perform(auth.asUser(delete("/api/projects/{p}/objectives/{o}?version=0", p, o)))
				.andExpect(status().isConflict());
		mvc.perform(auth.asUser(delete("/api/projects/{p}/objectives/{o}?version=1", p, o)))
				.andExpect(status().isNoContent());
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p))).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void everyWrite_createsHistoryRow_withAiAsActor() throws Exception {
		TestAuth.AiClient ai = auth.createAiClient("ai-storico");
		String p = createProject();
		mvc.perform(auth.asUser(put("/api/permissions/OBJECTIVE_CREATE").contentType(MediaType.APPLICATION_JSON)
				.content("{\"level\":\"ALLOWED\"}"))).andExpect(status().isOk());
		try {
			String body = mvc.perform(TestAuth.asAi(post("/api/projects/{p}/objectives", p)
					.contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"dall-ai\",\"priority\":\"LOW\"}"),
					ai.token())).andExpect(status().isCreated())
					.andExpect(jsonPath("$.author.kind").value("AI"))
					.andExpect(jsonPath("$.author.name").value("ai-storico"))
					.andReturn().getResponse().getContentAsString();
			String o = JsonPath.read(body, "$.id");
			mvc.perform(TestAuth.asAi(put("/api/projects/{p}/objectives/{o}/done", p, o)
					.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"done\":true}"), ai.token()))
					.andExpect(status().isOk());
			// piu recente prima: toggle, create objective, create project
			mvc.perform(auth.asUser(get("/api/projects/{p}/history?limit=50", p)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.length()").value(3))
					.andExpect(jsonPath("$[0].action").value("OBJECTIVE_TOGGLE"))
					.andExpect(jsonPath("$[0].actorId").value(ai.id().toString()))
					.andExpect(jsonPath("$[0].actor.kind").value("AI"))
					.andExpect(jsonPath("$[0].before.done").value(false))
					.andExpect(jsonPath("$[0].after.done").value(true))
					.andExpect(jsonPath("$[0].targetId").value(o))
					.andExpect(jsonPath("$[1].action").value("OBJECTIVE_CREATE"))
					.andExpect(jsonPath("$[1].before").doesNotExist())
					.andExpect(jsonPath("$[1].after.title").value("dall-ai"))
					.andExpect(jsonPath("$[2].action").value("PROJECT_CREATE"))
					.andExpect(jsonPath("$[2].actor.kind").value("USER"));
			mvc.perform(auth.asUser(get("/api/projects/{p}/history?limit=1", p)))
					.andExpect(jsonPath("$.length()").value(1));
		} finally {
			mvc.perform(auth.asUser(put("/api/permissions/OBJECTIVE_CREATE").contentType(MediaType.APPLICATION_JSON)
				.content("{\"level\":\"ON_APPROVAL\"}"))).andExpect(status().isOk());
		}
	}

	@Test
	void history_ofUnknownProject_returns404() throws Exception {
		mvc.perform(auth.asUser(get("/api/projects/{p}/history", UUID.randomUUID()))).andExpect(status().isNotFound());
	}
}
