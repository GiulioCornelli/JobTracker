package jobtracker.core.overview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.MutableClock;
import jobtracker.core.TestAuth;

@IntegrationTest
class DueObjectivesApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;
	@Autowired
	MutableClock clock;

	@BeforeEach
	void fixClock() {
		clock.set(ZonedDateTime.parse("2026-12-16T12:00:00+01:00[Europe/Rome]").toInstant());
	}

	@AfterEach
	void resetClock() {
		clock.reset();
	}

	String project(String name, String status) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"%s\",\"status\":\"%s\",\"priority\":\"LOW\"}".formatted(name, status))))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	String objective(String p, String title, String priority, String due) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects/{p}/objectives", p)
				.contentType(MediaType.APPLICATION_JSON).content(
						"{\"title\":\"%s\",\"priority\":\"%s\",\"dueDate\":\"%s\"}".formatted(title, priority, due))))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	List<String> titles(String query) throws Exception {
		String body = mvc.perform(auth.asUser(get("/api/objectives/due" + query))).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$[?(@.projectName=~/due-.*/)].title");
	}

	@Test
	void window_includesOverdueTodayAndPlus3_excludesDoneAndDoneProjects_sorted() throws Exception {
		String p = project("due-a", "IN_PROGRESS");
		objective(p, "t19", "LOW", "2026-12-19");
		objective(p, "t15", "LOW", "2026-12-15");
		objective(p, "t16-low", "LOW", "2026-12-16");
		objective(p, "t16-high", "HIGH", "2026-12-16");
		objective(p, "t20", "HIGH", "2026-12-20");
		String done = objective(p, "tdone", "HIGH", "2026-12-16");
		mvc.perform(auth.asUser(put("/api/projects/{p}/objectives/{o}/done", p, done)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"done\":true}")))
				.andExpect(status().isOk());
		String closed = project("due-closed", "DONE");
		objective(closed, "tclosed", "HIGH", "2026-12-16");
		assertThat(titles("")).containsExactly("t15", "t16-high", "t16-low", "t19");
		assertThat(titles("?withinDays=4")).contains("t20");
	}

	@Test
	void withinDays_outOfRange_400() throws Exception {
		for (String q : new String[] { "0", "31", "x" }) {
			mvc.perform(auth.asUser(get("/api/objectives/due?withinDays=" + q))).andExpect(status().isBadRequest());
		}
	}

	@Test
	void ai_canRead() throws Exception {
		mvc.perform(TestAuth.asAi(get("/api/objectives/due"), auth.createAiToken("ai-due"))).andExpect(status().isOk());
	}
}
