package jobtracker.core.documents;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;

@IntegrationTest
class DocumentApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;

	String createProject() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}")))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	ResultActions create(String p, String body) throws Exception {
		return mvc.perform(auth.asUser(post("/api/projects/{p}/documents", p)
				.contentType(MediaType.APPLICATION_JSON).content(body)));
	}

	@Test
	void createMarkdownAndLink_thenList() throws Exception {
		String p = createProject();
		create(p, "{\"type\":\"MARKDOWN\",\"title\":\"Spec\",\"content\":\"# Ciao\"}")
				.andExpect(status().isCreated()).andExpect(jsonPath("$.type").value("MARKDOWN"))
				.andExpect(jsonPath("$.content").value("# Ciao")).andExpect(jsonPath("$.author.kind").value("USER"));
		create(p, "{\"type\":\"LINK\",\"title\":\"Sito\",\"url\":\"HTTPS://example.com/x\"}")
				.andExpect(status().isCreated()).andExpect(jsonPath("$.url").value("HTTPS://example.com/x"));
		mvc.perform(auth.asUser(get("/api/projects/{p}/documents", p))).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	void invalidInputs_are400() throws Exception {
		String p = createProject();
		create(p, "{\"type\":\"LINK\",\"title\":\"x\",\"url\":\"javascript:alert(1)\"}").andExpect(status().isBadRequest());
		create(p, "{\"type\":\"LINK\",\"title\":\"x\",\"url\":\"ftp://example.com\"}").andExpect(status().isBadRequest());
		create(p, "{\"type\":\"LINK\",\"title\":\"x\"}").andExpect(status().isBadRequest());
		create(p, "{\"type\":\"FILE\",\"title\":\"x\"}").andExpect(status().isBadRequest());
		create(p, "{\"type\":\"MARKDOWN\",\"title\":\"x\"}").andExpect(status().isBadRequest());
		create(p, "{\"type\":\"MARKDOWN\",\"title\":\"x\",\"content\":\"" + "a".repeat(1_000_001) + "\"}")
				.andExpect(status().isBadRequest());
	}

	@Test
	void urlOver2048_is400() throws Exception {
		String p = createProject();
		String url = "https://example.com/" + "a".repeat(2048);
		create(p, "{\"type\":\"LINK\",\"title\":\"x\",\"url\":\"" + url + "\"}").andExpect(status().isBadRequest());
		String d = JsonPath.read(create(p, "{\"type\":\"LINK\",\"title\":\"x\",\"url\":\"https://a.org\"}")
				.andReturn().getResponse().getContentAsString(), "$.id");
		mvc.perform(auth.asUser(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
				.patch("/api/projects/{p}/documents/{d}", p, d).contentType(MediaType.APPLICATION_JSON)
				.content("{\"version\":0,\"url\":\"" + url + "\"}"))).andExpect(status().isBadRequest());
	}

	@Test
	void otherProjectIs404() throws Exception {
		String p = createProject();
		String other = createProject();
		String d = JsonPath.read(create(p, "{\"type\":\"MARKDOWN\",\"title\":\"t\",\"content\":\"c\"}")
				.andReturn().getResponse().getContentAsString(), "$.id");
		mvc.perform(auth.asUser(get("/api/projects/{p}/documents/{d}", other, d))).andExpect(status().isNotFound());
		mvc.perform(auth.asUser(get("/api/projects/{p}/documents/{d}", p, d))).andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/projects/{p}/documents", UUID.randomUUID())))
				.andExpect(status().isNotFound());
	}

	@Test
	void aiCreate_isProposal() throws Exception {
		String p = createProject();
		String token = auth.createAiToken("ai-doc");
		mvc.perform(TestAuth.asAi(post("/api/projects/{p}/documents", p).contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\":\"MARKDOWN\",\"title\":\"t\",\"content\":\"c\"}"), token))
				.andExpect(status().isAccepted());
		mvc.perform(auth.asUser(get("/api/projects/{p}/documents", p))).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void editDelete_versionChecked() throws Exception {
		String p = createProject();
		String d = JsonPath.read(create(p, "{\"type\":\"LINK\",\"title\":\"t\",\"url\":\"http://a.b\"}")
				.andReturn().getResponse().getContentAsString(), "$.id");
		mvc.perform(auth.asUser(patch("/api/projects/{p}/documents/{d}", p, d)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"url\":\"javascript:x\"}")))
				.andExpect(status().isBadRequest());
		mvc.perform(auth.asUser(patch("/api/projects/{p}/documents/{d}", p, d)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"title\":\"nuovo\"}")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.title").value("nuovo"))
				.andExpect(jsonPath("$.version").value(1));
		mvc.perform(auth.asUser(patch("/api/projects/{p}/documents/{d}", p, d)
				.contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"title\":\"x\"}")))
				.andExpect(status().isConflict());
		mvc.perform(auth.asUser(delete("/api/projects/{p}/documents/{d}?version=0", p, d)))
				.andExpect(status().isConflict());
		mvc.perform(auth.asUser(delete("/api/projects/{p}/documents/{d}?version=1", p, d)))
				.andExpect(status().isNoContent());
		mvc.perform(auth.asUser(get("/api/projects/{p}/documents/{d}", p, d))).andExpect(status().isNotFound());
	}
}
