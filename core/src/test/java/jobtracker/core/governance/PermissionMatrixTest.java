package jobtracker.core.governance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import jobtracker.core.IntegrationTest;
import jobtracker.core.TestAuth;

@IntegrationTest
class PermissionMatrixTest {

	/** Valori iniziali della migrazione V3; PROJECT_CREATE non ha riga (default ON_APPROVAL). */
	static final Map<String, String> DEFAULTS = Map.of("OBJECTIVE_TOGGLE", "ALLOWED", "NOTE_CREATE", "ALLOWED",
			"OBJECTIVE_EDIT_OWN", "ALLOWED", "PROJECT_EDIT", "ON_APPROVAL", "OBJECTIVE_EDIT_OTHERS", "ON_APPROVAL",
			"OBJECTIVE_CREATE", "ON_APPROVAL", "OBJECTIVE_DELETE", "ON_APPROVAL", "PROJECT_DELETE", "FORBIDDEN",
			"PROJECT_CREATE", "ON_APPROVAL");

	@Autowired
	MockMvc mvc;
	@Autowired
	TestAuth auth;

	String ai;
	String otherAi;

	@BeforeEach
	void tokens() throws Exception {
		String n = UUID.randomUUID().toString().substring(0, 8);
		ai = auth.createAiToken("ai-a-" + n);
		otherAi = auth.createAiToken("ai-b-" + n);
	}

	@AfterEach
	void restorePermissions() throws Exception {
		for (var e : DEFAULTS.entrySet()) {
			setLevel(e.getKey(), e.getValue());
		}
	}

	void setLevel(String action, String level) throws Exception {
		mvc.perform(auth.asUser(put("/api/permissions/{a}", action)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"level\":\"%s\"}".formatted(level))).andExpect(status().isOk());
	}

	static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
		return b.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	String createProject() throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(json(post("/api/projects"),
				"{\"name\":\"P\",\"status\":\"IDEA\",\"priority\":\"MEDIUM\"}"))).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(), "$.id");
	}

	String userObjective(String p) throws Exception {
		return JsonPath.read(mvc.perform(auth.asUser(json(post("/api/projects/{p}/objectives", p),
				"{\"title\":\"O\",\"priority\":\"LOW\"}"))).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString(), "$.id");
	}

	@Test
	void toggle_allowed_executes() throws Exception {
		String p = createProject();
		String o = userObjective(p);
		mvc.perform(TestAuth.asAi(json(put("/api/projects/{p}/objectives/{o}/done", p, o),
				"{\"version\":0,\"done\":true}"), ai)).andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p))).andExpect(jsonPath("$[0].done").value(true));
	}

	@Test
	void projectEdit_onApproval_isProposed_andChangesNothing() throws Exception {
		String p = createProject();
		mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}", p), "{\"version\":0,\"name\":\"X\"}"), ai))
				.andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PENDING"));
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(jsonPath("$.name").value("P"));
	}

	@Test
	void projectCreate_defaultOnApproval_isProposed() throws Exception {
		mvc.perform(TestAuth.asAi(json(post("/api/projects"),
				"{\"name\":\"nuovo\",\"status\":\"IDEA\",\"priority\":\"LOW\"}"), ai))
				.andExpect(status().isAccepted());
	}

	@Test
	void objectiveCreate_onApproval_isProposed_andNothingCreated() throws Exception {
		String p = createProject();
		mvc.perform(TestAuth.asAi(json(post("/api/projects/{p}/objectives", p),
				"{\"title\":\"x\",\"priority\":\"LOW\"}"), ai)).andExpect(status().isAccepted());
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p))).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void objectiveDelete_onApproval_isProposed_andObjectiveRemains() throws Exception {
		String p = createProject();
		String o = userObjective(p);
		mvc.perform(TestAuth.asAi(delete("/api/projects/{p}/objectives/{o}?version=0", p, o), ai))
				.andExpect(status().isAccepted());
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p))).andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void objectiveEdit_ownByAi_executes_othersByAnotherAi_isProposed() throws Exception {
		setLevel("OBJECTIVE_CREATE", "ALLOWED");
		String p = createProject();
		String o = JsonPath.read(mvc.perform(TestAuth.asAi(json(post("/api/projects/{p}/objectives", p),
				"{\"title\":\"mio\",\"priority\":\"LOW\"}"), ai)).andExpect(status().isCreated()).andReturn()
				.getResponse().getContentAsString(), "$.id");
		mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}/objectives/{o}", p, o),
				"{\"version\":0,\"title\":\"cambiato\"}"), otherAi)).andExpect(status().isAccepted());
		mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}/objectives/{o}", p, o),
				"{\"version\":0,\"title\":\"cambiato\"}"), ai)).andExpect(status().isOk());
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p)))
				.andExpect(jsonPath("$[0].title").value("cambiato"));
	}

	@Test
	void objectiveEditOthers_onApproval_isProposed() throws Exception {
		String p = createProject();
		String o = userObjective(p);
		mvc.perform(TestAuth.asAi(json(patch("/api/projects/{p}/objectives/{o}", p, o),
				"{\"version\":0,\"title\":\"x\"}"), ai)).andExpect(status().isAccepted());
		mvc.perform(auth.asUser(get("/api/projects/{p}/objectives", p))).andExpect(jsonPath("$[0].title").value("O"));
	}

	@Test
	void projectDelete_forbidden_403_projectRemains() throws Exception {
		String p = createProject();
		mvc.perform(TestAuth.asAi(delete("/api/projects/{p}?version=0", p), ai)).andExpect(status().isForbidden());
		mvc.perform(auth.asUser(get("/api/projects/{p}", p))).andExpect(status().isOk());
	}

	@Test
	void user_executesEverything() throws Exception {
		String p = createProject();
		String o = userObjective(p);
		mvc.perform(auth.asUser(json(patch("/api/projects/{p}/objectives/{o}", p, o),
				"{\"version\":0,\"title\":\"u\"}"))).andExpect(status().isOk());
		mvc.perform(auth.asUser(delete("/api/projects/{p}/objectives/{o}?version=1", p, o)))
				.andExpect(status().isNoContent());
		mvc.perform(auth.asUser(delete("/api/projects/{p}?version=0", p))).andExpect(status().is2xxSuccessful());
	}

	@Test
	void permissions_listsAllActions_withDefaults() throws Exception {
		mvc.perform(auth.asUser(get("/api/permissions"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(Action.values().length))
				.andExpect(jsonPath("$[?(@.action=='FILE_UPLOAD')].level").value("ON_APPROVAL"))
				.andExpect(jsonPath("$[?(@.action=='PROJECT_DELETE')].level").value("FORBIDDEN"));
	}

	@Test
	void permissions_unknownActionOrLevel_400() throws Exception {
		mvc.perform(auth.asUser(json(put("/api/permissions/NOPE"), "{\"level\":\"ALLOWED\"}")))
				.andExpect(status().isBadRequest());
		mvc.perform(auth.asUser(json(put("/api/permissions/PROJECT_EDIT"), "{\"level\":\"MAYBE\"}")))
				.andExpect(status().isBadRequest());
		mvc.perform(auth.asUser(json(put("/api/permissions/PROJECT_EDIT"), "{}"))).andExpect(status().isBadRequest());
	}
}
