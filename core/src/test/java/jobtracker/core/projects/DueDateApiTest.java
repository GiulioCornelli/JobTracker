package jobtracker.core.projects;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;

@IntegrationTest
class DueDateApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;

	String projectWithDue() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"LOW\",\"dueDate\":\"2026-12-31\"}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.dueDate").value("2026-12-31")).andReturn()
				.getResponse().getContentAsString(), "$.id");
	}

	@Test
	void project_clearDueDate() throws Exception {
		String p = projectWithDue();
		mvc.perform(auth.asUser(patch("/api/projects/{p}", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"dueDate\":\"\"}"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.dueDate").doesNotExist());
	}

	@Test
	void project_patchWithoutDueDate_keepsIt() throws Exception {
		String p = projectWithDue();
		mvc.perform(auth.asUser(patch("/api/projects/{p}", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"name\":\"Q\"}"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.dueDate").value("2026-12-31"));
	}

	@Test
	void project_badDueDate_400() throws Exception {
		String p = projectWithDue();
		for (String bad : new String[] { "31/12", "2026-02-30" }) {
			mvc.perform(auth.asUser(patch("/api/projects/{p}", p).contentType(MediaType.APPLICATION_JSON)
					.content("{\"version\":0,\"dueDate\":\"%s\"}".formatted(bad)))).andExpect(status().isBadRequest());
		}
	}

	@Test
	void objective_dueDate_setKeepClear() throws Exception {
		String p = projectWithDue();
		String o = JsonPath.read(mvc.perform(auth.asUser(post("/api/projects/{p}/objectives", p)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"o\",\"priority\":\"LOW\",\"dueDate\":\"2026-12-20\"}")))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.dueDate").value("2026-12-20")).andReturn()
				.getResponse().getContentAsString(), "$.id");
		mvc.perform(auth.asUser(patch("/api/projects/{p}/objectives/{o}", p, o).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"title\":\"x\"}"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.dueDate").value("2026-12-20"));
		mvc.perform(auth.asUser(patch("/api/projects/{p}/objectives/{o}", p, o).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":1,\"dueDate\":\"nope\"}"))).andExpect(status().isBadRequest());
		mvc.perform(auth.asUser(patch("/api/projects/{p}/objectives/{o}", p, o).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":1,\"dueDate\":\"\"}"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.dueDate").doesNotExist());
	}
}
