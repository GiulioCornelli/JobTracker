package jobtracker.core.overview;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import static org.assertj.core.api.Assertions.assertThat;

import jobtracker.core.IntegrationTest;
import jobtracker.core.MutableClock;
import jobtracker.core.TestAuth;

@IntegrationTest
class OverviewApiTest {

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

	String project(String name, String status, String priority) throws Exception {
		String body = mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"%s\",\"status\":\"%s\",\"priority\":\"%s\"}".formatted(name, status, priority))))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	String objective(String p) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects/{p}/objectives", p)
				.contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"o\",\"priority\":\"LOW\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	/** Riga del progetto nella panoramica, come JSON (i test sono indipendenti: si cerca per id). */
	java.util.Map<String, Object> row(String p) throws Exception {
		String body = mvc.perform(auth.asUser(get("/api/projects"))).andExpect(status().isOk()).andReturn()
				.getResponse().getContentAsString();
		java.util.List<java.util.Map<String, Object>> a = JsonPath.read(body, "$[?(@.id=='" + p + "')]");
		assertThat(a).hasSize(1);
		return a.get(0);
	}

	@Test
	void percentDone_oneOfFour_is25() throws Exception {
		String p = project("P25", "IN_PROGRESS", "MEDIUM");
		String first = objective(p);
		objective(p);
		objective(p);
		objective(p);
		mvc.perform(auth.asUser(put("/api/projects/{p}/objectives/{o}/done", p, first)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"done\":true}")))
				.andExpect(status().isOk());
		var r = row(p);
		assertThat(r.get("percentDone")).isEqualTo(25);
		assertThat(r.get("doneObjectives")).isEqualTo(1);
		assertThat(r.get("totalObjectives")).isEqualTo(4);
	}

	@Test
	void percentDone_noObjectives_isZero() throws Exception {
		var r = row(project("P0", "IDEA", "LOW"));
		assertThat(r.get("percentDone")).isEqualTo(0);
		assertThat(r.get("totalObjectives")).isEqualTo(0);
	}

	@Test
	void stale_after22Days_true_after20Days_false() throws Exception {
		String old = project("S22", "IN_PROGRESS", "LOW");
		String recent = project("S20", "IN_PROGRESS", "LOW");
		clock.advance(Duration.ofDays(20));
		assertThat(row(recent).get("stale")).isEqualTo(false);
		assertThat(row(old).get("stale")).isEqualTo(false);
		clock.advance(Duration.ofDays(2));
		assertThat(row(old).get("stale")).isEqualTo(true);
	}

	@Test
	void stale_doneProjectOld_false() throws Exception {
		String p = project("D60", "DONE", "LOW");
		clock.advance(Duration.ofDays(60));
		assertThat(row(p).get("stale")).isEqualTo(false);
	}

	@Test
	void objectiveChange_updatesLastActivity() throws Exception {
		String p = project("LA", "IN_PROGRESS", "LOW");
		Instant before = Instant.parse((String) row(p).get("lastActivityAt"));
		clock.advance(Duration.ofDays(2));
		String o = objective(p);
		Instant after = Instant.parse((String) row(p).get("lastActivityAt"));
		assertThat(after).isAfter(before.plus(Duration.ofDays(1)));
		clock.advance(Duration.ofDays(2));
		mvc.perform(auth.asUser(put("/api/projects/{p}/objectives/{o}/done", p, o)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"done\":true}")))
				.andExpect(status().isOk());
		assertThat(Instant.parse((String) row(p).get("lastActivityAt"))).isAfter(after.plus(Duration.ofDays(1)));
	}

	@Test
	void noteCreation_updatesLastActivity() throws Exception {
		String p = project("LN", "IN_PROGRESS", "LOW");
		Instant before = Instant.parse((String) row(p).get("lastActivityAt"));
		clock.advance(Duration.ofDays(2));
		mvc.perform(auth.asUser(post("/api/projects/{p}/notes", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"text\":\"n\"}"))).andExpect(status().isCreated());
		assertThat(Instant.parse((String) row(p).get("lastActivityAt"))).isAfter(before.plus(Duration.ofDays(1)));
	}

	@Test
	void order_highPriorityFirst_thenMostRecentActivity() throws Exception {
		String low = project("ord-low", "IN_PROGRESS", "LOW");
		clock.advance(Duration.ofSeconds(1));
		String highOld = project("ord-high-old", "IN_PROGRESS", "HIGH");
		clock.advance(Duration.ofSeconds(1));
		String highNew = project("ord-high-new", "IN_PROGRESS", "HIGH");
		String body = mvc.perform(auth.asUser(get("/api/projects"))).andReturn().getResponse().getContentAsString();
		java.util.List<String> ids = JsonPath.read(body, "$[*].id");
		assertThat(ids.indexOf(highNew)).isLessThan(ids.indexOf(highOld));
		assertThat(ids.indexOf(highOld)).isLessThan(ids.indexOf(low));
	}

	@Test
	void ai_canRead() throws Exception {
		mvc.perform(TestAuth.asAi(get("/api/projects"), auth.createAiToken("ai-overview"))).andExpect(status().isOk());
	}
}
