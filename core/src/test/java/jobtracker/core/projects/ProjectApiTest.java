package jobtracker.core.projects;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;

@IntegrationTest
class ProjectApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;

	String createProject(String name) throws Exception {
		String body = mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"%s\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}".formatted(name))))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	@Test
	void create_returns201WithVersion0AndUserAsCreator() throws Exception {
		mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Blog\",\"description\":\"d\",\"status\":\"IN_PROGRESS\",\"priority\":\"HIGH\"}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.version").value(0))
				.andExpect(jsonPath("$.name").value("Blog"))
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.createdBy.kind").value("USER"))
				.andExpect(jsonPath("$.createdBy.name").value(TestAuth.USERNAME))
				.andExpect(jsonPath("$.owner.kind").value("USER"));
	}

	@Test
	void create_byAi_ownerIsUserCreatorIsAi() throws Exception {
		String token = auth.createAiToken("ai-crea-progetto");
		// PROJECT_CREATE e' ON_APPROVAL di default: lo rendo ALLOWED solo per questo test
		mvc.perform(auth.asUser(put("/api/permissions/PROJECT_CREATE").contentType(MediaType.APPLICATION_JSON)
				.content("{\"level\":\"ALLOWED\"}"))).andExpect(status().isOk());
		try {
			mvc.perform(TestAuth.asAi(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Da AI\",\"status\":\"IDEA\",\"priority\":\"LOW\"}"), token))
					.andExpect(status().isCreated())
					.andExpect(jsonPath("$.owner.kind").value("USER"))
					.andExpect(jsonPath("$.createdBy.kind").value("AI"))
					.andExpect(jsonPath("$.createdBy.name").value("ai-crea-progetto"));
		} finally {
			mvc.perform(auth.asUser(put("/api/permissions/PROJECT_CREATE").contentType(MediaType.APPLICATION_JSON)
				.content("{\"level\":\"ON_APPROVAL\"}"))).andExpect(status().isOk());
		}
	}

	@Test
	void create_invalidBody_returns400() throws Exception {
		mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\",\"status\":\"IDEA\",\"priority\":\"LOW\"}")))
				.andExpect(status().isBadRequest());
	}

	@Test
	void patch_withCurrentVersion_returns200AndBumpsVersion() throws Exception {
		String id = createProject("Vecchio");
		mvc.perform(auth.asUser(patch("/api/projects/{id}", id).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"name\":\"Nuovo\",\"status\":\"DONE\"}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value(1))
				.andExpect(jsonPath("$.name").value("Nuovo"))
				.andExpect(jsonPath("$.status").value("DONE"))
				.andExpect(jsonPath("$.priority").value("MEDIUM"));
		mvc.perform(auth.asUser(get("/api/projects/{id}", id)))
				.andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
	}

	@Test
	void patch_withStaleVersion_returns409AndChangesNothing() throws Exception {
		String id = createProject("Stabile");
		mvc.perform(auth.asUser(patch("/api/projects/{id}", id).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"name\":\"Uno\"}"))).andExpect(status().isOk());
		mvc.perform(auth.asUser(patch("/api/projects/{id}", id).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"name\":\"Due\"}"))).andExpect(status().isConflict());
		mvc.perform(auth.asUser(get("/api/projects/{id}", id)))
				.andExpect(jsonPath("$.name").value("Uno")).andExpect(jsonPath("$.version").value(1));
	}

	@Test
	void get_unknownId_returns404() throws Exception {
		mvc.perform(auth.asUser(get("/api/projects/{id}", UUID.randomUUID()))).andExpect(status().isNotFound());
		mvc.perform(auth.asUser(patch("/api/projects/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"name\":\"x\"}"))).andExpect(status().isNotFound());
	}

	@Test
	void delete_returns204ThenGet404() throws Exception {
		String id = createProject("Da cancellare");
		mvc.perform(auth.asUser(delete("/api/projects/{id}?version=0", id))).andExpect(status().isNoContent());
		mvc.perform(auth.asUser(get("/api/projects/{id}", id))).andExpect(status().isNotFound());
	}

	@Test
	void delete_withStaleVersion_returns409AndKeepsProject() throws Exception {
		String id = createProject("Resta");
		mvc.perform(auth.asUser(delete("/api/projects/{id}?version=7", id))).andExpect(status().isConflict());
		mvc.perform(auth.asUser(get("/api/projects/{id}", id))).andExpect(status().isOk());
	}

	@Test
	void delete_removesObjectivesAndHistory() throws Exception {
		String id = createProject("Con figli");
		mvc.perform(auth.asUser(post("/api/projects/{id}/objectives", id).contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"o\",\"priority\":\"LOW\"}"))).andExpect(status().isCreated());
		mvc.perform(auth.asUser(get("/api/projects/{id}/history", id)))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
		mvc.perform(auth.asUser(delete("/api/projects/{id}?version=0", id))).andExpect(status().isNoContent());
		mvc.perform(auth.asUser(get("/api/projects/{id}/objectives", id))).andExpect(status().isNotFound());
		// nessuna riga di storico rimasta: lo storico di un progetto inesistente e' un 404
		mvc.perform(auth.asUser(get("/api/projects/{id}/history", id))).andExpect(status().isNotFound());
	}

	@Test
	void unauthenticated_returns401() throws Exception {
		mvc.perform(get("/api/projects/{id}", UUID.randomUUID())).andExpect(status().isUnauthorized());
	}
}
